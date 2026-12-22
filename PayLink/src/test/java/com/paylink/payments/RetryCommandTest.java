package com.paylink.payments;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerOutcome;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RetryCommandTest {

  private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  private static final UUID PAYMENT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

  private final BillerAdapter biller = mock(BillerAdapter.class);
  private final PaymentService payments = mock(PaymentService.class);
  private final RetryCommand command = new RetryCommand(biller, payments);

  @Test
  void settlesThePaymentWhenTheBillerConfirmsIt() {
    when(biller.status(any(Reference.class))).thenReturn(Optional.of(BillerOutcome.CONFIRMED));

    assertTrue(command.execute(unknownPayment()));
    verify(payments).resolveUnknown(PAYMENT_ID, true);
  }

  @Test
  void failsThePaymentWhenTheBillerRefusesIt() {
    when(biller.status(any(Reference.class))).thenReturn(Optional.of(BillerOutcome.REFUSED));

    assertTrue(command.execute(unknownPayment()));
    verify(payments).resolveUnknown(PAYMENT_ID, false);
  }

  @Test
  void leavesThePaymentAloneWhenTheBillerCannotBeAsked() {
    when(biller.status(any(Reference.class))).thenReturn(Optional.empty());

    assertFalse(command.execute(unknownPayment()));
    verify(payments, never()).resolveUnknown(any(), any(Boolean.class));
  }

  private static Payment unknownPayment() {
    return new Payment(PAYMENT_ID, ACCOUNT, new BillerId("ELECTRO"), new ServiceId("METER"),
        "M-1", "key-1", new Reference("ref-1"), new Money(new BigDecimal("180.50")),
        new Money(new BigDecimal("2.00")), PaymentStatus.UNKNOWN, null);
  }
}
