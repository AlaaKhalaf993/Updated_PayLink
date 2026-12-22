package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "paylink.payments.enabled=false")
@Transactional
class FeeConfigurationAuthorizationIntegrationTest {

    @Autowired
    private FeeConfigurationService configuration;
    @Autowired
    private AccountRepositoryPort accounts;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    void onlyAdminCanChangeFeesAndLimitsAndSuccessfulChangesAreAudited() {
        Account customer = account(Role.CUSTOMER);
        BigDecimal originalFee = fee("ELECTROCO");
        BigDecimal originalLimit = limit("DAILY_BASIC");
        var fixedFee = new FeeConfigurationService.FeeRuleCommand("FIXED",
                new BigDecimal("3.00"), null, null, null, null, null, "test update");

        assertThatThrownBy(() -> configuration.updateFeeRule("ELECTROCO", fixedFee,
                customer.getId())).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only an administrator");
        assertThatThrownBy(() -> configuration.updateFraudLimits(
                Map.of("DAILY_BASIC", new BigDecimal("5100.00")), customer.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only an administrator");
        assertThat(fee("ELECTROCO")).isEqualByComparingTo(originalFee);
        assertThat(limit("DAILY_BASIC")).isEqualByComparingTo(originalLimit);
        assertThat(auditCount(customer.getId())).isZero();

        Account admin = account(Role.ADMIN);
        configuration.updateFeeRule("ELECTROCO", fixedFee, admin.getId());
        configuration.updateFraudLimits(Map.of("DAILY_BASIC", new BigDecimal("5100.00")),
                admin.getId());
        entityManager.flush();

        assertThat(fee("ELECTROCO")).isEqualByComparingTo("3.00");
        assertThat(limit("DAILY_BASIC")).isEqualByComparingTo("5100.00");
        assertThat(auditCount(admin.getId())).isEqualTo(2);
    }

    private Account account(Role role) {
        String unique = UUID.randomUUID().toString();
        Account saved = accounts.save(new Account("Fee Config " + role, "+" + role.ordinal()
                + unique.replace("-", "").substring(0, 10),
                "fee-config-" + role + "-" + unique + "@test.local", "hash", role));
        entityManager.flush();
        return saved;
    }

    private BigDecimal fee(String billerCode) {
        return jdbc.queryForObject("SELECT fr.fixed_amount FROM fee_rules fr JOIN billers b "
                + "ON b.id = fr.biller_id WHERE b.code = ? AND fr.is_active = TRUE",
                BigDecimal.class, billerCode);
    }

    private BigDecimal limit(String name) {
        return jdbc.queryForObject("SELECT value FROM limit_rules WHERE rule_name = ?",
                BigDecimal.class, name);
    }

    private long auditCount(UUID actorId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE actor_account_id = ?",
                Long.class, actorId);
    }
}
