package com.paylink.payments.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.catalog.BillerEntity;
import com.paylink.catalog.BillerRepository;
import com.paylink.payments.JdbcPaymentRepository;
import com.paylink.payments.Payment;
import com.paylink.payments.PaymentService;
import com.paylink.payments.PaymentStatus;
import com.paylink.reconciliation.PaymentView;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReconciliationPaymentsAdapterTest {

  private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  private static final UUID PAYMENT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

  private final JdbcPaymentRepository payments = mock(JdbcPaymentRepository.class);
  private final PaymentService service = mock(PaymentService.class);
  private final BillerRepository billers = mock(BillerRepository.class);
  private final ReconciliationPaymentsAdapter adapter =
      new ReconciliationPaymentsAdapter(payments, service, billers);

  @Test
  void findsAPaymentByItsReference() {
    when(payments.findByReference(any(Reference.class)))
        .thenReturn(Optional.of(payment(PaymentStatus.COMPLETED)));

    Optional<PaymentView> found = adapter.findByReference("ref-1");

    assertEquals(PAYMENT_ID, found.orElseThrow().paymentId());
    assertEquals("COMPLETED", found.orElseThrow().status());
    assertEquals(new BigDecimal("180.50"), found.orElseThrow().amount());
  }

  @Test
  void reportsAMissingReferenceAsEmpty() {
    when(payments.findByReference(any(Reference.class))).thenReturn(Optional.empty());

    assertTrue(adapter.findByReference("ref-1").isEmpty());
  }

  @Test
  void listsOnlyTheUnknownPaymentsOfThatBiller() {
    UUID electroCo = UUID.randomUUID();
    BillerEntity entity = mock(BillerEntity.class);
    when(entity.getCode()).thenReturn("ELECTRO");
    when(billers.findById(electroCo)).thenReturn(Optional.of(entity));
    Payment electro = payment(PaymentStatus.UNKNOWN, "ELECTRO");
    Payment aqua = payment(PaymentStatus.UNKNOWN, "AQUACO");
    when(payments.findByStatus(PaymentStatus.UNKNOWN)).thenReturn(List.of(electro, aqua));

    List<PaymentView> unknown = adapter.unknownPayments(electroCo);

    assertEquals(1, unknown.size());
    assertEquals("UNKNOWN", unknown.get(0).status());
  }

  @Test
  void anUnknownBillerIdSweepsNothing() {
    when(billers.findById(any())).thenReturn(Optional.empty());
    when(payments.findByStatus(PaymentStatus.UNKNOWN))
        .thenReturn(List.of(payment(PaymentStatus.UNKNOWN, "AQUACO")));

    assertTrue(adapter.unknownPayments(UUID.randomUUID()).isEmpty());
  }

  @Test
  void asksPaymentsToSettleThePayment() {
    adapter.resolveUnknown(PAYMENT_ID, true);
    adapter.resolveUnknown(PAYMENT_ID, false);

    verify(service).resolveUnknown(PAYMENT_ID, true);
    verify(service).resolveUnknown(PAYMENT_ID, false);
  }

  private static Payment payment(PaymentStatus status) {
    return payment(status, "ELECTRO");
  }

  private static Payment payment(PaymentStatus status, String billerCode) {
    return new Payment(PAYMENT_ID, ACCOUNT, new BillerId(billerCode), new ServiceId("METER"),
        "M-1", "key-1", new Reference("ref-1"), new Money(new BigDecimal("180.50")),
        new Money(new BigDecimal("2.00")), status, null);
  }
}
