package com.paylink.accounts.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.domain.enums.WalletType;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** FR-1, FR-2, FR-21 and the audit side of FR-25 for accounts. */
class AccountApplicationServiceTest {

        private final AccountRepositoryPort accounts = mock(AccountRepositoryPort.class);
        private final WalletLedgerPersistencePort ledger = mock(WalletLedgerPersistencePort.class);
        private final AuditLogService audit = mock(AuditLogService.class);
        private AccountApplicationService service;

        @BeforeEach
        void setUp() {
                service = new AccountApplicationService(accounts, ledger, audit);
                when(accounts.save(any(Account.class))).thenAnswer(invocation -> {
                        Account a = invocation.getArgument(0);
                        return Account.reconstitute(a.getId() == null ? UUID.randomUUID() : a.getId(),
                                        a.getFullName(), a.getMobileNumber(), a.getEmail(), a.getPasswordHash(),
                                        a.getRole(), a.getVerificationLevel(), a.isBlocked(), a.getBlockedUntil(),
                                        a.getBlockReason(), Instant.now());
                });
        }

        private Account stored(Role role) {
                UUID id = UUID.randomUUID();
                Account account = Account.reconstitute(id, "Name " + role, "+20100" + id.hashCode(),
                                role + "@paylink.test", "hash", role, VerificationLevel.BASIC, false, null, null,
                                Instant.now());
                when(accounts.findById(id)).thenReturn(Optional.of(account));
                return account;
        }

        @Test
        void customerRegistersWithBasicLevelAHashedPasswordAndACustomerWallet() {
                Account saved = service.register("Sara Ali", "+201001112233", "sara@paylink.test",
                                "password123".toCharArray(), Role.CUSTOMER, null);

                assertThat(saved.getVerificationLevel()).isEqualTo(VerificationLevel.BASIC);
                ArgumentCaptor<Account> persisted = ArgumentCaptor.forClass(Account.class);
                verify(accounts).save(persisted.capture());
                assertThat(persisted.getValue().getPasswordHash())
                                .startsWith("pbkdf2-sha256$")
                                .doesNotContain("password123");
                verify(ledger).createWallet(saved.getId(), WalletType.CUSTOMER);
                verify(audit).record(eq(saved.getId()), eq("ACCOUNT_REGISTERED"), eq("ACCOUNT"),
                                eq(saved.getId()), anyString());
        }

        @Test
        void duplicateMobileNumberOrEmailIsRejectedWithoutSaving() {
                when(accounts.existsByMobileNumber("+201001112233")).thenReturn(true);
                assertThatThrownBy(() -> service.register("Sara", "+201001112233", "a@paylink.test",
                                "password123".toCharArray(), Role.CUSTOMER, null))
                                .isInstanceOf(IllegalArgumentException.class);

                when(accounts.existsByEmail("dup@paylink.test")).thenReturn(true);
                assertThatThrownBy(() -> service.register("Sara", "+201009998877", "dup@paylink.test",
                                "password123".toCharArray(), Role.CUSTOMER, null))
                                .isInstanceOf(IllegalArgumentException.class);

                verify(accounts, never()).save(any(Account.class));
        }

        @Test
        void shortPasswordAndStaffRolesCannotBeRegistered() {
                assertThatThrownBy(() -> service.register("Sara", "+201001112233", "s@paylink.test",
                                "short".toCharArray(), Role.CUSTOMER, null))
                                .isInstanceOf(IllegalArgumentException.class);
                assertThatThrownBy(() -> service.register("Eve", "+201001112244", "e@paylink.test",
                                "password123".toCharArray(), Role.ADMIN, null))
                                .isInstanceOf(IllegalArgumentException.class);
                verify(accounts, never()).save(any(Account.class));
        }

        @Test
        void onlyAnAdministratorCanRegisterAnAgentAndTheAgentGetsAnAgentWallet() {
                Account customer = stored(Role.CUSTOMER);
                assertThatThrownBy(() -> service.register("Shop", "+201005550000", "shop@paylink.test",
                                "password123".toCharArray(), Role.AGENT, customer.getId()))
                                .isInstanceOf(IllegalArgumentException.class);

                Account admin = stored(Role.ADMIN);
                Account agent = service.register("Shop", "+201005550000", "shop@paylink.test",
                                "password123".toCharArray(), Role.AGENT, admin.getId());

                verify(ledger).createWallet(agent.getId(), WalletType.AGENT);
                verify(audit).record(eq(admin.getId()), eq("ACCOUNT_REGISTERED"), eq("ACCOUNT"),
                                eq(agent.getId()), anyString());
        }

        @Test
        void administratorUpgradesACustomerToVerifiedAndItIsAudited() {
                Account admin = stored(Role.ADMIN);
                Account customer = stored(Role.CUSTOMER);

                Account upgraded = service.upgradeVerification(customer.getId(),
                                VerificationLevel.VERIFIED, admin.getId());

                assertThat(upgraded.getVerificationLevel()).isEqualTo(VerificationLevel.VERIFIED);
                verify(audit).record(eq(admin.getId()), eq("ACCOUNT_VERIFICATION_CHANGED"),
                                eq("ACCOUNT"), eq(customer.getId()), anyString());
        }

        @Test
        void aCustomerCannotUpgradeVerification() {
                Account customer = stored(Role.CUSTOMER);
                Account other = stored(Role.CUSTOMER);

                assertThatThrownBy(() -> service.upgradeVerification(other.getId(),
                                VerificationLevel.VERIFIED, customer.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                verify(accounts, never()).save(any(Account.class));
        }

        @Test
        void supportBlocksAnAccountWithAReasonAndUnblocksItLater() {
                Account support = stored(Role.SUPPORT);
                Account customer = stored(Role.CUSTOMER);
                Instant until = Instant.now().plusSeconds(600);

                Account blocked = service.block(customer.getId(), "Suspicious activity", until,
                                support.getId());

                assertThat(blocked.isBlocked()).isTrue();
                assertThat(blocked.getBlockedUntil()).isEqualTo(until);
                assertThat(blocked.getBlockReason()).isEqualTo("Suspicious activity");
                verify(audit).record(eq(support.getId()), eq("ACCOUNT_BLOCKED"), eq("ACCOUNT"),
                                eq(customer.getId()), eq("Suspicious activity"));

                Account unblocked = service.unblock(customer.getId(), support.getId());

                assertThat(unblocked.isBlocked()).isFalse();
                assertThat(unblocked.getBlockedUntil()).isNull();
                assertThat(unblocked.getBlockReason()).isNull();
                verify(audit).record(eq(support.getId()), eq("ACCOUNT_UNBLOCKED"), eq("ACCOUNT"),
                                eq(customer.getId()), anyString());
        }

        @Test
        void blockingNeedsSupportOrAdminAndAReason() {
                Account customer = stored(Role.CUSTOMER);
                Account support = stored(Role.SUPPORT);
                Account target = stored(Role.CUSTOMER);

                assertThatThrownBy(() -> service.block(target.getId(), "reason", null, customer.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                assertThatThrownBy(() -> service.block(target.getId(), " ", null, support.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                assertThatThrownBy(() -> service.unblock(target.getId(), customer.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                verify(accounts, never()).save(any(Account.class));
        }
}
