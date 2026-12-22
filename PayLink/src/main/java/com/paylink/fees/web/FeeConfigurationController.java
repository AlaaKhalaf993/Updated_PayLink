package com.paylink.fees.web;

import com.paylink.fees.FeeConfigurationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin API for editable fee, promotion and fraud settings (FR-24). */
@RestController
@RequestMapping("/api/v1/admin")
public class FeeConfigurationController {
    private final FeeConfigurationService service;

    public FeeConfigurationController(FeeConfigurationService service) {
        this.service = service;
    }

    public record FeeRuleRequest(@NotBlank String feeType, BigDecimal fixedAmount,
            BigDecimal percentage, BigDecimal minFee, BigDecimal threshold,
            BigDecimal feeBelow, BigDecimal feeAbove, @NotBlank String reason) { }
    public record PromotionRequest(LocalDateTime startDate, LocalDateTime endDate,
            @NotBlank String reason) { }
    public record PromotionResponse(UUID id, String status) { }

    @PutMapping("/fees/{billerCode}")
    @ResponseStatus(HttpStatus.OK)
    public UUID updateFee(@PathVariable String billerCode,
            @Valid @RequestBody FeeRuleRequest request,
            @RequestHeader("X-Actor") UUID actorId) {
        return service.updateFeeRule(billerCode, new FeeConfigurationService.FeeRuleCommand(
                request.feeType(), request.fixedAmount(), request.percentage(), request.minFee(),
                request.threshold(), request.feeBelow(), request.feeAbove(),
                request.reason()), actorId);
    }

    @PostMapping("/promotions/{billerCode}")
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse createPromotion(@PathVariable String billerCode,
            @Valid @RequestBody PromotionRequest request,
            @RequestHeader("X-Actor") UUID actorId) {
        UUID id = service.createPromotion(billerCode, request.startDate(), request.endDate(),
                request.reason(), actorId);
        return new PromotionResponse(id, "CREATED");
    }

    @PutMapping("/fraud/limits")
    public Map<String, String> updateFraudLimits(@RequestBody Map<String, BigDecimal> values,
            @RequestHeader("X-Actor") UUID actorId) {
        service.updateFraudLimits(values, actorId);
        return Map.of("status", "UPDATED");
    }
}
