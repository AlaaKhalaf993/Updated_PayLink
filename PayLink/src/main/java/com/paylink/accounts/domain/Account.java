package com.paylink.accounts.domain;

import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import java.time.Instant;
import java.util.UUID;

/**
 * A PayLink user account.
 * Customer and staff types are represented by Role.
 */
public class Account {

    private UUID id;
    private String fullName;
    private String mobileNumber;
    private String email;
    private String passwordHash;
    private Role role;
    private VerificationLevel verificationLevel;
    private boolean blocked;
    private Instant blockedUntil;
    private String blockReason;
    private Instant createdAt;

    /**
     * Creates a new account.
     * The persistence layer assigns its ID and creation timestamp.
     */
    public Account(
            String fullName,
            String mobileNumber,
            String email,
            String passwordHash,
            Role role) {

        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.verificationLevel = VerificationLevel.BASIC;
        this.blocked = false;
    }

    /**
     * Reconstructs an account from persisted data.
     */
    public static Account reconstitute(
            UUID id,
            String fullName,
            String mobileNumber,
            String email,
            String passwordHash,
            Role role,
            VerificationLevel verificationLevel,
            boolean blocked,
            Instant blockedUntil,
            String blockReason,
            Instant createdAt) {

        Account account = new Account(
                fullName,
                mobileNumber,
                email,
                passwordHash,
                role);

        account.id = id;
        account.verificationLevel = verificationLevel;
        account.blocked = blocked;
        account.blockedUntil = blockedUntil;
        account.blockReason = blockReason;
        account.createdAt = createdAt;

        return account;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public VerificationLevel getVerificationLevel() {
        return verificationLevel;
    }

    public void setVerificationLevel(VerificationLevel verificationLevel) {
        this.verificationLevel = verificationLevel;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public void setBlockedUntil(Instant blockedUntil) {
        this.blockedUntil = blockedUntil;
    }

    public String getBlockReason() {
        return blockReason;
    }

    public void setBlockReason(String blockReason) {
        this.blockReason = blockReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
