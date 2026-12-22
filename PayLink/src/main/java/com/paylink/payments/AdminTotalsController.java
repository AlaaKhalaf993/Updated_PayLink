package com.paylink.payments;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports")
@Tag(name = "Admin Reports", description = "Daily business totals")
public class AdminTotalsController {

  private static final String ACTOR = "X-Actor";

  private final DailyTotalsService totals;

  public AdminTotalsController(DailyTotalsService totals) {
    this.totals = totals;
  }

  @Operation(summary = "Daily totals for a selected date")
  @GetMapping("/daily-totals")
  public DailyTotalsView dailyTotals(
      @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestHeader(ACTOR) UUID actor) {
    return DailyTotalsView.of(totals.totals(date, actor));
  }

  public record DailyTotalsView(String date, int paymentCount, BigDecimal paymentAmount,
      BigDecimal feesEarned, BigDecimal commissionsPaid, Map<String, Integer> failuresPerBiller) {

    static DailyTotalsView of(DailyTotalsService.DailyTotals totals) {
      return new DailyTotalsView(totals.date().toString(), totals.paymentCount(),
          totals.paymentAmount(), totals.feesEarned(), totals.commissionsPaid(),
          totals.failuresPerBiller());
    }
  }

  @ExceptionHandler(NotAnAdminException.class)
  public ResponseEntity<String> notAnAdmin(NotAnAdminException e) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
  }
}
