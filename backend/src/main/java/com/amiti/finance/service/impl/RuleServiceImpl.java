package com.amiti.finance.service.impl;

import com.amiti.finance.common.exception.BadRequestException;
import com.amiti.finance.common.exception.NotFoundException;
import com.amiti.finance.controller.RulesController.RuleAction;
import com.amiti.finance.controller.RulesController.RuleCondition;
import com.amiti.finance.controller.RulesController.RuleRequest;
import com.amiti.finance.controller.RulesController.RuleResponse;
import com.amiti.finance.dao.RuleRepository;
import com.amiti.finance.entity.Rule;
import com.amiti.finance.security.CurrentUserService;
import com.amiti.finance.service.RuleService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RuleServiceImpl implements RuleService {
    private final RuleRepository ruleRepository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    public RuleServiceImpl(RuleRepository ruleRepository, CurrentUserService currentUserService, ObjectMapper objectMapper) {
        this.ruleRepository = ruleRepository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    public List<RuleResponse> list() {
        UUID userId = currentUserService.requireUserId();
        return ruleRepository.findAllByUserIdOrderByPriorityAscCreatedAtAsc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public RuleResponse create(RuleRequest request) {
        Rule rule = new Rule();
        rule.setUserId(currentUserService.requireUserId());
        applyRequest(rule, request);
        ruleRepository.save(rule);
        return toResponse(rule);
    }

    public RuleResponse update(UUID id, RuleRequest request) {
        Rule rule = ownedRule(id);
        applyRequest(rule, request);
        return toResponse(rule);
    }

    public void delete(UUID id) {
        ruleRepository.delete(ownedRule(id));
    }

    private Rule ownedRule(UUID id) {
        return ruleRepository.findByIdAndUserId(id, currentUserService.requireUserId())
                .orElseThrow(() -> new NotFoundException("Rule not found"));
    }

    private void applyRequest(Rule rule, RuleRequest request) {
        rule.setConditionJson(toJson(request.condition()));
        rule.setActionJson(toJson(request.action()));
        rule.setActive(request.active() == null || request.active());
        rule.setPriority(request.priority() == null ? 100 : request.priority());
    }

    private RuleResponse toResponse(Rule rule) {
        return new RuleResponse(
                rule.getId(),
                fromJson(rule.getConditionJson(), RuleCondition.class),
                fromJson(rule.getActionJson(), RuleAction.class),
                rule.isActive(),
                rule.getPriority()
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("Invalid rule payload");
        }
    }

    private <T> T fromJson(String raw, Class<T> type) {
        try {
            return objectMapper.readValue(raw, type);
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("Stored rule JSON is invalid");
        }
    }
}
