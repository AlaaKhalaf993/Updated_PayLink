package com.paylink.payments.adapter;

import com.paylink.catalog.BillerEntity;
import com.paylink.catalog.BillerRepository;
import com.paylink.payments.JdbcPaymentRepository;
import com.paylink.payments.Payment;
import com.paylink.payments.PaymentService;
import com.paylink.payments.PaymentStatus;
import com.paylink.reconciliation.PaymentView;
import com.paylink.reconciliation.PaymentsPort;
import com.paylink.shared.Reference;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Gives reconciliation the payments it needs, read straight from the payments tables. */
@Component
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class ReconciliationPaymentsAdapter implements PaymentsPort {

  private final JdbcPaymentRepository payments;
  private final PaymentService service;
  private final BillerRepository billers;

  public ReconciliationPaymentsAdapter(JdbcPaymentRepository payments, PaymentService service,
      BillerRepository billers) {
    this.payments = payments;
    this.service = service;
    this.billers = billers;
  }

  @Override
  public Optional<PaymentView> findByReference(String reference) {
    return payments.findByReference(new Reference(reference))
            .map(ReconciliationPaymentsAdapter::view);
  }

  /**
   * Only the UNKNOWN payments of the biller whose file we are reconciling. A payment carries the
   * biller code, while a settlement file carries the billers table id, so the code is resolved
   * through the catalog first. An unknown biller id yields nothing rather than a system-wide sweep.
   */
  @Override
  public List<PaymentView> unknownPayments(UUID billerId) {
    if (billerId == null) {
      return List.of();
    }
    String code = billers.findById(billerId).map(BillerEntity::getCode).orElse(null);
    if (code == null) {
      return List.of();
    }
    return payments.findByStatus(PaymentStatus.UNKNOWN).stream()
            .filter(payment -> code.equals(payment.billerId().value()))
            .map(ReconciliationPaymentsAdapter::view)
            .toList();
  }

  @Override
  public void resolveUnknown(UUID paymentId, boolean settled) {
    service.resolveUnknown(paymentId, settled);
  }

  private static PaymentView view(Payment payment) {
    return new PaymentView(payment.id(), payment.status().name(), payment.amount().amount());
  }
}
