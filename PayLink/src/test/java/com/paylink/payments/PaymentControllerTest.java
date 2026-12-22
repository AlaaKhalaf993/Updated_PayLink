package com.paylink.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.billers.BillerAdapters;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class PaymentControllerTest {

  private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
  private static final UUID PAYMENT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

  private final PaymentService service = mock(PaymentService.class);
  private final JdbcPaymentRepository payments = mock(JdbcPaymentRepository.class);
  private final BillerAdapters billers = mock(BillerAdapters.class);
  private final FeePort feePort = mock(FeePort.class);
  private final PaymentController controller =
          new PaymentController(service, payments, billers, feePort);

  @Test
  void paysAValidRequest() {
    when(service.pay(any())).thenReturn(payment(PaymentStatus.COMPLETED, null));

    PaymentController.PaymentView view = controller.pay("key-1", request(ACCOUNT,
            "ELECTRO", "METER", "M-1", new BigDecimal("180.50")));

    assertEquals(PAYMENT_ID, view.id());
    assertEquals("COMPLETED", view.status());
    assertEquals(new BigDecimal("180.50"), view.amount());
  }

  @Test
  void forwardsOptionalAgentAttributionToPaymentService() {
    UUID agentId = UUID.randomUUID();
    when(service.pay(any())).thenReturn(payment(PaymentStatus.COMPLETED, null));

    controller.pay("agent-key", new PaymentController.PayRequest(ACCOUNT, "ELECTRO", "METER",
            "M-1", new BigDecimal("180.50"), agentId));

    ArgumentCaptor<PayCommand> command = forClass(PayCommand.class);
    verify(service).pay(command.capture());
    assertEquals(agentId, command.getValue().agentAccountId());
  }

  @Test
  void rejectsARequestWithoutAnAccount() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1", request(null, "ELECTRO", "METER", "M-1", BigDecimal.ONE)));
  }

  @Test
  void rejectsARequestWithoutAnAmount() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1", request(ACCOUNT, "ELECTRO", "METER", "M-1", null)));
  }

  @Test
  void rejectsANonPositiveAmount() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1", request(ACCOUNT, "ELECTRO", "METER", "M-1", BigDecimal.ZERO)));
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1",
                    request(ACCOUNT, "ELECTRO", "METER", "M-1", new BigDecimal("-1.00"))));
  }

  @Test
  void rejectsAnAmountWithMoreThanTwoDecimals() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1",
                    request(ACCOUNT, "ELECTRO", "METER", "M-1", new BigDecimal("10.123"))));
  }

  @Test
  void rejectsAnEmptyIdempotencyKey() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("  ", request(ACCOUNT, "ELECTRO", "METER", "M-1", BigDecimal.ONE)));
  }

  @Test
  void rejectsAnIdempotencyKeyLongerThanTheColumn() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("k".repeat(101),
                    request(ACCOUNT, "ELECTRO", "METER", "M-1", BigDecimal.ONE)));
  }

  @Test
  void rejectsARequestWithoutABillerAccountRef() {
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1", request(ACCOUNT, "ELECTRO", "METER", null, BigDecimal.ONE)));
    assertThrows(IllegalArgumentException.class,
            () -> controller.pay("key-1", request(ACCOUNT, "ELECTRO", "METER", "  ", BigDecimal.ONE)));
  }

  @Test
  void findsAPaymentById() {
    when(payments.findById(PAYMENT_ID))
            .thenReturn(Optional.of(payment(PaymentStatus.SENT_TO_BILLER, null)));

    ResponseEntity<PaymentController.PaymentView> found = controller.byId(PAYMENT_ID);

    assertEquals(HttpStatus.OK, found.getStatusCode());
    assertEquals("SENT_TO_BILLER", found.getBody().status());
  }

  @Test
  void answersNotFoundForAnUnknownPaymentId() {
    when(payments.findById(PAYMENT_ID)).thenReturn(Optional.empty());

    assertEquals(HttpStatus.NOT_FOUND, controller.byId(PAYMENT_ID).getStatusCode());
  }

  @Test
  void findsAPaymentByReference() {
    when(payments.findByReference(any(Reference.class)))
            .thenReturn(Optional.of(payment(PaymentStatus.UNKNOWN, "Biller did not answer")));

    ResponseEntity<PaymentController.PaymentView> found = controller.byReference("ref-1");

    assertEquals(HttpStatus.OK, found.getStatusCode());
    assertEquals("Biller did not answer", found.getBody().failureReason());
  }

  @Test
  void answersNotFoundForAnUnknownReference() {
    when(payments.findByReference(any(Reference.class))).thenReturn(Optional.empty());

    assertEquals(HttpStatus.NOT_FOUND, controller.byReference("ref-1").getStatusCode());
  }

  @Test
  void returnsTheStatusHistory() {
    when(payments.history(PAYMENT_ID)).thenReturn(List.of("INITIATED", "FUNDS_HELD"));

    assertEquals(List.of("INITIATED", "FUNDS_HELD"), controller.history(PAYMENT_ID));
  }

  @Test
  void answersBadRequestForAnInvalidBody() {
    ResponseEntity<String> answer =
            controller.badRequest(new IllegalArgumentException("Invalid payment request"));

    assertEquals(HttpStatus.BAD_REQUEST, answer.getStatusCode());
    assertEquals("Invalid payment request", answer.getBody());
  }

  @Test
  void answersConflictForARepeatedKey() {
    ResponseEntity<String> conflict =
            controller.conflict(new IdempotencyConflictException("key-1"));
    ResponseEntity<String> inProgress =
            controller.conflict(new IdempotencyInProgressException("key-1"));

    assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
    assertEquals(HttpStatus.CONFLICT, inProgress.getStatusCode());
  }

  @Test
  void answersUnprocessableForAnUnknownForeignKey() {
    ResponseEntity<String> answer =
            controller.unknownData(new DataIntegrityViolationException("fk"));

    assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, answer.getStatusCode());
    assertEquals("Unknown account, wallet, biller or service", answer.getBody());
  }

  private static PaymentController.PayRequest request(UUID accountId, String billerCode,
                                                      String serviceCode, String billerAccountRef, BigDecimal amount) {
    return new PaymentController.PayRequest(accountId, billerCode, serviceCode,
            billerAccountRef, amount);
  }

  private static Payment payment(PaymentStatus status, String failureReason) {
    return new Payment(PAYMENT_ID, ACCOUNT, new BillerId("ELECTRO"), new ServiceId("METER"),
            "M-1", "key-1", new Reference("ref-1"), new Money(new BigDecimal("180.50")),
            new Money(new BigDecimal("2.00")), status, failureReason);
  }
}
