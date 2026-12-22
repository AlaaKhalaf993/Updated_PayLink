package com.paylink.reconciliation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stands in for payments while paylink.payments.enabled is false, so the context still
 * starts. The real implementation is
 * com.paylink.payments.adapter.ReconciliationPaymentsAdapter.
 */
@Component
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "false",
        matchIfMissing = true)
public class StubPaymentsPort implements PaymentsPort {

    @Override
    public Optional<PaymentView> findByReference(String reference) {
        return Optional.empty();
    }

    @Override
    public List<PaymentView> unknownPayments(UUID billerId) {
        return List.of();
    }

    @Override
    public void resolveUnknown(UUID paymentId, boolean settled) {
    }
}
