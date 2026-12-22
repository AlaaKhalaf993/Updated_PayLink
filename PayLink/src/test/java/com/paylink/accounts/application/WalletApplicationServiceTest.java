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
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.TopUp;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.FundingSource;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.domain.enums.TopUpStatus;
import com.paylink.accounts.domain.enums.VerificationLevel;
import com.paylink.accounts.domain.enums.WalletType;
import com.paylink.accounts.exception.WalletNotFoundException;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import com.paylink.shared.Balances;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * FR-3, FR-4, FR-5: balances come from the ledger, top-up books a ledger entry.
 */
class WalletApplicationServiceTest {

        private final AccountRepositoryPort accounts = mock(AccountRepositoryPort.class);
        private final WalletLedgerPersistencePort ledger = mock(WalletLedgerPersistencePort.class);
        private final AuditLogService audit = mock(AuditLogService.class);
        private WalletApplicationService service;
        private final UUID walletId = UUID.randomUUID();

        @BeforeEach
        void setUp() {
                service = new WalletApplicationService(accounts, ledger, audit);
                when(ledger.createTopUp(any(TopUp.class))).thenAnswer(inv -> {
                        TopUp t = inv.getArgument(0);
                        return new TopUp(UUID.randomUUID(), t.walletId(), t.fundingSource(), t.amount(),
                                        t.status(), null, null);
                });
                when(ledger.appendLedgerEntry(any(LedgerEntry.class))).thenAnswer(inv -> {
                        LedgerEntry e = inv.getArgument(0);
                        return new LedgerEntry(UUID.randomUUID(), e.walletId(), e.paymentId(),
                                        e.refundRequestId(), e.entryType(), e.availableDelta(), e.heldDelta(),
                                        e.reversesEntryId(), null);
                });
                when(ledger.completeTopUp(any(TopUp.class), any(UUID.class)))
                                .thenAnswer(inv -> ((TopUp) inv.getArgument(0)).completed(inv.getArgument(1)));
        }

        private Account account(Role role) {
                UUID id = UUID.randomUUID();
                Account account = Account.reconstitute(id, "N", "+2010" + id.hashCode(),
                                id + "@paylink.test", "hash", role, VerificationLevel.BASIC, false, null, null,
                                Instant.now());
                when(accounts.findById(id)).thenReturn(Optional.of(account));
                return account;
        }

        private void walletOf(Account owner) {
                Wallet wallet = new Wallet(walletId, owner.getId(), WalletType.CUSTOMER, "EGP", null);
                when(ledger.findWalletByAccountId(owner.getId())).thenReturn(Optional.of(wallet));
                when(ledger.lockWalletByAccountId(owner.getId())).thenReturn(Optional.of(wallet));
                when(ledger.balances(walletId))
                                .thenReturn(new Balances(Money.of("0.00"), Money.of("0.00")));
        }

        @Test
        void balancesAreReadFromTheLedgerNotFromTheWallet() {
                Account owner = account(Role.CUSTOMER);
                walletOf(owner);
                when(ledger.balances(walletId))
                                .thenReturn(new Balances(Money.of("20.00"), Money.of("80.00")));

                Balances balances = service.balances(owner.getId());

                assertThat(balances.available().amount()).isEqualByComparingTo("20.00");
                assertThat(balances.held().amount()).isEqualByComparingTo("80.00");
        }

        @Test
        void balancesAndHistoryOfAnAccountWithoutAWalletFail() {
                UUID unknown = UUID.randomUUID();
                when(ledger.findWalletByAccountId(unknown)).thenReturn(Optional.empty());

                assertThatThrownBy(() -> service.balances(unknown))
                                .isInstanceOf(WalletNotFoundException.class);
                assertThatThrownBy(() -> service.history(unknown))
                                .isInstanceOf(WalletNotFoundException.class);
        }

