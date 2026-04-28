package com.payguard.notification.web;

import com.payguard.common.enums.FraudDecision;
import com.payguard.notification.dto.AlertResponse;
import com.payguard.notification.mapper.AlertMapper;
import com.payguard.notification.service.AlertService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Query and acknowledge fraud alerts")
public class AlertController {

    private final AlertService alertService;
    private final AlertMapper alertMapper;

    @GetMapping("/{id}")
    public ResponseEntity<AlertResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(alertMapper.toResponse(alertService.getById(id)));
    }

    // Optional request params — all nullable — let the service decide which repository
    // method to call based on which filters are present.
    @GetMapping
    public ResponseEntity<Page<AlertResponse>> getAll(
            @RequestParam(required = false) FraudDecision decision,
            @RequestParam(required = false) Boolean acknowledged,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(
                alertService.getAlerts(decision, acknowledged, pageable).map(alertMapper::toResponse));
    }

    // PATCH rather than PUT: partial update — only the acknowledged field changes.
    // No request body needed; the action is encoded in the URL path.
    @PatchMapping("/{id}/acknowledge")
    public ResponseEntity<AlertResponse> acknowledge(@PathVariable UUID id) {
        return ResponseEntity.ok(alertMapper.toResponse(alertService.acknowledge(id)));
    }
}
