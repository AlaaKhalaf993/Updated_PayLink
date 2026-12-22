package com.paylink.payments;

import com.paylink.billers.BillInfo;
import com.paylink.billers.BillInquiry;
import com.paylink.billers.BillNotFoundException;
import com.paylink.billers.BillerAdapter;
import com.paylink.billers.BillerAdapters;
import com.paylink.billers.BillerUnavailableException;
import com.paylink.billers.UnknownBillerException;
import com.paylink.shared.BillerId;
import com.paylink.shared.Money;
import com.paylink.shared.Reference;
import com.paylink.shared.ServiceId;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST API of payments. */
@RestController
@RequestMapping("/api/payments")
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class PaymentController {

  /** Body of a payment request. */
  public record PayRequest(UUID accountId, String billerCode, String serviceCode,
                           String billerAccountRef, BigDecimal amount, UUID agentAccountId) {
    public PayRequest(UUID accountId, String billerCode, String serviceCode,
                      String billerAccountRef, BigDecimal amount) {
      this(accountId, billerCode, serviceCode, billerAccountRef, amount, null);
    }
  }

  /** What the API shows about a payment. */
  public record PaymentView(UUID id, String reference, String status, BigDecimal amount,
                            BigDecimal fee, String failureReason) {

    static PaymentView of(Payment p) {
      return new PaymentView(p.id(), p.reference().value(), p.status().name(),
              p.amount().amount(), p.fee().amount(), p.failureReason());
    }
  }

  /** What an inquiry answers before the customer pays (US-08). */
  public record InquiryView(String billerAccountRef, BigDecimal amountDue, BigDecimal fee,
                            BigDecimal total) {
  }

  private final PaymentService service;
  private final JdbcPaymentRepository payments;
  private final BillerAdapters billers;
  private final FeePort fees;

  public PaymentController(PaymentService service, JdbcPaymentRepository payments,
                           BillerAdapters billers, FeePort fees) {
    this.service = service;
    this.payments = payments;
    this.billers = billers;
    this.fees = fees;
  }

  @PostMapping
  public PaymentView pay(@RequestHeader("Idempotency-Key") String key,
                         @RequestBody PayRequest body) {
    if (body.accountId() == null || body.amount() == null || body.amount().signum() <= 0
            || body.amount().stripTrailingZeros().scale() > 2 || key.isBlank() || key.length() > 100
            || body.billerAccountRef() == null || body.billerAccountRef().isBlank()) {
      throw new IllegalArgumentException("Invalid payment request");
    }
    return PaymentView.of(service.pay(new PayCommand(body.accountId(),
            new BillerId(body.billerCode()), new ServiceId(body.serviceCode()),
            body.billerAccountRef(), new Money(body.amount().setScale(2)), key,
            body.agentAccountId())));
  }

  /** Looks up the bill at the biller and adds the fee and the total (US-08). */
  @GetMapping("/inquiry")
  public InquiryView inquiry(@RequestParam("billerCode") String billerCode,
                             @RequestParam("serviceCode") String serviceCode,
                             @RequestParam("billerAccountRef") String billerAccountRef) {
    if (billerCode == null || billerCode.isBlank() || serviceCode == null
            || serviceCode.isBlank() || billerAccountRef == null || billerAccountRef.isBlank()) {
      throw new IllegalArgumentException(
              "billerCode, serviceCode and billerAccountRef are required");
    }
    BillerId billerId = new BillerId(billerCode);
    ServiceId serviceId = new ServiceId(serviceCode);
    BillerAdapter adapter = billers.forBiller(billerId);
    BillInfo bill = adapter.inquire(new BillInquiry(billerId, serviceId, billerAccountRef));
    Money fee = fees.feeFor(serviceId, bill.amountDue());
    return new InquiryView(bill.billerAccountRef(), bill.amountDue().amount(), fee.amount(),
            bill.amountDue().add(fee).amount());
  }

  @GetMapping("/{id}")
  public ResponseEntity<PaymentView> byId(@PathVariable("id") UUID id) {
    return ResponseEntity.of(payments.findById(id).map(PaymentView::of));
  }

  @GetMapping
  public ResponseEntity<PaymentView> byReference(@RequestParam("reference") String reference) {
    return ResponseEntity.of(
            payments.findByReference(new Reference(reference)).map(PaymentView::of));
  }

  @GetMapping("/{id}/history")
  public List<String> history(@PathVariable("id") UUID id) {
    return payments.history(id);
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<String> badRequest(IllegalArgumentException e) {
    return ResponseEntity.badRequest().body(e.getMessage());
  }

  @ExceptionHandler({IdempotencyConflictException.class, IdempotencyInProgressException.class})
  public ResponseEntity<String> conflict(RuntimeException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<String> unknownData(DataIntegrityViolationException e) {
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body("Unknown account, wallet, biller or service");
  }

  @ExceptionHandler(UnknownBillerException.class)
  public ResponseEntity<String> unknownBiller(UnknownBillerException e) {
    return ResponseEntity.badRequest().body(e.getMessage());
  }

  @ExceptionHandler(BillNotFoundException.class)
  public ResponseEntity<String> noBill(BillNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
  }

  @ExceptionHandler(BillerUnavailableException.class)
  public ResponseEntity<String> billerDown(BillerUnavailableException e) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(e.getMessage());
  }
}
