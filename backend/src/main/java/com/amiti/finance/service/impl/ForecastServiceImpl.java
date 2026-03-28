package com.amiti.finance.service.impl;

import com.amiti.finance.controller.ForecastController.DailyForecastPoint;
import com.amiti.finance.controller.ForecastController.ForecastMonthResponse;
import com.amiti.finance.controller.ForecastController.UpcomingExpense;
import com.amiti.finance.dao.AccountRepository;
import com.amiti.finance.dao.RecurringRepository;
import com.amiti.finance.dao.TransactionRepository;
import com.amiti.finance.entity.FinanceTransaction;
import com.amiti.finance.entity.RecurringTransaction;
import com.amiti.finance.entity.enums.RecurringFrequency;
import com.amiti.finance.entity.enums.RecurringStatus;
import com.amiti.finance.entity.enums.TransactionType;
import com.amiti.finance.security.CurrentUserService;
import com.amiti.finance.service.AccountService;
import com.amiti.finance.service.ForecastService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ForecastServiceImpl implements ForecastService {
    private final CurrentUserService currentUserService;
    private final AccountService accountService;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final RecurringRepository recurringRepository;

    public ForecastServiceImpl(
            CurrentUserService currentUserService,
            AccountService accountService,
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            RecurringRepository recurringRepository
    ) {
        this.currentUserService = currentUserService;
        this.accountService = accountService;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.recurringRepository = recurringRepository;
    }

    public ForecastMonthResponse monthForecast() {
        Projection projection = projection();
        BigDecimal endBalance = projection.points().isEmpty()
                ? projection.currentBalance()
                : projection.points().get(projection.points().size() - 1).projectedBalance();

        BigDecimal safeToSpend = endBalance.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        List<String> warnings = new ArrayList<>();
        if (projection.points().stream().anyMatch(point -> point.projectedBalance().compareTo(BigDecimal.ZERO) < 0)) {
            warnings.add("Negative balance likely before month end.");
        }
        if (projection.historicalSampleSize() < 10) {
            warnings.add("Sparse historical data detected; forecast uses simple averages.");
        }

        return new ForecastMonthResponse(
                projection.currentBalance().setScale(2, RoundingMode.HALF_UP),
                endBalance.setScale(2, RoundingMode.HALF_UP),
                safeToSpend,
                warnings,
                projection.upcomingExpenses()
        );
    }

    public List<DailyForecastPoint> dailyForecast() {
        return projection().points();
    }

    private Projection projection() {
        UUID userId = currentUserService.requireUserId();
        Set<UUID> accountIds = accountService.accessibleAccountIds(userId);
        if (accountIds.isEmpty()) {
            return new Projection(BigDecimal.ZERO, List.of(), List.of(), 0);
        }

        LocalDate today = LocalDate.now();
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        BigDecimal currentBalance = accountRepository.findAllByIdInOrderByName(accountIds)
                .stream()
                .map(account -> account.getCurrentBalance() == null ? BigDecimal.ZERO : account.getCurrentBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDate historyStart = today.minusMonths(3).withDayOfMonth(1);
        LocalDate historyEnd = today.minusDays(1);
        List<FinanceTransaction> history = historyEnd.isBefore(historyStart)
                ? List.of()
                : transactionRepository.findAllByAccountIdInAndTransactionDateBetween(accountIds, historyStart, historyEnd);
        long days = Math.max(1, ChronoUnit.DAYS.between(historyStart, today));
        BigDecimal avgDailyNet = history.stream()
                .map(this::netChange)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);

        List<RecurringTransaction> activeRecurring = recurringRepository
                .findAllByAccountIdInAndStatusAndNextRunDateBetween(accountIds, RecurringStatus.ACTIVE, today, monthEnd);
        Map<LocalDate, BigDecimal> recurringDailyNet = new HashMap<>();
        List<UpcomingExpense> upcomingExpenses = new ArrayList<>();
        for (RecurringTransaction recurring : activeRecurring) {
            for (LocalDate runDate : occurrenceDates(recurring, today, monthEnd)) {
                recurringDailyNet.merge(runDate, recurringDelta(recurring), BigDecimal::add);
                if (recurring.getType() == TransactionType.EXPENSE) {
                    upcomingExpenses.add(new UpcomingExpense(
                            recurring.getId(),
                            recurring.getTitle(),
                            runDate,
                            recurring.getAmount().setScale(2, RoundingMode.HALF_UP)
                    ));
                }
            }
        }
        upcomingExpenses.sort(Comparator.comparing(UpcomingExpense::dueDate));
        if (upcomingExpenses.size() > 12) {
            upcomingExpenses = new ArrayList<>(upcomingExpenses.subList(0, 12));
        }

        List<DailyForecastPoint> points = new ArrayList<>();
        BigDecimal running = currentBalance;
        for (LocalDate date = today; !date.isAfter(monthEnd); date = date.plusDays(1)) {
            running = running.add(avgDailyNet).add(recurringDailyNet.getOrDefault(date, BigDecimal.ZERO));
            points.add(new DailyForecastPoint(date, running.setScale(2, RoundingMode.HALF_UP)));
        }

        return new Projection(currentBalance, points, upcomingExpenses, history.size());
    }

    private List<LocalDate> occurrenceDates(RecurringTransaction recurring, LocalDate from, LocalDate to) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate cursor = recurring.getNextRunDate();
        if (cursor == null) {
            return dates;
        }
        while (cursor.isBefore(from)) {
            cursor = nextByFrequency(cursor, recurring.getFrequency());
            if (cursor == null) {
                return dates;
            }
        }

        int guard = 0;
        while (!cursor.isAfter(to) && guard++ < 200) {
            if (recurring.getEndDate() != null && cursor.isAfter(recurring.getEndDate())) {
                break;
            }
            dates.add(cursor);
            cursor = nextByFrequency(cursor, recurring.getFrequency());
            if (cursor == null) {
                break;
            }
        }
        return dates;
    }

    private LocalDate nextByFrequency(LocalDate date, RecurringFrequency frequency) {
        return switch (frequency) {
            case DAILY -> date.plusDays(1);
            case WEEKLY -> date.plusWeeks(1);
            case MONTHLY -> date.plusMonths(1);
            case YEARLY -> date.plusYears(1);
        };
    }

    private BigDecimal recurringDelta(RecurringTransaction recurring) {
        return switch (recurring.getType()) {
            case INCOME -> recurring.getAmount();
            case EXPENSE -> recurring.getAmount().negate();
            case TRANSFER -> BigDecimal.ZERO;
        };
    }

    private BigDecimal netChange(FinanceTransaction transaction) {
        return switch (transaction.getType()) {
            case INCOME -> transaction.getAmount();
            case EXPENSE, TRANSFER -> transaction.getAmount().negate();
        };
    }

    private record Projection(
            BigDecimal currentBalance,
            List<DailyForecastPoint> points,
            List<UpcomingExpense> upcomingExpenses,
            int historicalSampleSize
    ) {
    }
}
