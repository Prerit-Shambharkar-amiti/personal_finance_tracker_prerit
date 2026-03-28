package com.amiti.finance.service;

import com.amiti.finance.controller.RulesController.RuleRequest;
import com.amiti.finance.controller.RulesController.RuleResponse;

import java.util.List;
import java.util.UUID;

public interface RuleService {
    List<RuleResponse> list();

    RuleResponse create(RuleRequest request);

    RuleResponse update(UUID id, RuleRequest request);

    void delete(UUID id);
}
