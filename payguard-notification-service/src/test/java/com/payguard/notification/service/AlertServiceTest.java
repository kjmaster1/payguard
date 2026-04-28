package com.payguard.notification.service;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.notification.domain.Alert;
import com.payguard.notification.exception.AlertNotFoundException;
import com.payguard.notification.repository.AlertRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock private AlertRepository alertRepository;
    @InjectMocks private AlertService alertService;

    private FraudDecisionEvent buildEvent(UUID txId, FraudDecision decision) {
        return new FraudDecisionEvent(
                txId, UUID.randomUUID(), new BigDecimal("500.00"), "GBP",
                decision, 55, "high amount; suspicious ip", Instant.now()
        );
    }

    @Test
    void createAlert_newEvent_savesAlertWithCorrectFields() {
        // GIVEN
        UUID txId = UUID.randomUUID();
        FraudDecisionEvent event = buildEvent(txId, FraudDecision.REVIEW);

        when(alertRepository.findByTransactionId(txId)).thenReturn(Optional.empty());
        when(alertRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // WHEN
        alertService.createAlert(event);

        // THEN
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());

        Alert saved = captor.getValue();
        assertThat(saved.getTransactionId()).isEqualTo(txId);
        assertThat(saved.getDecision()).isEqualTo(FraudDecision.REVIEW);
        assertThat(saved.getRiskScore()).isEqualTo(55);
        assertThat(saved.isAcknowledged()).isFalse();
        assertThat(saved.getId()).isNotNull();
    }

    @Test
    void createAlert_duplicateDelivery_skipsReprocessing() {
        // GIVEN — alert already exists for this transaction
        UUID txId = UUID.randomUUID();
        when(alertRepository.findByTransactionId(txId))
                .thenReturn(Optional.of(new Alert()));

        // WHEN
        alertService.createAlert(buildEvent(txId, FraudDecision.BLOCKED));

        // THEN — save must never be called
        verify(alertRepository, never()).save(any());
    }

    @Test
    void acknowledge_existingAlert_setsAcknowledgedTrue() {
        // GIVEN
        UUID alertId = UUID.randomUUID();
        Alert alert = Alert.builder()
                .id(alertId)
                .transactionId(UUID.randomUUID())
                .acknowledged(false)
                .build();

        when(alertRepository.findById(alertId)).thenReturn(Optional.of(alert));

        // WHEN
        Alert result = alertService.acknowledge(alertId);

        // THEN — Hibernate dirty-checking updates the managed entity in place
        assertThat(result.isAcknowledged()).isTrue();
        verify(alertRepository, never()).save(any()); // no explicit save needed
    }

    @Test
    void acknowledge_unknownId_throwsAlertNotFoundException() {
        UUID unknownId = UUID.randomUUID();
        when(alertRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> alertService.acknowledge(unknownId))
                .isInstanceOf(AlertNotFoundException.class)
                .hasMessageContaining(unknownId.toString());
    }
}
