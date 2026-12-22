package com.paylink.accounts.adapter.in.web;

import com.paylink.accounts.application.AccountApplicationService;
import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Account registration, verification and administrative account management (FR-1, FR-2, FR-21). */
@RestController
@RequestMapping("/api/v1/accounts")
public class AccountsController {
    private static final String ACTOR_HEADER = "X-Actor";
    private final AccountApplicationService service;

    public AccountsController(AccountApplicationService service) {
        this.service = service;
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 255) String fullName,
            @NotBlank @Size(max = 30) String mobileNumber,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotNull Role role) { }

    public record VerificationRequest(@NotNull VerificationLevel level) { }
    public record BlockRequest(@NotBlank @Size(max = 255) String reason, Instant until) { }
    public record AccountResponse(UUID id, String fullName, String mobileNumber, String email,
            Role role, VerificationLevel verificationLevel, boolean blocked,
            Instant blockedUntil, String blockReason, Instant createdAt) {
        static AccountResponse from(Account account) {
            return new AccountResponse(account.getId(), account.getFullName(),
                    account.getMobileNumber(), account.getEmail(), account.getRole(),
                    account.getVerificationLevel(), account.isBlocked(), account.getBlockedUntil(),
                    account.getBlockReason(), account.getCreatedAt());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse register(@Valid @RequestBody RegisterRequest request,
            @RequestHeader(name = ACTOR_HEADER, required = false) UUID actorId) {
        return AccountResponse.from(service.register(request.fullName(), request.mobileNumber(),
                request.email(), request.password().toCharArray(), request.role(), actorId));
    }

    @GetMapping("/{accountId}")
    public AccountResponse get(@PathVariable UUID accountId) {
        return AccountResponse.from(service.get(accountId));
    }

    @PatchMapping("/{accountId}/verification")
    public AccountResponse verification(@PathVariable UUID accountId,
            @Valid @RequestBody VerificationRequest request,
            @RequestHeader(ACTOR_HEADER) UUID actorId) {
        return AccountResponse.from(
                service.upgradeVerification(accountId, request.level(), actorId));
    }

    @PatchMapping("/{accountId}/block")
    public AccountResponse block(@PathVariable UUID accountId,
            @Valid @RequestBody BlockRequest request,
            @RequestHeader(ACTOR_HEADER) UUID actorId) {
        return AccountResponse.from(
                service.block(accountId, request.reason(), request.until(), actorId));
    }

    @PatchMapping("/{accountId}/unblock")
    public AccountResponse unblock(@PathVariable UUID accountId,
            @RequestHeader(ACTOR_HEADER) UUID actorId) {
        return AccountResponse.from(service.unblock(accountId, actorId));
    }
}
