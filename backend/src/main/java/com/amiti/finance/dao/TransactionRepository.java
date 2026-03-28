package com.amiti.finance.dao;

import com.amiti.finance.entity.FinanceTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<FinanceTransaction, UUID>, JpaSpecificationExecutor<FinanceTransaction> {
    List<FinanceTransaction> findAllByAccountIdIn(Set<UUID> accountIds);

    List<FinanceTransaction> findAllByAccountIdInAndTransactionDateBetween(Set<UUID> accountIds, LocalDate dateFrom, LocalDate dateTo);
}
