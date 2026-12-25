package com.ats.sla.application.service;

import com.ats.sla.application.contract.WorkingDays;
import com.ats.sla.domain.repository.SlaSettingsRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class WorkingDaysService implements WorkingDays {

    private final SlaSettingsRepository settingsRepository;

    public WorkingDaysService(SlaSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Override
    public boolean isWorkingDay(LocalDate day) {
        return settingsRepository.load().calendar().isWorkingDay(day);
    }
}
