package com.paylink.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "paylink.payments.enabled=false")
class AdminTotalsTest {

  private static final LocalDate TOTALS_DAY = LocalDate.of(2020, 3, 15);
  private static final LocalDate EMPTY_DAY = LocalDate.of(2020, 4, 16);
  private static final LocalDate CONTROLLER_DAY = LocalDate.of(2020, 5, 20);

  @Autowired
  private JdbcTemplate jdbc;
  @Autowired
  private DailyTotalsService totals;
  @Autowired
  private AccountApplicationService accounts;
  @Autowired
  private AccountRepositoryPort accountRepository;

  private UUID admin;
  private UUID customer;

  @BeforeEach
  void prepare() {
    for (LocalDate day : List.of(TOTALS_DAY, EMPTY_DAY, CONTROLLER_DAY)) {
      jdbc.update("DELETE FROM commissions WHERE payment_id IN (SELECT id FROM payments "
              + "WHERE created_at >= ? AND created_at < ?)", day.atStartOfDay(), day.plusDays(1).atStartOfDay());
      jdbc.update("DELETE FROM payments WHERE created_at >= ? AND created_at < ?",
              day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }
    String unique = UUID.randomUUID().toString();
    admin = accountRepository.save(new Account("Totals Admin", "+209" + suffix(unique),
            "totals-admin-" + unique + "@paylink.test", "not-used", Role.ADMIN)).getId();
    customer = accounts.register("Totals Customer", "+208" + suffix(unique),
            "totals-customer-" + unique + "@paylink.test", "password123".toCharArray(),
            Role.CUSTOMER, null).getId();
  }

  @Test
  void reportsPaymentsFeesCommissionsAndFailuresForTheSelectedDay() {
    UUID completed = payment(customer, TOTALS_DAY, "COMPLETED", "100.00", "2.50");
    payment(customer, TOTALS_DAY, "FAILED", "50.00", "2.50");
    jdbc.update("INSERT INTO commissions (id, payment_id, agent_account_id, amount, created_at) "
                    + "VALUES (?, ?, ?, ?, ?)", UUID.randomUUID(), completed, admin,
            new BigDecimal("1.00"), Timestamp.valueOf(TOTALS_DAY.atTime(10, 5)));

    DailyTotalsService.DailyTotals result = totals.totals(TOTALS_DAY, admin);

    assertThat(result.paymentCount()).isEqualTo(2);
    assertThat(result.paymentAmount()).isEqualByComparingTo("150.00");
    assertThat(result.feesEarned()).isEqualByComparingTo("2.50");
    assertThat(result.commissionsPaid()).isEqualByComparingTo("1.00");
    assertThat(result.failuresPerBiller()).containsExactly(Map.entry("ELECTROCO", 1));
  }

  @Test
  void aDayWithNoPaymentsShowsZeros() {
    payment(customer, TOTALS_DAY, "COMPLETED", "100.00", "2.50");

    DailyTotalsService.DailyTotals result = totals.totals(EMPTY_DAY, admin);

    assertThat(result.paymentCount()).isZero();
    assertThat(result.paymentAmount()).isEqualByComparingTo("0.00");
    assertThat(result.feesEarned()).isEqualByComparingTo("0.00");
    assertThat(result.commissionsPaid()).isEqualByComparingTo("0.00");
    assertThat(result.failuresPerBiller()).isEmpty();
  }

  @Test
  void aNonAdminIsDenied() {
    assertThatThrownBy(() -> totals.totals(TOTALS_DAY, customer))
            .isInstanceOf(NotAnAdminException.class);
  }

  @Test
  void theControllerAnswersAnAdminAndRefusesANonAdmin() {
    payment(customer, CONTROLLER_DAY, "COMPLETED", "100.00", "2.50");
    AdminTotalsController controller = new AdminTotalsController(totals);

    AdminTotalsController.DailyTotalsView view = controller.dailyTotals(CONTROLLER_DAY, admin);

    assertThat(view.date()).isEqualTo(CONTROLLER_DAY.toString());
    assertThat(view.paymentCount()).isEqualTo(1);
    assertThat(view.paymentAmount()).isEqualByComparingTo("100.00");
    assertThat(view.failuresPerBiller()).isEmpty();

    assertThatThrownBy(() -> controller.dailyTotals(CONTROLLER_DAY, customer))
            .isInstanceOf(NotAnAdminException.class);
    ResponseEntity<String> denied = controller.notAnAdmin(new NotAnAdminException(customer));
    assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
  }

  private UUID payment(UUID customerId, LocalDate day, String status, String amount, String fee) {
    UUID paymentId = UUID.randomUUID();
    UUID walletId = jdbc.queryForObject(
            "SELECT id FROM wallets WHERE account_id = ?", UUID.class, customerId);
    jdbc.update("INSERT INTO payments (id, reference, customer_account_id, wallet_id, "
                    + "biller_service_id, biller_account_ref, idempotency_key, amount, fee_amount, "
                    + "total_amount, status, created_at) VALUES (?, ?, ?, ?, "
                    + "(SELECT id FROM biller_services WHERE code = 'ELECTRICITY'), ?, ?, ?, ?, ?, ?, ?)",
            paymentId, "TOTALS-" + paymentId, customerId, walletId, "meter-" + paymentId,
            "totals-idem-" + paymentId, new BigDecimal(amount), new BigDecimal(fee),
            new BigDecimal(amount).add(new BigDecimal(fee)), status,
            Timestamp.valueOf(day.atTime(10, 0)));
    return paymentId;
  }

  private static String suffix(String value) {
    return value.replace("-", "").substring(0, 9);
  }
}
