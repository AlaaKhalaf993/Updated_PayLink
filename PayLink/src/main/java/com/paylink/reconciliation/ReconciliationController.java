package com.paylink.reconciliation;

import com.paylink.reconciliation.ReconciliationDtos.DifferenceResponse;
import com.paylink.reconciliation.ReconciliationDtos.ReportResponse;
import com.paylink.reconciliation.ReconciliationDtos.SettlementFileRequest;
import com.paylink.shared.SettlementFileReceived;
import com.paylink.shared.SettlementFileReceived.SettlementLine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Settlement file intake and the reports it produces (FR-26).
 *
 * <p>The intake endpoint publishes the same SettlementFileReceived the biller adapters will
 * publish once settlement ingestion lands, so the demo runs the documented path: publish, the
 * listener reconciles, the report is read back.
 */
@RestController
@RequestMapping("/api/v1/reconciliation")
@Tag(name = "Reconciliation", description = "Settlement files and the differences found")
public class ReconciliationController {

    private final ApplicationEventPublisher events;
    private final SettlementFileRepository files;
    private final ReconciliationReportRepository reports;
    private final ReconciliationDifferenceRepository differences;

    public ReconciliationController(ApplicationEventPublisher events,
                                    SettlementFileRepository files,
                                    ReconciliationReportRepository reports,
                                    ReconciliationDifferenceRepository differences) {
        this.events = events;
        this.files = files;
        this.reports = reports;
        this.differences = differences;
    }

    /** Takes one settlement file and reconciles it, then returns the report. */
    @Operation(summary = "Submit a settlement file and reconcile it")
    @PostMapping("/settlement-files")
    public ReportResponse submit(@Valid @RequestBody SettlementFileRequest request) {
        SettlementFileReceived event = toEvent(request);
        events.publishEvent(event);
        return files.findByBillerIdAndFileDateAndBillerFileRef(
                        event.billerId(), event.fileDate(), event.fileRef())
                .flatMap(file -> reports.findBySettlementFileId(file.id()))
                .map(this::toResponse)
                .orElseThrow(() -> new IllegalStateException(
                        "Reconciliation did not produce a report for this file"));
    }

    /** One report with its differences. */
    @Operation(summary = "Get one report with its differences")
    @GetMapping("/reports/{reportId}")
    public ReportResponse report(@PathVariable UUID reportId) {
        return reports.findById(reportId)
                .map(this::toResponse)
                .orElseThrow(() -> new ReconciliationNotFoundException(reportId));
    }

    /** The most recent reports, newest first. */
    @Operation(summary = "List the most recent reports")
    @GetMapping("/reports")
    public List<ReportResponse> recent() {
        return reports.findTop50ByOrderByReportDateDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    private SettlementFileReceived toEvent(SettlementFileRequest request) {
        List<SettlementLine> lines = request.lines().stream()
                .map(line -> new SettlementLine(line.billerReference(), line.amount(),
                        line.billerStatus()))
                .toList();
        return new SettlementFileReceived(request.billerId(),
                request.fileDate().atStartOfDay().toInstant(ZoneOffset.UTC),
                request.fileRef(), lines);
    }

    private ReportResponse toResponse(ReconciliationReport report) {
        List<DifferenceResponse> found = differences
                .findByReconciliationReportId(report.id()).stream()
                .map(difference -> new DifferenceResponse(difference.id(),
                        difference.settlementRecordId(), difference.paymentId(),
                        difference.differenceType().name(), difference.flaggedForReview()))
                .toList();
        return new ReportResponse(report.id(), report.settlementFileId(), report.reportDate(),
                report.matchedCount(), report.mismatchCount(), found);
    }
}
