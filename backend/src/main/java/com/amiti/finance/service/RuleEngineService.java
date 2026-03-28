package com.amiti.finance.service;

import com.amiti.finance.controller.TransactionController.TransactionRequest;

import java.util.List;
import java.util.UUID;

public interface RuleEngineService {
    record RuleEvaluationResult(TransactionRequest request, List<String> alerts) {
    }

    RuleEvaluationResult applyOnTransactionCreate(UUID userId, TransactionRequest request);
}
