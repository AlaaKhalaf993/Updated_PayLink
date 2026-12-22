package com.paylink.accounts.adapter.in.web;

import com.paylink.accounts.application.RefundApplicationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Refund request and support decision endpoints. */
@RestController
@RequestMapping("/api/v1")
public class RefundController {
    private final RefundApplicationService service;

    public RefundController(RefundApplicationService service) {
        this.service = service;
    }

    public record RefundRequest(@NotBlank @Size(max = 1000) String reason) {
    }

    public record RefundDecision(@NotNull Boolean approved,
            @NotBlank @Size(max = 1000) String reason) {
    }

    @PostMapping("/payments/{paymentId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundApplicationService.RefundView request(@PathVariable UUID paymentId,
            @Valid @RequestBody RefundRequest request,
            @RequestHeader("X-Actor") UUID actorId) {
        return service.request(paymentId, actorId, request.reason());
    }

    @PatchMapping("/admin/refunds/{refundRequestId}")
    public RefundApplicationService.RefundView decide(@PathVariable UUID refundRequestId,
            @Valid @RequestBody RefundDecision decision,
            @RequestHeader("X-Actor") UUID actorId) {
        if (decision.approved()) {
            return service.approve(refundRequestId, actorId, decision.reason());
        }
        return service.reject(refundRequestId, actorId, decision.reason());
    }
}
