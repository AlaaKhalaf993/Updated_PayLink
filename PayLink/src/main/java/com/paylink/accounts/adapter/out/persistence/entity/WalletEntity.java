package com.paylink.accounts.adapter.out.persistence.entity;

import com.paylink.accounts.domain.enums.WalletType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "wallets")
public class WalletEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "account_id", unique = true)
    private UUID accountId;
    @Enumerated(EnumType.STRING)
    @Column(name = "wallet_type", nullable = false, length = 20)
    private WalletType walletType;
    @Column(nullable = false, length = 3, updatable = false)
    private String currency = "EGP";
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected WalletEntity() { }

    public WalletEntity(UUID accountId, WalletType walletType, String currency) {
        this.accountId = accountId;
        this.walletType = walletType;
        this.currency = currency;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        currency = "EGP";
    }

    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public WalletType getWalletType() { return walletType; }
    public String getCurrency() { return currency; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
