package com.paylink.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.shared.SettlementFileReceived;
import com.paylink.shared.SettlementFileReceived.SettlementLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ReconciliationServiceTest {

    private final SettlementFileRepository files = mock(SettlementFileRepository.class);
    private final SettlementRecordRepository records = mock(SettlementRecordRepository.class);
    private final ReconciliationReportRepository reports = mock(ReconciliationReportRepository.class);
    private final ReconciliationDifferenceRepository differences =
            mock(ReconciliationDifferenceRepository.class);
    private final PaymentsPort payments = mock(PaymentsPort.class);

    private ReconciliationService service;

    @BeforeEach
    void setUp() {
        service = new ReconciliationService(files, records, reports, differences, payments);
        when(files.findByBillerIdAndFileDateAndBillerFileRef(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(files.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(records.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(reports.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(payments.unknownPayments(any())).thenReturn(List.of());
    }

    private SettlementFileReceived fileWith(String reference, String amount) {
        return fileWith(reference, amount, "SETTLED");
    }

    private SettlementFileReceived fileWith(String reference, String amount, String billerStatus) {
        return new SettlementFileReceived(UUID.randomUUID(), Instant.parse("2026-12-11T00:00:00Z"),
                "FILE-1",
                List.of(new SettlementLine(reference, new BigDecimal(amount), billerStatus)));
    }

    @SuppressWarnings("unchecked")
    private List<ReconciliationDifference> savedDifferences() {
        ArgumentCaptor<List<ReconciliationDifference>> captor = ArgumentCaptor.forClass(List.class);
        verify(differences).saveAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void aFailedPaymentListedInTheFileIsFlaggedForReview() {
        UUID paymentId = UUID.randomUUID();
        when(payments.findByReference("REF-1"))
                .thenReturn(Optional.of(new PaymentView(paymentId, "FAILED", new BigDecimal("250.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-1", "250.00"));

        assertThat(report.mismatchCount()).isEqualTo(1);
        assertThat(report.matchedCount()).isZero();
        assertThat(savedDifferences()).hasSize(1);
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.SETTLED_BUT_FAILED);
        assertThat(savedDifferences().get(0).paymentId()).isEqualTo(paymentId);
    }

    @Test
    void anUnknownPaymentListedInTheFileIsResolvedAsCompleted() {
        UUID paymentId = UUID.randomUUID();
        when(payments.findByReference("REF-2"))
                .thenReturn(Optional.of(new PaymentView(paymentId, "UNKNOWN", new BigDecimal("100.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-2", "100.00"));

        assertThat(report.matchedCount()).isEqualTo(1);
        assertThat(report.mismatchCount()).isZero();
        verify(payments).resolveUnknown(paymentId, true);
    }

    @Test
    void anUnknownPaymentMissingFromTheFileIsFlaggedAndResolvedAsFailed() {
        UUID paymentId = UUID.randomUUID();
        when(payments.unknownPayments(any()))
                .thenReturn(List.of(new PaymentView(paymentId, "UNKNOWN", new BigDecimal("70.00"))));
        when(payments.findByReference("REF-3"))
                .thenReturn(Optional.of(new PaymentView(UUID.randomUUID(), "COMPLETED",
                        new BigDecimal("70.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-3", "70.00"));

        assertThat(report.mismatchCount()).isEqualTo(1);
        assertThat(savedDifferences()).hasSize(1);
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.UNKNOWN_NOT_IN_FILE);
        verify(payments).resolveUnknown(paymentId, false);
    }

    @Test
    void anAmountMismatchIsFlagged() {
        when(payments.findByReference("REF-4"))
                .thenReturn(Optional.of(new PaymentView(UUID.randomUUID(), "COMPLETED",
                        new BigDecimal("250.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-4", "200.00"));

        assertThat(report.mismatchCount()).isEqualTo(1);
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.AMOUNT_MISMATCH);
    }

    @Test
    void aLineWhoseReferenceWeDoNotKnowIsFlaggedAsUnknownReference() {
        when(payments.findByReference("REF-6")).thenReturn(Optional.empty());

        ReconciliationReport report = service.reconcile(fileWith("REF-6", "300.00"));

        assertThat(report.matchedCount()).isZero();
        assertThat(report.mismatchCount()).isEqualTo(1);
        assertThat(savedDifferences()).hasSize(1);
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.UNKNOWN_REFERENCE);
        assertThat(savedDifferences().get(0).paymentId()).isNull();
        assertThat(savedDifferences().get(0).settlementRecordId()).isNotNull();
        verify(payments, never()).resolveUnknown(any(), anyBoolean());
    }

    @Test
    void aFileThatWasAlreadyReconciledIsNotProcessedTwice() {
        SettlementFile existingFile = new SettlementFile(UUID.randomUUID(), Instant.now(), "FILE-1");
        ReconciliationReport existingReport = new ReconciliationReport(existingFile.id());
        when(files.findByBillerIdAndFileDateAndBillerFileRef(any(), any(), any()))
                .thenReturn(Optional.of(existingFile));
        when(reports.findBySettlementFileId(existingFile.id())).thenReturn(Optional.of(existingReport));

        ReconciliationReport report = service.reconcile(fileWith("REF-5", "50.00"));

        assertThat(report).isSameAs(existingReport);
        verify(files, never()).save(any());
        verify(payments, never()).findByReference(any());
    }

    @Test
    void aSecondFileForTheSameBillerAndDayIsProcessed() {
        when(payments.findByReference("REF-7"))
                .thenReturn(Optional.of(new PaymentView(UUID.randomUUID(), "COMPLETED",
                        new BigDecimal("40.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-7", "40.00"));

        assertThat(report.matchedCount()).isEqualTo(1);
        verify(files).save(any());
    }

    @Test
    void anUnknownPaymentIsNotConfirmedWhenTheLineSaysFailed() {
        UUID paymentId = UUID.randomUUID();
        when(payments.findByReference("REF-5"))
                .thenReturn(Optional.of(new PaymentView(paymentId, "UNKNOWN", new BigDecimal("100.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-5", "100.00", "FAILED"));

        assertThat(report.matchedCount()).isZero();
        assertThat(report.mismatchCount()).isEqualTo(1);
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.LINE_NOT_SETTLED);
        verify(payments, never()).resolveUnknown(any(), anyBoolean());
    }

    @Test
    void anUnknownPaymentIsNotConfirmedWhenTheLineAmountDiffers() {
        UUID paymentId = UUID.randomUUID();
        when(payments.findByReference("REF-6"))
                .thenReturn(Optional.of(new PaymentView(paymentId, "UNKNOWN", new BigDecimal("100.00"))));

        ReconciliationReport report = service.reconcile(fileWith("REF-6", "90.00"));

        assertThat(report.matchedCount()).isZero();
        assertThat(savedDifferences().get(0).differenceType())
                .isEqualTo(DifferenceKind.AMOUNT_MISMATCH);
        verify(payments, never()).resolveUnknown(any(), anyBoolean());
    }

    @Test
    void theUnknownSweepIsScopedToTheBillerOfTheFile() {
        UUID billerId = UUID.randomUUID();
        SettlementFileReceived file = new SettlementFileReceived(billerId,
                Instant.parse("2026-12-11T00:00:00Z"), "FILE-1",
                List.of(new SettlementLine("REF-7", new BigDecimal("50.00"), "SETTLED")));
        when(payments.findByReference("REF-7")).thenReturn(Optional.empty());

        service.reconcile(file);

        verify(payments).unknownPayments(billerId);
    }
}
