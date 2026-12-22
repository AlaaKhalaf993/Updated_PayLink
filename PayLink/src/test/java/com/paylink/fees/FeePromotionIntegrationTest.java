package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.payments.FeePort;
import com.paylink.shared.Money;
import com.paylink.shared.ServiceId;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Verifies a biller-specific promotion overrides its normal fee only in its date window. */
@SpringBootTest(properties = "paylink.payments.enabled=false")
class FeePromotionIntegrationTest {
    @Autowired
    private AccountRepositoryPort accounts;
    @Autowired
    private FeeConfigurationService feeConfiguration;
    @Autowired
    private FeePort fees;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @Transactional
    void promotionMakesOnlyTheChosenBillerFeeZeroDuringConfiguredPeriod() {
        String unique = UUID.randomUUID().toString();
        Account admin = accounts.save(new Account("Fee Admin", "+206" + suffix(unique),
                "fee-admin-" + unique + "@paylink.test", "not-used", Role.ADMIN));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        feeConfiguration.createPromotion("ELECTROCO", now.minusMinutes(1), now.plusMinutes(5),
                "Approved launch promotion", admin.getId());

        assertThat(fees.feeFor(new ServiceId("ELECTRICITY"), Money.of("350.00")).amount())
                .isEqualByComparingTo("0.00");
        assertThat(fees.feeFor(new ServiceId("WATER"), Money.of("350.00")).amount())
                .isEqualByComparingTo("2.50");
    }

    @Test
    @Transactional
    void promotionStartAndEndAreInclusiveAndOutsideInstantsUseTheNormalFee() {
        LocalDateTime boundary = LocalDateTime.of(2026, 12, 18, 10, 0);
        UUID billerId = jdbc.queryForObject("SELECT id FROM billers WHERE code = 'ELECTROCO'",
                UUID.class);
        jdbc.update("INSERT INTO promotions (id, biller_id, start_date, end_date, fee_override) "
                        + "VALUES (?, ?, ?, ?, 0.00)", UUID.randomUUID(), billerId,
                boundary, boundary);

        FeeCalculationAdapter atBoundary = new FeeCalculationAdapter(jdbc,
                Clock.fixed(boundary.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        FeeCalculationAdapter before = new FeeCalculationAdapter(jdbc,
                Clock.fixed(boundary.minusSeconds(1).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
        FeeCalculationAdapter after = new FeeCalculationAdapter(jdbc,
                Clock.fixed(boundary.plusSeconds(1).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

        assertThat(atBoundary.feeFor(new ServiceId("ELECTRICITY"), Money.of("100.00")).amount())
                .isEqualByComparingTo("0.00");
        assertThat(before.feeFor(new ServiceId("ELECTRICITY"), Money.of("100.00")).amount())
                .isEqualByComparingTo("2.50");
        assertThat(after.feeFor(new ServiceId("ELECTRICITY"), Money.of("100.00")).amount())
                .isEqualByComparingTo("2.50");
    }

    private static String suffix(String value) {
        return value.replace("-", "").substring(0, 9);
    }
}
