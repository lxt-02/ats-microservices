package com.ats.privacy.application.usecase;

import com.ats.candidate.application.contract.CandidateLifecycle;
import com.ats.privacy.application.contract.PersonalData;
import com.ats.privacy.application.contract.PersonalDataHolder;
import com.ats.privacy.application.contract.PrivacyConsents;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.privacy.application.event.PrivacyLinkRequestedEvent;
import com.ats.privacy.application.response.PersonalDataResponse;
import com.ats.privacy.application.service.Erasures;
import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.enums.RequestType;
import com.ats.privacy.domain.exception.PrivacyRuleViolation;
import com.ats.privacy.domain.repository.ConsentRepository;
import com.ats.privacy.domain.repository.PrivacyLinkRepository;
import com.ats.privacy.domain.repository.PrivacyRequestRepository;
import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.shared.security.SecureTokens;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * UC-01.14 Manage Personal Data. A link proves that the person owns the email address; it is good for one choice.
 * Whether an address is known is never shown.
 */
@Service
public class ManagePersonalDataUseCase {

    private static final Duration LINK_VALIDITY = Duration.ofHours(24);
    /** Asking again within this time sends no second email, so nobody's mailbox can be flooded. */
    private static final Duration LINK_PAUSE = Duration.ofMinutes(5);
    private static final int TOKEN_BYTES = 32;
    private static final String ACTOR = "candidate";
    private static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

    private final PrivacyLinkRepository linkRepository;
    private final PrivacyRequestRepository requestRepository;
    private final ConsentRepository consentRepository;
    private final PrivacySettingsRepository settingsRepository;
    private final CandidateLifecycle candidates;
    private final PrivacyConsents consents;
    private final Erasures erasures;
    private final List<PersonalDataHolder> holders;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public ManagePersonalDataUseCase(PrivacyLinkRepository linkRepository, PrivacyRequestRepository requestRepository,
                                     ConsentRepository consentRepository,
                                     PrivacySettingsRepository settingsRepository, CandidateLifecycle candidates,
                                     PrivacyConsents consents, Erasures erasures, List<PersonalDataHolder> holders,
                                     ApplicationEventPublisher events, PlatformTransactionManager transactions,
                                     Clock clock) {
        this.linkRepository = linkRepository;
        this.requestRepository = requestRepository;
        this.consentRepository = consentRepository;
        this.settingsRepository = settingsRepository;
        this.candidates = candidates;
        this.consents = consents;
        this.erasures = erasures;
        this.holders = holders;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    @Transactional
    public void requestLink(String email) {
        String address = email.trim().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        if (!candidates.findIdsByEmail(address).isEmpty()
                && !linkRepository.existsSince(address, now.minus(LINK_PAUSE))) {
            events.publishEvent(new PrivacyLinkRequestedEvent(
                    linkRepository.create(address, now, now.plus(LINK_VALIDITY))));
        }
    }

    /** For notification-service, after PrivacyLinkRequested. */
    @Transactional
    public PrivacyLinkEmail prepareEmail(Long linkId) {
        String token = SecureTokens.randomUrlSafe(TOKEN_BYTES);
        return linkRepository.renewToken(linkId, SecureTokens.sha256Hex(token), clock.instant())
                .map(link -> new PrivacyLinkEmail(link.email(), token, link.expiresAt()))
                .orElseThrow(PrivacyRuleViolation::linkUnavailable);
    }

    @Transactional(readOnly = true)
    public PersonalDataResponse view(String token) {
        PrivacyLinkRepository.Link link = linkRepository.findValid(SecureTokens.sha256Hex(token), clock.instant())
                .orElseThrow(PrivacyRuleViolation::linkUnavailable);
        return new PersonalDataResponse(
                !consents.findInTalentPool(candidates.findIdsByEmail(link.email())).isEmpty(), link.expiresAt());
    }

    /** A ZIP file with one JSON document and the CV files. */
    @Transactional
    public byte[] export(String token) {
        List<Long> ids = candidates.findIdsByEmail(take(token));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            List<Map<String, Object>> profiles = new ArrayList<>();
            for (Long id : ids) {
                Map<String, Object> profile = new LinkedHashMap<>();
                for (PersonalDataHolder holder : holders) {
                    PersonalData part = holder.export(erasures.subject(id));
                    profile.put(part.section(), part.data());
                    for (Map.Entry<String, byte[]> file : part.files().entrySet()) {
                        add(zip, "files/" + file.getKey().replaceAll("[\\\\/:]", "_"), file.getValue());
                    }
                }
                profiles.add(profile);
            }
            add(zip, "personal-data.json", JSON.writeValueAsBytes(profiles));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        requestRepository.save(PrivacyRequest.done(RequestType.EXPORT, ids, ACTOR, clock.instant()));
        return bytes.toByteArray();
    }

    /** From now on only the shorter period without consent applies (BRULE-27). */
    @Transactional
    public void withdrawTalentPool(String token) {
        List<Long> ids = candidates.findIdsByEmail(take(token));
        if (!ids.isEmpty()) {
            consentRepository.withdrawTalentPool(ids, clock.instant());
        }
        requestRepository.save(PrivacyRequest.done(RequestType.WITHDRAWAL, ids, ACTOR, clock.instant()));
    }

    /** Returns IN_PROGRESS, or WAITING_FOR_ADMIN for somebody who was hired. */
    public RequestStatus erase(String token) {
        PrivacyRequest request = transaction.execute(status -> {
            String email = take(token);
            List<CandidateLifecycle.State> states = candidates.findIdsByEmail(email).stream()
                    .flatMap(id -> candidates.lock(id).stream()).toList();
            List<Long> ids = states.stream().map(CandidateLifecycle.State::candidateId).toList();
            if (states.stream().anyMatch(CandidateLifecycle.State::hired)) {
                return requestRepository.save(PrivacyRequest.routeToAdmin(email, ids, clock.instant(),
                        settingsRepository.load().requestDueDays()));
            }
            return erasures.start(RequestType.ERASURE, email, ids);
        });
        if (request.getStatus() == RequestStatus.IN_PROGRESS) {
            erasures.deleteFiles(request.getId());
        }
        return request.getStatus();
    }

    private String take(String token) {
        return linkRepository.take(SecureTokens.sha256Hex(token), clock.instant())
                .orElseThrow(PrivacyRuleViolation::linkUnavailable).email();
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }
}
