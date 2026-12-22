package com.paylink.payments;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DailyTotalsService {

  private static final String ADMIN = "ADMIN";

  private final DailyTotalsRepository repository;

  public DailyTotalsService(DailyTotalsRepository repository) {
    this.repository = repository;
  }

  DailyTotals totals(LocalDate day, UUID actor) {
    if (!ADMIN.equals(repository.roleOf(actor))) {
      throw new NotAnAdminException(actor);
    }
    DailyTotalsRepository.PaymentTotals payments = repository.paymentTotals(day);
    return new DailyTotals(day, payments.count(), payments.amount(), payments.feesEarned(),
        repository.commissionsPaid(day), repository.failuresPerBiller(day));
  }

  record DailyTotals(LocalDate date, int paymentCount, BigDecimal paymentAmount,
      BigDecimal feesEarned, BigDecimal commissionsPaid, Map<String, Integer> failuresPerBiller) {
  }
}
