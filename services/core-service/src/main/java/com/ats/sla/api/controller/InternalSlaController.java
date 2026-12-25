package com.ats.sla.api.controller;

import com.ats.sla.application.contract.SlaAlertEmail;
import com.ats.sla.application.usecase.QueryStageClocksUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** For notification-service. 204 when there is nobody to write to or the application has moved on. */
@RestController
@RequestMapping("/internal/sla-alerts")
public class InternalSlaController {

    private final QueryStageClocksUseCase useCase;

    public InternalSlaController(QueryStageClocksUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/{id}/email")
    public ResponseEntity<SlaAlertEmail> email(@PathVariable Long id) {
        return useCase.email(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
