package com.paylink.accounts.port.out;

import com.paylink.accounts.domain.Hold;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.HoldStatus;
import com.paylink.shared.Balances;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Outbound persistence contract for wallet metadata and append-only accounting records. */
public interface WalletLedgerPersistencePort {
    Wallet createWallet(UUID accountId, com.paylink.accounts.domain.enums.WalletType type);
    Optional<Wallet> findWalletByAccountId(UUID accountId);
    Optional<Wallet> findSystemWallet();
    Optional<Wallet> lockWalletByAccountId(UUID accountId);
    Balances balances(UUID walletId);
    LedgerEntry appendLedgerEntry(LedgerEntry entry);
    List<LedgerEntry> ledgerHistory(UUID walletId);
    Hold createHold(Hold hold);
    Optional<Hold> lockActiveHold(UUID paymentId);
    Optional<Hold> findHoldByPaymentId(UUID paymentId);
    Hold updateHold(Hold hold, HoldStatus status);
    TopUp createTopUp(TopUp topUp);
    TopUp completeTopUp(TopUp topUp, UUID ledgerEntryId);
    List<TopUp> topUps(UUID walletId);
}
