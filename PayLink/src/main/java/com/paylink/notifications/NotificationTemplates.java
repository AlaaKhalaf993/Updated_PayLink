package com.paylink.notifications;
import com.paylink.shared.PaymentEvent;
import org.springframework.stereotype.Component;

/** Builds the message text: amount, reference, and the reason on FAILED or REJECTED (FR-22). */
@Component
public class NotificationTemplates {

public String messageFor(PaymentEvent event) {
String amount = event.amount().amount().toPlainString();
String reference = event.reference().value();

if (event.isFailure()) {
String what = "REJECTED".equals(event.newStatus()) ? "was rejected" : "failed";
return "Payment of " + amount + " EGP for " + reference + " " + what + ": " + reason(event) + ".";
}
return "Payment of " + amount + " EGP for " + reference + " is " + event.newStatus() + ".";
}

private String reason(PaymentEvent event) {
String reason = event.failureReason();
return reason == null || reason.isBlank() ? "no reason given" : reason;
}
}