package com.paylink.notifications;
import static org.assertj.core.api.Assertions.assertThat;
import com.paylink.shared.Money;
import com.paylink.shared.PaymentEvent;
import com.paylink.shared.Reference;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationTemplatesTest {

private final NotificationTemplates templates = new NotificationTemplates();

@Test
void completedMessageCarriesTheAmountAndTheReference() {
PaymentEvent event = new PaymentEvent(UUID.randomUUID(), UUID.randomUUID(),
new Reference("REF-2026-0001"), Money.of("250.00"), "COMPLETED", null, null);

assertThat(templates.messageFor(event))
.contains("250.00", "REF-2026-0001", "COMPLETED");
}

@Test
void failedMessageCarriesTheReason() {
PaymentEvent event = new PaymentEvent(UUID.randomUUID(), UUID.randomUUID(),
new Reference("REF-2026-0001"), Money.of("250.00"), "FAILED",
"Biller refused the payment", null);

assertThat(templates.messageFor(event))
.contains("250.00", "REF-2026-0001", "Biller refused the payment");
}
}