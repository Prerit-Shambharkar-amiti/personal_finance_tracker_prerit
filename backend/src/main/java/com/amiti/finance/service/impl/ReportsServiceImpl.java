package com.amiti.finance.service.impl;
import com.amiti.finance.service.ReportsService;
import com.amiti.finance.service.AccountService;

import com.amiti.finance.common.exception.BadRequestException;
import com.amiti.finance.common.exception.NotFoundException;
import com.amiti.finance.controller.ReportsController.AccountBalancePoint;
import com.amiti.finance.controller.ReportsController.CategorySpendReport;
import com.amiti.finance.controller.ReportsController.IncomeExpensePoint;
import com.amiti.finance.controller.ReportsController.NetWorthPoint;
import com.amiti.finance.controller.ReportsController.SavingsTrendPoint;
import com.amiti.finance.dao.AccountRepository;
import com.amiti.finance.security.CurrentUserService;
import com.amiti.finance.dao.TransactionRepository;
import com.amiti.finance.entity.FinanceTransaction;
import com.amiti.finance.entity.enums.TransactionType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.PrintWriter;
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
public class ReportsServiceImpl implements ReportsService {
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final CurrentUserService currentUserService;

    public ReportsServiceImpl(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            AccountService accountService,
            CurrentUserService currentUserService
    ) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.currentUserService = currentUserService;
    }

    public List<CategorySpendReport> categorySpend(LocalDate dateFrom, LocalDate dateTo, UUID accountId) {
        return filteredTransactions(dateFrom, dateTo, accountId, null, TransactionType.EXPENSE)
                .stream()
                .filter(transaction -> transaction.getCategoryId() != null)
                .collect(Collectors.groupingBy(FinanceTransaction::getCategoryId,
                        Collectors.mapping(FinanceTransaction::getAmount,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))))
                .entrySet()
                .stream()
                .map(entry -> new CategorySpendReport(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(CategorySpendReport::amount).reversed())
                .toList();
    }

    public List<IncomeExpensePoint> incomeVsExpense(LocalDate dateFrom, LocalDate dateTo, UUID accountId) {
        Map<YearMonth, List<FinanceTransaction>> grouped = filteredTransactions(dateFrom, dateTo, accountId, null, null)
                .stream()
                .collect(Collectors.groupingBy(transaction -> YearMonth.from(transaction.getTransactionDate())));
        return grouped.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new IncomeExpensePoint(
                        entry.getKey().toString(),
                        sumByType(entry.getValue(), TransactionType.INCOME),
                        sumByType(entry.getValue(), TransactionType.EXPENSE)
                ))
                .toList();
    }

    public List<AccountBalancePoint> accountBalanceTrend(LocalDate dateFrom, LocalDate dateTo) {
        return filteredTransactions(dateFrom, dateTo, null, null, null)
                .stream()
                .collect(Collectors.groupingBy(
                        transaction -> Map.entry(YearMonth.from(transaction.getTransactionDate()).toString(), transaction.getAccountId()),
                        Collectors.mapping(this::netChange, Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))
                ))
                .entrySet()
                .stream()
                .map(entry -> new AccountBalancePoint(entry.getKey().getKey(), entry.getKey().getValue(), entry.getValue()))
                .sorted(Comparator.comparing(AccountBalancePoint::period))
                .toList();
    }

    public List<SavingsTrendPoint> trends(LocalDate dateFrom, LocalDate dateTo, UUID accountId) {
        Map<YearMonth, List<FinanceTransaction>> grouped = filteredTransactions(dateFrom, dateTo, accountId, null, null)
                .stream()
                .collect(Collectors.groupingBy(transaction -> YearMonth.from(transaction.getTransactionDate())));

        return grouped.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> {
                    BigDecimal income = sumByType(entry.getValue(), TransactionType.INCOME);
                    BigDecimal expense = sumByType(entry.getValue(), TransactionType.EXPENSE);
                    BigDecimal savingsRate = income.compareTo(BigDecimal.ZERO) <= 0
                            ? BigDecimal.ZERO
                            : income.subtract(expense)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(income, 2, RoundingMode.HALF_UP);
                    return new SavingsTrendPoint(entry.getKey().toString(), income, expense, savingsRate);
                })
                .toList();
    }

    public List<NetWorthPoint> netWorth(LocalDate dateFrom, LocalDate dateTo) {
        UUID userId = currentUserService.requireUserId();
        Set<UUID> accessibleAccountIds = accountService.accessibleAccountIds(userId);
        if (accessibleAccountIds.isEmpty()) {
            return List.of();
        }

        YearMonth from = dateFrom == null ? YearMonth.now().minusMonths(5) : YearMonth.from(dateFrom);
        YearMonth to = dateTo == null ? YearMonth.now() : YearMonth.from(dateTo);
        if (from.isAfter(to)) {
            return List.of();
        }

        List<FinanceTransaction> transactions = filteredTransactions(from.atDay(1), to.atEndOfMonth(), null, null, null);
        Map<YearMonth, BigDecimal> monthNet = transactions.stream()
                .collect(Collectors.groupingBy(
                        tx -> YearMonth.from(tx.getTransactionDate()),
                        Collectors.mapping(this::netChange, Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))
                ));

        BigDecimal currentWorth = accountRepository.findAllByIdInOrderByName(accessibleAccountIds)
                .stream()
                .map(account -> account.getCurrentBalance() == null ? BigDecimal.ZERO : account.getCurrentBalance())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<NetWorthPoint> reversed = new ArrayList<>();
        BigDecimal cursor = currentWorth;
        for (YearMonth ym = to; !ym.isBefore(from); ym = ym.minusMonths(1)) {
            reversed.add(new NetWorthPoint(ym.toString(), cursor.setScale(2, RoundingMode.HALF_UP)));
            cursor = cursor.subtract(monthNet.getOrDefault(ym, BigDecimal.ZERO));
        }

        List<NetWorthPoint> result = new ArrayList<>(reversed.size());
        for (int index = reversed.size() - 1; index >= 0; index--) {
            result.add(reversed.get(index));
        }
        return result;
    }

    public void exportTransactions(LocalDate dateFrom, LocalDate dateTo, UUID accountId, UUID categoryId,
                                   TransactionType type, String format, HttpServletResponse response) throws IOException {
        if (!"csv".equalsIgnoreCase(format)) {
            throw new BadRequestException("Only csv export is supported");
        }
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=transactions.csv");
        try (PrintWriter writer = response.getWriter()) {
            writer.println("id,date,type,accountId,categoryId,amount,merchant,note");
            for (FinanceTransaction transaction : filteredTransactions(dateFrom, dateTo, accountId, categoryId, type)) {
                writer.printf(
                        "%s,%s,%s,%s,%s,%s,%s,%s%n",
                        transaction.getId(),
                        transaction.getTransactionDate(),
                        transaction.getType(),
                        transaction.getAccountId(),
                        transaction.getCategoryId(),
                        transaction.getAmount(),
                        safe(transaction.getMerchant()),
                        safe(transaction.getNote())
                );
            }
        }
    }

    private List<FinanceTransaction> filteredTransactions(LocalDate dateFrom, LocalDate dateTo, UUID accountId,
                                                          UUID categoryId, TransactionType type) {
        UUID userId = currentUserService.requireUserId();
        Set<UUID> accessibleAccountIds = accountService.accessibleAccountIds(userId);
        if (accessibleAccountIds.isEmpty()) {
            return List.of();
        }
        if (accountId != null && !accessibleAccountIds.contains(accountId)) {
            throw new NotFoundException("Account not found");
        }

        Specification<FinanceTransaction> specification = Specification
                .where((root, query, builder) -> root.get("accountId").in(accessibleAccountIds));
        if (dateFrom != null) {
            specification = specification.and((root, query, builder) -> builder.greaterThanOrEqualTo(root.get("transactionDate"), dateFrom));
        }
        if (dateTo != null) {
            specification = specification.and((root, query, builder) -> builder.lessThanOrEqualTo(root.get("transactionDate"), dateTo));
        }
        if (accountId != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("accountId"), accountId));
        }
        if (categoryId != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("categoryId"), categoryId));
        }
        if (type != null) {
            specification = specification.and((root, query, builder) -> builder.equal(root.get("type"), type));
        }
        return transactionRepository.findAll(specification);
    }

    private BigDecimal sumByType(List<FinanceTransaction> transactions, TransactionType type) {
        return transactions.stream()
                .filter(transaction -> transaction.getType() == type)
                .map(FinanceTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal netChange(FinanceTransaction transaction) {
        return switch (transaction.getType()) {
            case INCOME -> transaction.getAmount();
            case EXPENSE, TRANSFER -> transaction.getAmount().negate();
        };
    }

    private String safe(String value) {
        return value == null ? "" : '"' + value.replace("\"", "'") + '"';
    }
}
