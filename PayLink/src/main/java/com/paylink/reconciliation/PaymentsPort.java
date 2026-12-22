package com.paylink.reconciliation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port to the payments module. Implemented by payments in Phase 3. */
public interface PaymentsPort {

    Optional<PaymentView> findByReference(String reference);

    /**
     * The payments still UNKNOWN for one biller. A settlement file only speaks for its own
     * biller, so the sweep is scoped: an ElectroCo file must never close an AquaCo payment.
     */
    List<PaymentView> unknownPayments(UUID billerId);

    /** settled = true when the biller confirms the payment, false when the file does not list it. */
    void resolveUnknown(UUID paymentId, boolean settled);
}
