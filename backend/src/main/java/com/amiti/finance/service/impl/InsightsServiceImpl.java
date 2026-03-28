package com.amiti.finance.service.impl;

import com.amiti.finance.controller.InsightsController.FactorScore;
import com.amiti.finance.controller.InsightsController.HealthScoreResponse;
import com.amiti.finance.controller.InsightsController.InsightItem;
import com.amiti.finance.controller.InsightsController.InsightsResponse;
import com.amiti.finance.dao.AccountRepository;
import com.amiti.finance.dao.TransactionRepository;
import com.amiti.finance.entity.FinanceTransaction;
import com.amiti.finance.entity.enums.TransactionType;
import com.amiti.finance.security.CurrentUserService;
import com.amiti.finance.service.AccountService;
import com.amiti.finance.service.BudgetService;
import com.amiti.finance.service.InsightsService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InsightsServiceImpl implements InsightsService {
    private final CurrentUserService currentUserService;
    private final AccountService accountService;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final BudgetService budgetService;

    public InsightsServiceImpl(
            CurrentUserService currentUserService,
            AccountService accountService,
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            BudgetService budgetService
    ) {
        this.currentUserService = currentUserService;
        this.accountService = accountService;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.budgetService = budgetService;
    }

    public HealthScoreResponse healthScore() {
        Metrics metrics = metrics();
        return metrics.healthScore();
    }

    public InsightsResponse insights() {
        Metrics metrics = metrics();
        List<InsightItem> highlights = new ArrayList<>();

        BigDecimal expenseChangePercent = percentChange(metrics.currentExpense(), metrics.previousExpense());
        String expenseTone = expenseChangePercent.compareTo(BigDecimal.ZERO) <= 0 ? "positive" : "warning";
        highlights.add(new InsightItem(
                "Expense trend",
                expenseChangePercent.compareTo(BigDecimal.ZERO) <= 0
                        ? "Your spending is down compared to last month."
                        : "Your spending increased compared to last month.",
                expenseTone,
                expenseChangePercent
        ));

        BigDecimal savingsChange = metrics.currentSavings().subtract(metrics.previousSavings());
        highlights.add(new InsightItem(
                "Savings momentum",
                savingsChange.compareTo(BigDecimal.ZERO) >= 0
                        ? "You saved more than last month."
                        : "Savings are below last month.",
                savingsChange.compareTo(BigDecimal.ZERO) >= 0 ? "positive" : "warning",
                savingsChange
        ));

        BigDecimal bufferMonths = metrics.currentExpense().compareTo(BigDecimal.ZERO) <= 0
                ? BigDecimal.ZERO
                : metrics.currentBalance().divide(metrics.currentExpense(), 2, RoundingMode.HALF_UP);
        highlights.add(new InsightItem(
                "Cash buffer",
                "Current balance can cover approximately " + bufferMonths + " month(s) of current spending.",
                bufferMonths.compareTo(BigDecimal.valueOf(2)) >= 0 ? "info" : "warning",
                bufferMonths
        ));

        return new InsightsResponse(metrics.healthScore(), highlights);
    }

    private Metrics metrics() {
        UUID userId = currentUserService.requireUserId();
        Set<UUID> accountIds = accountService.accessibleAccountIds(userId);
        if (accountIds.isEmpty()) {
            HealthScoreResponse emptyScore = new HealthScoreResponse(0, List.of(), List.of("Create an account and add transactions to generate insights."));
            return new Metrics(emptyScore, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        LocalDate today = LocalDate.now();
        LocalDate currentStart = today.withDayOfMonth(1);
        LocalDate previousStart = currentStart.minusMonths(1);
        LocalDate previousEnd = currentStart.minusDays(1);
        LocalDate sixMonthsBack = currentStart.minusMonths(5);

        List<FinanceTransaction> currentTx = transactionRepository.findAllByAccountIdInAndTransactionDateBetween(accountIds, currentStart, today);
        List<FinanceTransaction> previousTx = transactionRepository.findAllByAccountIdInAndTransactionDateBetween(accountIds, previousStart, previousEnd);
        List<FinanceTransaction> sixMonthTx = transactionRepository.findAllByAccountIdInAndTransactionDateBetween(accountIds, sixMonthsBack, today);

        BigDecimal currentIncome = sumByType(currentTx, TransactionType.INCOME);
        BigDecimal currentExpense = sumByType(currentTx, TransactionType.EXPENSE);
        BigDecimal previousIncome = sumByType(previousTx, TransactionType.INCOME);
        BigDecimal previousExpense = sumByType(previousTx, TransactionType.EXPENSE);
        BigDecimal currentSavings = currentIncome.subtract(currentExpense);
        BigDecimal previousSavings = previousIncome.subtract(previousExpense);
        BigDecimal currentBalance = accountRepository.findAllByIdInOrderByName(accountIds)
                .stream()
                .map(account -> account.getCurrentBalance() == null ? BigDecimal.ZERO : account.getCurrentBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int savingsScore = scoreSavingsRate(currentIncome, currentExpense);
        int stabilityScore = scoreExpenseStability(sixMonthTx);
        int budgetScore = scoreBudgetAdherence();
        int cashBufferScore = scoreCashBuffer(currentBalance, currentExpense);

        int totalScore = weightedScore(savingsScore, stabilityScore, budgetScore, cashBufferScore);
        List<FactorScore> factors = List.of(
                new FactorScore("savings_rate", savingsScore, "How much of current income remains after expenses."),
                new FactorScore("expense_stability", stabilityScore, "How consistent your monthly expense pattern is."),
                new FactorScore("budget_adherence", budgetScore, "How closely spending follows budget limits."),
                new FactorScore("cash_buffer", cashBufferScore, "How many months your current balance can support.")
        );
        List<String> suggestions = suggestions(savingsScore, stabilityScore, budgetScore, cashBufferScore);

        return new Metrics(
                new HealthScoreResponse(totalScore, factors, suggestions),
                currentExpense,
                previousExpense,
                currentSavings,
                previousSavings,
                currentBalance,
                currentIncome
        );
    }

    private int scoreSavingsRate(BigDecimal income, BigDecimal expense) {
        if (income.compareTo(BigDecimal.ZERO) <= 0) {
            return 40;
        }
        BigDecimal ratio = income.subtract(expense)
                .divide(income, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
        return clamp(ratio.intValue());
    }

    private int scoreExpenseStability(List<FinanceTransaction> transactions) {
        Map<YearMonth, BigDecimal> expenseByMonth = transactions.stream()
                .filter(tx -> tx.getType() == TransactionType.EXPENSE)
                .collect(Collectors.groupingBy(
                        tx -> YearMonth.from(tx.getTransactionDate()),
                        Collectors.mapping(FinanceTransaction::getAmount, Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))
                ));
        if (expenseByMonth.size() < 2) {
            return 65;
        }
        List<BigDecimal> values = expenseByMonth.values().stream()
                .sorted(Comparator.naturalOrder())
                .toList();
        double avg = values.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
        if (avg <= 0) {
            return 70;
        }
        double variance = values.stream()
                .mapToDouble(value -> Math.pow(value.doubleValue() - avg, 2))
                .average()
                .orElse(0);
        double stdDev = Math.sqrt(variance);
        double cv = stdDev / avg;
        return clamp((int) Math.round(100 - (cv * 120)));
    }

    private int scoreBudgetAdherence() {
        LocalDate now = LocalDate.now();
        var budgets = budgetService.list(now.getMonthValue(), now.getYear());
        if (budgets.isEmpty()) {
            return 70;
        }
        double avgOverflow = budgets.stream()
                .mapToDouble(budget -> Math.max(0, budget.percentageUsed() - 100))
                .average()
                .orElse(0);
        return clamp((int) Math.round(100 - (avgOverflow * 1.5)));
    }

    private int scoreCashBuffer(BigDecimal currentBalance, BigDecimal monthlyExpense) {
        if (monthlyExpense.compareTo(BigDecimal.ZERO) <= 0) {
            return 80;
        }
        BigDecimal monthsCovered = currentBalance.divide(monthlyExpense, 4, RoundingMode.HALF_UP);
        return clamp(monthsCovered.multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(6), 0, RoundingMode.HALF_UP)
                .intValue());
    }

    private int weightedScore(int savingsScore, int stabilityScore, int budgetScore, int cashBufferScore) {
        double value = (savingsScore * 0.35)
                + (stabilityScore * 0.20)
                + (budgetScore * 0.25)
                + (cashBufferScore * 0.20);
        return clamp((int) Math.round(value));
    }

    private List<String> suggestions(int savingsScore, int stabilityScore, int budgetScore, int cashBufferScore) {
        List<String> suggestions = new ArrayList<>();
        if (savingsScore < 60) {
            suggestions.add("Increase savings rate by reducing discretionary expenses.");
        }
        if (stabilityScore < 60) {
            suggestions.add("Your expenses are volatile. Consider stricter monthly spending caps.");
        }
        if (budgetScore < 60) {
            suggestions.add("Budgets are frequently exceeded. Revisit category limits and alerts.");
        }
        if (cashBufferScore < 60) {
            suggestions.add("Build a larger cash buffer to cover at least 2-3 months of expenses.");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("Great progress. Keep tracking and optimize long-term goals.");
        }
        return suggestions;
    }

    private BigDecimal sumByType(List<FinanceTransaction> transactions, TransactionType type) {
        return transactions.stream()
                .filter(tx -> tx.getType() == type)
                .map(FinanceTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal percentChange(BigDecimal current, BigDecimal previous) {
        if (previous.compareTo(BigDecimal.ZERO) == 0) {
            return current.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(100);
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 2, RoundingMode.HALF_UP);
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private record Metrics(
            HealthScoreResponse healthScore,
            BigDecimal currentExpense,
            BigDecimal previousExpense,
            BigDecimal currentSavings,
            BigDecimal previousSavings,
            BigDecimal currentBalance,
            BigDecimal currentIncome
    ) {
    }
}
