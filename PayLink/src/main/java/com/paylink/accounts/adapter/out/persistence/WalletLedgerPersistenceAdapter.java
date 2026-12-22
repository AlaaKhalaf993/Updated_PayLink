package com.paylink.accounts.adapter.out.persistence;

import com.paylink.accounts.adapter.out.persistence.entity.HoldEntity;
import com.paylink.accounts.adapter.out.persistence.entity.LedgerEntryEntity;
import com.paylink.accounts.adapter.out.persistence.entity.TopUpEntity;
import com.paylink.accounts.adapter.out.persistence.entity.WalletEntity;
import com.paylink.accounts.adapter.out.persistence.mapper.HoldMapper;
import com.paylink.accounts.adapter.out.persistence.mapper.LedgerEntryMapper;
import com.paylink.accounts.adapter.out.persistence.mapper.TopUpMapper;
import com.paylink.accounts.adapter.out.persistence.mapper.WalletMapper;
import com.paylink.accounts.adapter.out.persistence.repository.HoldJpaRepository;
import com.paylink.accounts.adapter.out.persistence.repository.LedgerEntryJpaRepository;
import com.paylink.accounts.adapter.out.persistence.repository.TopUpJpaRepository;
import com.paylink.accounts.adapter.out.persistence.repository.WalletJpaRepository;
import com.paylink.accounts.domain.Hold;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.HoldStatus;
import com.paylink.accounts.domain.enums.WalletType;
import com.paylink.accounts.exception.InvalidHoldStateException;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.Balances;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA adapter. Domain objects remain framework-independent. */
@Repository
public class WalletLedgerPersistenceAdapter implements WalletLedgerPersistencePort {
    private final WalletJpaRepository wallets;
    private final LedgerEntryJpaRepository ledger;
    private final HoldJpaRepository holds;
    private final TopUpJpaRepository topUps;
    private final EntityManager entityManager;

    public WalletLedgerPersistenceAdapter(WalletJpaRepository wallets,
            LedgerEntryJpaRepository ledger, HoldJpaRepository holds, TopUpJpaRepository topUps,
            EntityManager entityManager) {
        this.wallets = wallets;
        this.ledger = ledger;
        this.holds = holds;
        this.topUps = topUps;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public Wallet createWallet(UUID accountId, WalletType type) {
        WalletEntity saved = wallets.save(new WalletEntity(accountId, type, "EGP"));
        return WalletMapper.toDomain(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Wallet> findWalletByAccountId(UUID accountId) {
        return wallets.findByAccountId(accountId).map(WalletMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Wallet> findSystemWallet() {
        return wallets.findByWalletType(WalletType.SYSTEM).stream().findFirst()
                .map(WalletMapper::toDomain);
    }

    @Override
    public Optional<Wallet> lockWalletByAccountId(UUID accountId) {
        return wallets.findByAccountIdForUpdate(accountId).map(WalletMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Balances balances(UUID walletId) {
        BigDecimal available = zeroIfNull(ledger.sumAvailableDeltaByWalletId(walletId));
        BigDecimal held = zeroIfNull(ledger.sumHeldDeltaByWalletId(walletId));
        return new Balances(new Money(available.setScale(2)), new Money(held.setScale(2)));
    }

    @Override
    @Transactional
    public LedgerEntry appendLedgerEntry(LedgerEntry entry) {
        LedgerEntryEntity saved =
                ledger.save(LedgerEntryMapper.toEntity(entry));

        entityManager.flush();

        return LedgerEntryMapper.toDomain(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntry> ledgerHistory(UUID walletId) {
        return ledger.findByWalletIdOrderByCreatedAtDesc(walletId).stream()
                .map(LedgerEntryMapper::toDomain).toList();
    }

    @Override
    @Transactional
    public Hold createHold(Hold hold) {
        return HoldMapper.toDomain(holds.save(new HoldEntity(
                hold.walletId(), hold.paymentId(), hold.amount())));
    }

    @Override
    public Optional<Hold> lockActiveHold(UUID paymentId) {
        return holds.findByPaymentIdAndStatusForUpdate(paymentId, HoldStatus.ACTIVE)
                .map(HoldMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Hold> findHoldByPaymentId(UUID paymentId) {
        return holds.findByPaymentId(paymentId).stream().findFirst().map(HoldMapper::toDomain);
    }

    @Override
    @Transactional
    public Hold updateHold(Hold hold, HoldStatus status) {
        HoldEntity entity = holds.findById(hold.id())
                .orElseThrow(() -> new InvalidHoldStateException("Hold not found: " + hold.id()));
        if (entity.getStatus() != HoldStatus.ACTIVE) {
            throw new InvalidHoldStateException("Hold is already closed: " + hold.paymentId());
        }
        entity.setStatus(status);
        if (status == HoldStatus.RELEASED) {
            entity.setReleasedAt(LocalDateTime.now());
        }
        return HoldMapper.toDomain(holds.save(entity));
    }

    @Override
    @Transactional
    public TopUp createTopUp(TopUp topUp) {
        TopUpEntity saved = topUps.save(new TopUpEntity(
                topUp.walletId(), topUp.fundingSource(), topUp.amount()));
        return TopUpMapper.toDomain(saved);
    }

    @Override
    @Transactional
    public TopUp completeTopUp(TopUp topUp, UUID ledgerEntryId) {
        TopUpEntity entity = topUps.findById(topUp.id())
                .orElseThrow(() -> new IllegalArgumentException("Top-up not found: " + topUp.id()));
        if (entity.getStatus() != com.paylink.accounts.domain.enums.TopUpStatus.PENDING) {
            throw new IllegalStateException("Top-up is not pending");
        }
        entity.setLedgerEntryId(ledgerEntryId);
        entity.setStatus(com.paylink.accounts.domain.enums.TopUpStatus.SUCCESS);
        return TopUpMapper.toDomain(topUps.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopUp> topUps(UUID walletId) {
        return topUps.findByWalletIdOrderByCreatedAtDesc(walletId).stream()
                .map(TopUpMapper::toDomain).toList();
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
