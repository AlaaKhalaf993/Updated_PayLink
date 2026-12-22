package com.paylink.accounts.adapter.in.web;

import com.paylink.accounts.application.WalletApplicationService;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.shared.Balances;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Wallet balance, ledger history and simulated top-up API (FR-3, FR-4, FR-5). */
@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {
    private final WalletApplicationService service;

    public WalletController(WalletApplicationService service) {
        this.service = service;
    }

    public record BalanceResponse(BigDecimal available, BigDecimal held, String currency) {
        static BalanceResponse from(Balances balances) {
            return new BalanceResponse(balances.available().amount(),
                    balances.held().amount(), "EGP");
        }
    }

    public record TopUpRequest(@NotNull FundingSource fundingSource,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) { }
    public record TopUpResponse(UUID id, UUID walletId, String fundingSource,
            BigDecimal amount, String status, UUID ledgerEntryId) {
        static TopUpResponse from(TopUp topUp) {
            return new TopUpResponse(topUp.id(), topUp.walletId(), topUp.fundingSource().name(),
                    topUp.amount(), topUp.status().name(), topUp.ledgerEntryId());
        }
    }

    @GetMapping("/{accountId}/balance")
    public BalanceResponse balance(@PathVariable UUID accountId) {
        return BalanceResponse.from(service.balances(accountId));
    }

    @GetMapping("/{accountId}/transactions")
    public List<LedgerEntry> history(@PathVariable UUID accountId) {
        return service.history(accountId);
    }

    @PostMapping("/{accountId}/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public TopUpResponse topUp(@PathVariable UUID accountId,
            @Valid @RequestBody TopUpRequest request,
            @RequestHeader("X-Actor") UUID actorId) {
        return TopUpResponse.from(service.topUp(accountId, request.fundingSource(),
                request.amount(), actorId));
    }
}
