package com.paylink.accounts.adapter.out.persistence.entity;

import com.paylink.accounts.domain.enums.LedgerEntryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "ledger_entries")
public class LedgerEntryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "wallet_id", nullable = false, updatable = false)
    private UUID walletId;
    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;
    @Column(name = "refund_request_id", updatable = false)
    private UUID refundRequestId;
    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20, updatable = false)
    private LedgerEntryType entryType;
    @Column(name = "available_delta", nullable = false, precision = 19, scale = 2,
            updatable = false)
    private BigDecimal availableDelta;
    @Column(name = "held_delta", nullable = false, precision = 19, scale = 2,
            updatable = false)
    private BigDecimal heldDelta;
    @Column(name = "reverses_entry_id", updatable = false)
    private UUID reversesEntryId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected LedgerEntryEntity() { }

    public LedgerEntryEntity(UUID walletId, UUID paymentId, UUID refundRequestId,
            LedgerEntryType entryType, BigDecimal availableDelta, BigDecimal heldDelta,
            UUID reversesEntryId) {
        this.walletId = walletId;
        this.paymentId = paymentId;
        this.refundRequestId = refundRequestId;
        this.entryType = entryType;
        this.availableDelta = availableDelta;
        this.heldDelta = heldDelta;
        this.reversesEntryId = reversesEntryId;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void preventUpdate() {
        throw new UnsupportedOperationException("Ledger entries are append-only.");
    }

    @PreRemove
    protected void preventDelete() {
        throw new UnsupportedOperationException("Ledger entries are append-only.");
    }

    public UUID getId() { return id; }
    public UUID getWalletId() { return walletId; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getRefundRequestId() { return refundRequestId; }
    public LedgerEntryType getEntryType() { return entryType; }
    public BigDecimal getAvailableDelta() { return availableDelta; }
    public BigDecimal getHeldDelta() { return heldDelta; }
    public UUID getReversesEntryId() { return reversesEntryId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