        @Test
        void historyReturnsTheLedgerEntriesOfTheWallet() {
                Account owner = account(Role.CUSTOMER);
                walletOf(owner);
                LedgerEntry entry = new LedgerEntry(walletId, null, null, LedgerEntryType.TOPUP,
                                new BigDecimal("50.00"), BigDecimal.ZERO, null);
                when(ledger.ledgerHistory(walletId)).thenReturn(List.of(entry));

                assertThat(service.history(owner.getId())).containsExactly(entry);
        }

        @Test
        void ownerTopUpByCardAppendsATopUpLedgerEntryAndAnAuditRecord() {
                Account owner = account(Role.CUSTOMER);
                walletOf(owner);

                TopUp topUp = service.topUp(owner.getId(), FundingSource.SIMULATED_CARD,
                                new BigDecimal("100.00"), owner.getId());

                assertThat(topUp.status()).isEqualTo(TopUpStatus.SUCCESS);
                assertThat(topUp.ledgerEntryId()).isNotNull();
                ArgumentCaptor<LedgerEntry> entry = ArgumentCaptor.forClass(LedgerEntry.class);
                verify(ledger).appendLedgerEntry(entry.capture());
                assertThat(entry.getValue().entryType()).isEqualTo(LedgerEntryType.TOPUP);
                assertThat(entry.getValue().availableDelta()).isEqualByComparingTo("100.00");
                assertThat(entry.getValue().heldDelta()).isEqualByComparingTo("0.00");
                verify(audit).recordLedgerEntry(eq(owner.getId()), eq("WALLET_TOPUP"),
                                eq(topUp.ledgerEntryId()), anyString());
        }

        @Test
        void anAgentCanFundACustomerWalletWithCash() {
                Account customer = account(Role.CUSTOMER);
                Account agent = account(Role.AGENT);
                walletOf(customer);

                TopUp topUp = service.topUp(customer.getId(), FundingSource.AGENT_CASH,
                                new BigDecimal("40.00"), agent.getId());

                assertThat(topUp.fundingSource()).isEqualTo(FundingSource.AGENT_CASH);
                verify(audit).recordLedgerEntry(eq(agent.getId()), eq("WALLET_TOPUP"),
                                any(UUID.class), anyString());
        }

        @Test
        void aCustomerCannotFundSomeoneElsesWalletOrUseAgentCash() {
                Account owner = account(Role.CUSTOMER);
                Account stranger = account(Role.CUSTOMER);
                walletOf(owner);

                assertThatThrownBy(() -> service.topUp(owner.getId(), FundingSource.SIMULATED_CARD,
                                new BigDecimal("10.00"), stranger.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                assertThatThrownBy(() -> service.topUp(owner.getId(), FundingSource.AGENT_CASH,
                                new BigDecimal("10.00"), owner.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                verify(ledger, never()).appendLedgerEntry(any(LedgerEntry.class));
        }

        @Test
        void invalidTopUpAmountsAreRejectedBeforeAnythingIsBooked() {
                Account owner = account(Role.CUSTOMER);
                walletOf(owner);

                for (String amount : List.of("0.00", "-5.00", "10.001")) {
                        assertThatThrownBy(() -> service.topUp(owner.getId(),
                                        FundingSource.SIMULATED_CARD, new BigDecimal(amount), owner.getId()))
                                        .isInstanceOf(IllegalArgumentException.class);
                }
                assertThatThrownBy(() -> service.topUp(owner.getId(),
                                FundingSource.SIMULATED_CARD, null, owner.getId()))
                                .isInstanceOf(IllegalArgumentException.class);
                verify(ledger, never()).appendLedgerEntry(any(LedgerEntry.class));
                verify(audit, never()).recordLedgerEntry(any(), anyString(), any(), anyString());
        }

        @Test
        void topUpOfAnAccountWithoutAWalletFails() {
                Account owner = account(Role.CUSTOMER);
                when(ledger.lockWalletByAccountId(owner.getId())).thenReturn(Optional.empty());

                assertThatThrownBy(() -> service.topUp(owner.getId(), FundingSource.SIMULATED_CARD,
                                new BigDecimal("10.00"), owner.getId()))
                                .isInstanceOf(WalletNotFoundException.class);
        }
}
