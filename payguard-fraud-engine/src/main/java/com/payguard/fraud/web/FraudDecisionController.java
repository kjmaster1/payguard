package com.payguard.fraud.web;

import com.payguard.fraud.dto.FraudDecisionResponse;
import com.payguard.fraud.mapper.FraudDecisionMapper;
import com.payguard.fraud.service.FraudDetectionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fraud")
@RequiredArgsConstructor
@Tag(name = "Fraud Decisions", description = "Query fraud engine decisions by transaction ID or across all transactions")
public class FraudDecisionController {

    private final FraudDetectionService fraudDetectionService;
    private final FraudDecisionMapper mapper;

    @GetMapping("/decisions/{transactionId}")
    public ResponseEntity<FraudDecisionResponse> getByTransactionId(@PathVariable UUID transactionId) {
        return ResponseEntity.ok(mapper.toResponse(fraudDetectionService.getByTransactionId(transactionId)));
    }

    @GetMapping("/decisions")
    public ResponseEntity<Page<FraudDecisionResponse>> getAll(
            @PageableDefault(size = 20, sort = "decidedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(fraudDetectionService.getDecisions(pageable).map(mapper::toResponse));
    }
}
