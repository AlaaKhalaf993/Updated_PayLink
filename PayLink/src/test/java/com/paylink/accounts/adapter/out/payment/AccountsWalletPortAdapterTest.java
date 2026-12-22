package com.paylink.accounts.adapter.out.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.domain.Hold;
import com.paylink.accounts.domain.LedgerEntry;
import com.paylink.accounts.domain.Wallet;
import com.paylink.accounts.domain.enums.HoldStatus;
import com.paylink.accounts.domain.enums.LedgerEntryType;
import com.paylink.accounts.domain.enums.WalletType;
import com.paylink.accounts.port.out.WalletLedgerPersistencePort;
import com.paylink.shared.AuditLogService;
import com.paylink.shared.Balances;
import com.paylink.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * FR-12 and FR-25: hold, release and capture book ledger entries and audit
 * records.
 */
class AccountsWalletPortAdapterTest {

    private final WalletLedgerPersistencePort ledger = mock(WalletLedgerPersistencePort.class);
    private final AuditLogService audit = mock(AuditLogService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final UUID accountId = UUID.randomUUID();
    private final UUID paymentId = UUID.randomUUID();
    private final UUID walletId = UUID.randomUUID();
    private AccountsWalletPortAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new AccountsWalletPortAdapter(ledger, audit, jdbc);
        when(ledger.appendLedgerEntry(any(LedgerEntry.class))).thenAnswer(inv -> {
            LedgerEntry e = inv.getArgument(0);
            return new LedgerEntry(UUID.randomUUID(), e.walletId(), e.paymentId(),
                    e.refundRequestId(), e.entryType(), e.availableDelta(), e.heldDelta(),
                    e.reversesEntryId(), null);
        });
        when(ledger.createHold(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void customerWalletWithAvailable(String available) {
        Wallet wallet = new Wallet(walletId, accountId, WalletType.CUSTOMER, "EGP", null);
        when(ledger.lockWalletByAccountId(accountId)).thenReturn(Optional.of(wallet));
        when(ledger.findHoldByPaymentId(paymentId)).thenReturn(Optional.empty());
        when(ledger.balances(walletId))
                .thenReturn(new Balances(Money.of(available), Money.of("0.00")));
    }

    private Hold activeHold(String amount) {
        return new Hold(UUID.randomUUID(), walletId, paymentId, new BigDecimal(amount),
                HoldStatus.ACTIVE, null, null);
    }

    @Test
    void holdIsRefusedWhenTheAvailableBalanceIsTooLow() {
        customerWalletWithAvailable("50.00");

        assertThat(adapter.placeHold(accountId, paymentId, Money.of("80.00"))).isFalse();

        verify(ledger, never()).createHold(any(Hold.class));
        verify(ledger, never()).appendLedgerEntry(any(LedgerEntry.class));
    }

    @Test
    void holdIsRefusedWhenTheAccountHasNoWallet() {
        when(ledger.lockWalletByAccountId(accountId)).thenReturn(Optional.empty());

        assertThat(adapter.placeHold(accountId, paymentId, Money.of("10.00"))).isFalse();
        verify(ledger, never()).createHold(any(Hold.class));
    }

    @Test
    void holdMovesMoneyFromAvailableToHeldAndIsAudited() {
        customerWalletWithAvailable("100.00");

        assertThat(adapter.placeHold(accountId, paymentId, Money.of("80.00"))).isTrue();

        ArgumentCaptor<LedgerEntry> entry = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledger).appendLedgerEntry(entry.capture());
        assertThat(entry.getValue().entryType()).isEqualTo(LedgerEntryType.HOLD);
        assertThat(entry.getValue().availableDelta()).isEqualByComparingTo("-80.00");
        assertThat(entry.getValue().heldDelta()).isEqualByComparingTo("80.00");
        verify(audit).recordLedgerEntry(eq(accountId), eq("WALLET_HOLD_PLACED"),
                any(UUID.class), anyString());
    }

    @Test
    void placingTheSameHoldTwiceDoesNotReserveMoneyTwice() {
        customerWalletWithAvailable("100.00");
        when(ledger.findHoldByPaymentId(paymentId)).thenReturn(Optional.of(activeHold("80.00")));

        assertThat(adapter.placeHold(accountId, paymentId, Money.of("80.00"))).isTrue();

        verify(ledger, never()).appendLedgerEntry(any(LedgerEntry.class));
        verify(ledger, never()).createHold(any(Hold.class));
    }

    @Test
    void holdAmountMustBePositive() {
        assertThatThrownBy(() -> adapter.placeHold(accountId, paymentId, Money.of("0.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void releasingAHoldReturnsTheMoneyToAvailableAndBooksNoFee() {
        Hold hold = activeHold("80.00");
        when(ledger.lockActiveHold(paymentId)).thenReturn(Optional.of(hold));
        when(jdbc.queryForObject(anyString(), eq(UUID.class), eq(paymentId)))
                .thenReturn(accountId);

        adapter.releaseHold(paymentId);

        verify(ledger).updateHold(hold, HoldStatus.RELEASED);
        ArgumentCaptor<LedgerEntry> entry = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledger).appendLedgerEntry(entry.capture());
        assertThat(entry.getValue().entryType()).isEqualTo(LedgerEntryType.HOLD_RELEASE);
        assertThat(entry.getValue().availableDelta()).isEqualByComparingTo("80.00");
        assertThat(entry.getValue().heldDelta()).isEqualByComparingTo("-80.00");
        verify(ledger, never()).findSystemWallet();
    }

    @Test
    void capturingAHoldDebitsTheHeldMoneyAndCreditsTheFeeToTheSystemWallet() {
        Hold hold = activeHold("80.00");
        UUID systemWalletId = UUID.randomUUID();
        when(ledger.lockActiveHold(paymentId)).thenReturn(Optional.of(hold));
        when(ledger.findSystemWallet()).thenReturn(Optional.of(
                new Wallet(systemWalletId, null, WalletType.SYSTEM, "EGP", null)));
        when(jdbc.queryForObject(anyString(), eq(UUID.class), eq(paymentId)))
                .thenReturn(accountId);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), eq(paymentId)))
                .thenReturn(new BigDecimal("2.50"));

        adapter.captureHold(paymentId);

        verify(ledger).updateHold(hold, HoldStatus.CAPTURED);
        ArgumentCaptor<LedgerEntry> entries = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledger, times(2)).appendLedgerEntry(entries.capture());
        List<LedgerEntry> booked = entries.getAllValues();
        assertThat(booked.get(0).entryType()).isEqualTo(LedgerEntryType.DEBIT);
        assertThat(booked.get(0).walletId()).isEqualTo(walletId);
        assertThat(booked.get(0).availableDelta()).isEqualByComparingTo("0.00");
        assertThat(booked.get(0).heldDelta()).isEqualByComparingTo("-80.00");
        assertThat(booked.get(1).entryType()).isEqualTo(LedgerEntryType.FEE_INCOME);
        assertThat(booked.get(1).walletId()).isEqualTo(systemWalletId);
        assertThat(booked.get(1).availableDelta()).isEqualByComparingTo("2.50");
        verify(audit, times(2)).recordLedgerEntry(eq(accountId), anyString(),
                any(UUID.class), anyString());
    }

    @Test
    void closingAHoldThatIsNotActiveDoesNothing() {
        when(ledger.lockActiveHold(paymentId)).thenReturn(Optional.empty());

        adapter.captureHold(paymentId);
        adapter.releaseHold(paymentId);

        verify(ledger, never()).appendLedgerEntry(any(LedgerEntry.class));
        verify(ledger, never()).updateHold(any(Hold.class), any(HoldStatus.class));
    }
}
