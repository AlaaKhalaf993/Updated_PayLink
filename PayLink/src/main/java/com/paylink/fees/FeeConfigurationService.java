package com.paylink.fees;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.exception.AccountNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.shared.AuditLogService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin use cases for fee rules, promotions and fraud limits (FR-16, FR-24). */
@Service
public class FeeConfigurationService {
    public record FeeRuleCommand(String feeType, BigDecimal fixedAmount, BigDecimal percentage,
            BigDecimal minFee, BigDecimal threshold, BigDecimal feeBelow, BigDecimal feeAbove,
            String reason) { }

    private final JdbcTemplate jdbc;
    private final AccountRepositoryPort accounts;
    private final AuditLogService audit;

    public FeeConfigurationService(JdbcTemplate jdbc, AccountRepositoryPort accounts,
            AuditLogService audit) {
        this.jdbc = jdbc;
        this.accounts = accounts;
        this.audit = audit;
    }

    @Transactional
    public UUID updateFeeRule(String billerCode, FeeRuleCommand command, UUID actorId) {
        requireAdmin(actorId);
        validateFeeRule(command);
        UUID billerId = jdbc.query("SELECT id FROM billers WHERE code = ?",
                (rs, row) -> rs.getObject(1, UUID.class), billerCode)
                .stream().findFirst().orElseThrow(() ->
                        new IllegalArgumentException("Unknown biller: " + billerCode));
        jdbc.update("UPDATE fee_rules SET is_active = FALSE WHERE biller_id = ?", billerId);
        UUID feeRuleId = UUID.randomUUID();
        jdbc.update("INSERT INTO fee_rules (id, biller_id, fee_type, fixed_amount, percentage, "
                        + "min_fee, tier_threshold, fee_below_threshold, fee_above_threshold, "
                        + "is_active, updated_by, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, TRUE, ?, CURRENT_TIMESTAMP)",
                feeRuleId, billerId, command.feeType(), command.fixedAmount(), command.percentage(),
                command.minFee(), command.threshold(), command.feeBelow(),
                command.feeAbove(), actorId);
        audit.record(actorId, "FEE_RULE_UPDATED", "FEE_RULE", feeRuleId, command.reason());
        return feeRuleId;
    }

    @Transactional
    public UUID createPromotion(String billerCode, LocalDateTime startDate,
            LocalDateTime endDate, String reason, UUID actorId) {
        requireAdmin(actorId);
        if (startDate == null || endDate == null || startDate.isAfter(endDate)
                || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Promotion dates and reason are invalid");
        }
        UUID billerId = jdbc.query("SELECT id FROM billers WHERE code = ?",
                (rs, row) -> rs.getObject(1, UUID.class), billerCode)
                .stream().findFirst().orElseThrow(() ->
                        new IllegalArgumentException("Unknown biller: " + billerCode));
        UUID promotionId = UUID.randomUUID();
        jdbc.update("INSERT INTO promotions (id, biller_id, start_date, end_date, fee_override) "
                        + "VALUES (?, ?, ?, ?, 0.00)", promotionId, billerId, startDate, endDate);
        audit.record(actorId, "PROMOTION_CREATED", "PROMOTION", promotionId, reason);
        return promotionId;
    }

