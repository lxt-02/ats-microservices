package com.ats.shared.storage;

import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.exception.RuleViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * NFR-SEC-08: sends an upload to ClamAV (command INSTREAM). When a scanner is configured but does not answer, the
 * upload is refused, because an unchecked file must not get in.
 */
@Component
public class VirusScanner {

    private static final Logger log = LoggerFactory.getLogger(VirusScanner.class);
    private static final int CHUNK = 64 * 1024;
    private static final int CONNECT_MILLIS = 2_000;
    private static final int ANSWER_MILLIS = 20_000;

    private final FileProtectionProperties properties;

    public VirusScanner(FileProtectionProperties properties) {
        this.properties = properties;
        if (properties.clamavHost().isEmpty()) {
            log.warn("Uploads are not scanned for viruses: ats.files.clamav-host is not set");
        }
    }

    public void check(byte[] content) {
        if (properties.clamavHost().isEmpty()) {
            return;
        }
        String answer;
        try {
            answer = ask(content);
        } catch (IOException ex) {
            throw new ExternalServiceException("The file could not be checked for viruses. Please try again later.", ex);
        }
        if (answer.endsWith("FOUND")) {
            log.warn("Refused an upload: {}", answer);
            throw new RuleViolationException("FILE_R1", "This file contains a virus and was not accepted.", true);
        }
        if (!answer.endsWith("OK")) {
            throw new ExternalServiceException("The file could not be checked for viruses. Please try again later.",
                    new IOException("ClamAV: " + answer));
        }
    }

    private String ask(byte[] content) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(properties.clamavHost(), properties.clamavPort()), CONNECT_MILLIS);
            socket.setSoTimeout(ANSWER_MILLIS);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            for (int start = 0; start < content.length; start += CHUNK) {
                int length = Math.min(CHUNK, content.length - start);
                out.writeInt(length);
                out.write(content, start, length);
            }
            out.writeInt(0);
            out.flush();
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8).replace("\0", "")
                    .trim();
        }
    }
}
