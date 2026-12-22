package com.paylink.reconciliation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Request and response bodies of the reconciliation endpoints. */
public final class ReconciliationDtos {

    private ReconciliationDtos() {
    }

    /** One settlement file as a biller hands it over. */
    public record SettlementFileRequest(
            @NotNull UUID billerId,
            @NotNull LocalDate fileDate,
            @NotBlank String fileRef,
            @NotEmpty List<@Valid LineRequest> lines) {
    }

    /** One line of the file. */
    public record LineRequest(
            @NotBlank String billerReference,
            @NotNull @PositiveOrZero BigDecimal amount,
            @NotBlank String billerStatus) {
    }

    /** A reconciliation report with the differences it found. */
    public record ReportResponse(
            UUID id,
            UUID settlementFileId,
            Instant reportDate,
            int matchedCount,
            int mismatchCount,
            List<DifferenceResponse> differences) {
    }

    /** One difference in a report. */
    public record DifferenceResponse(
            UUID id,
            UUID settlementRecordId,
            UUID paymentId,
            String type,
            boolean flaggedForReview) {
    }
}