    @Transactional
    public void updateFraudLimits(java.util.Map<String, BigDecimal> values, UUID actorId) {
        requireAdmin(actorId);
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("At least one fraud limit is required");
        }
        for (var entry : values.entrySet()) {
            String name = entry.getKey();
            BigDecimal value = entry.getValue();
            if (value == null || value.signum() <= 0) {
                throw new IllegalArgumentException("Fraud limit values must be positive");
            }
            if (name.equals("SINGLE_PAYMENT_MIN") || name.equals("SINGLE_PAYMENT_MAX")) {
                updateSinglePaymentLimit(name, value, actorId);
            } else if (List.of("DAILY_BASIC", "DAILY_VERIFIED", "VELOCITY_COUNT",
                    "VELOCITY_WINDOW_SECONDS", "VELOCITY_BLOCK_MINUTES").contains(name)) {
                if (name.startsWith("VELOCITY_") && value.stripTrailingZeros().scale() > 0) {
                    throw new IllegalArgumentException(name + " must be a whole number");
                }
                updateLimitRule(name, value, actorId);
            } else {
                throw new IllegalArgumentException("Unsupported fraud limit: " + name);
            }
        }
        BigDecimal minimum = fraudValue("SINGLE_PAYMENT_MIN", new BigDecimal("5.00"));
        BigDecimal maximum = fraudValue("SINGLE_PAYMENT_MAX", new BigDecimal("10000.00"));
        if (minimum.compareTo(maximum) >= 0) {
            throw new IllegalArgumentException(
                    "Minimum payment must be lower than maximum payment");
        }
    }

    private void updateSinglePaymentLimit(String key, BigDecimal value, UUID actorId) {
        List<UUID> existing = jdbc.query("SELECT id FROM fraud_configuration WHERE config_key = ?",
                (rs, row) -> rs.getObject(1, UUID.class), key);
        UUID id = existing.isEmpty() ? UUID.randomUUID() : existing.get(0);
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO fraud_configuration "
                    + "(id, config_key, value, updated_by, updated_at) "
                    + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)", id, key, value, actorId);
        } else {
            jdbc.update("UPDATE fraud_configuration SET value = ?, updated_by = ?, "
                    + "updated_at = CURRENT_TIMESTAMP WHERE id = ?", value, actorId, id);
        }
        audit.record(actorId, "FRAUD_LIMIT_UPDATED", "FRAUD_CONFIGURATION", id,
                key + " updated to " + value.toPlainString());
    }

    private void updateLimitRule(String key, BigDecimal value, UUID actorId) {
        List<UUID> existing = jdbc.query("SELECT id FROM limit_rules WHERE rule_name = ?",
                (rs, row) -> rs.getObject(1, UUID.class), key);
        UUID id = existing.isEmpty() ? UUID.randomUUID() : existing.get(0);
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO limit_rules (id, rule_name, value, updated_by, updated_at) "
                    + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)", id, key, value, actorId);
        } else {
            jdbc.update("UPDATE limit_rules SET value = ?, updated_by = ?, "
                    + "updated_at = CURRENT_TIMESTAMP WHERE id = ?", value, actorId, id);
        }
        audit.record(actorId, "FRAUD_LIMIT_UPDATED", "LIMIT_RULE", id,
                key + " updated to " + value.toPlainString());
    }

    private BigDecimal fraudValue(String key, BigDecimal fallback) {
        List<BigDecimal> values = jdbc.query(
                "SELECT value FROM fraud_configuration WHERE config_key = ?",
                (rs, row) -> rs.getBigDecimal(1), key);
        return values.isEmpty() ? fallback : values.get(0);
    }

    private void validateFeeRule(FeeRuleCommand command) {
        if (command == null || command.reason() == null || command.reason().isBlank()) {
            throw new IllegalArgumentException("Fee rule and reason are required");
        }
        if (command.feeType() == null) {
            throw new IllegalArgumentException("Fee type is required");
        }
        switch (command.feeType()) {
            case "FIXED" -> requireNonNegative(command.fixedAmount(), "fixedAmount");
            case "PERCENTAGE" -> {
                requireNonNegative(command.percentage(), "percentage");
                requireNonNegative(command.minFee(), "minFee");
            }
            case "TIERED" -> {
                requireNonNegative(command.threshold(), "threshold");
                requireNonNegative(command.feeBelow(), "feeBelow");
                requireNonNegative(command.feeAbove(), "feeAbove");
            }
            default -> throw new IllegalArgumentException(
                    "Fee type must be FIXED, PERCENTAGE or TIERED");
        }
    }

    private static void requireNonNegative(BigDecimal value, String name) {
        if (value == null || value.signum() < 0 || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(name + " must be a non-negative EGP amount");
        }
    }

    private void requireAdmin(UUID actorId) {
        Account actor = accounts.findById(actorId)
                .orElseThrow(() -> new AccountNotFoundException("Administrator account not found"));
        if (actor.getRole() != Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Only an administrator can configure fees and limits");
        }
    }
}
