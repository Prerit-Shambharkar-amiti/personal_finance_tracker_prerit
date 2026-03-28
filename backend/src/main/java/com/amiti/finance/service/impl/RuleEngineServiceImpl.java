package com.amiti.finance.service.impl;

import com.amiti.finance.controller.RulesController.RuleAction;
import com.amiti.finance.controller.RulesController.RuleCondition;
import com.amiti.finance.controller.TransactionController.TransactionRequest;
import com.amiti.finance.dao.CategoryRepository;
import com.amiti.finance.dao.RuleRepository;
import com.amiti.finance.entity.Category;
import com.amiti.finance.entity.Rule;
import com.amiti.finance.service.RuleEngineService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class RuleEngineServiceImpl implements RuleEngineService {
    private final RuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final ObjectMapper objectMapper;

    public RuleEngineServiceImpl(RuleRepository ruleRepository, CategoryRepository categoryRepository, ObjectMapper objectMapper) {
        this.ruleRepository = ruleRepository;
        this.categoryRepository = categoryRepository;
        this.objectMapper = objectMapper;
    }

    public RuleEvaluationResult applyOnTransactionCreate(UUID userId, TransactionRequest request) {
        UUID categoryId = request.categoryId();
        List<String> tags = request.tags() == null ? new ArrayList<>() : new ArrayList<>(request.tags());
        List<String> alerts = new ArrayList<>();

        List<Rule> rules = ruleRepository.findAllByUserIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(userId);
        for (Rule rule : rules) {
            RuleCondition condition = fromJson(rule.getConditionJson(), RuleCondition.class);
            RuleAction action = fromJson(rule.getActionJson(), RuleAction.class);
            if (condition == null || action == null || !matches(condition, request, categoryId)) {
                continue;
            }

            switch (normalize(action.type())) {
                case "set_category" -> {
                    UUID resolved = resolveCategory(userId, action.value());
                    if (resolved != null) {
                        categoryId = resolved;
                    }
                }
                case "add_tag" -> {
                    String nextTag = blankToNull(action.value());
                    if (nextTag != null && tags.stream().noneMatch(tag -> tag.equalsIgnoreCase(nextTag))) {
                        tags.add(nextTag);
                    }
                }
                case "trigger_alert" -> alerts.add(blankToNull(action.value()) == null ? "Rule alert triggered." : action.value().trim());
                default -> {
                    // Ignore unknown actions to keep the rule engine forward-compatible.
                }
            }
        }

        TransactionRequest nextRequest = new TransactionRequest(
                request.type(),
                request.amount(),
                request.date(),
                request.accountId(),
                categoryId,
                request.destinationAccountId(),
                request.merchant(),
                request.note(),
                request.paymentMethod(),
                request.recurringTransactionId(),
                tags
        );
        return new RuleEvaluationResult(nextRequest, alerts);
    }

    private boolean matches(RuleCondition condition, TransactionRequest request, UUID categoryId) {
        String field = normalize(condition.field());
        String operator = normalize(condition.operator());
        String expected = condition.value() == null ? "" : condition.value().trim();

        return switch (field) {
            case "merchant" -> compareText(request.merchant(), expected, operator);
            case "amount" -> compareNumber(request.amount(), expected, operator);
            case "type" -> compareText(request.type() == null ? null : request.type().name(), expected, operator);
            case "category", "category_id" -> compareText(categoryId == null ? null : categoryId.toString(), expected, operator);
            default -> false;
        };
    }

    private boolean compareText(String actual, String expected, String operator) {
        String safeActual = actual == null ? "" : actual.trim();
        String safeExpected = expected == null ? "" : expected.trim();
        return switch (operator) {
            case "equals", "eq" -> safeActual.equalsIgnoreCase(safeExpected);
            case "contains" -> safeActual.toLowerCase().contains(safeExpected.toLowerCase());
            case "not_equals", "ne" -> !safeActual.equalsIgnoreCase(safeExpected);
            default -> false;
        };
    }

    private boolean compareNumber(BigDecimal actual, String expected, String operator) {
        if (actual == null) {
            return false;
        }
        try {
            BigDecimal value = new BigDecimal(expected);
            return switch (operator) {
                case "equals", "eq" -> actual.compareTo(value) == 0;
                case "greater_than", "gt" -> actual.compareTo(value) > 0;
                case "greater_than_or_equal", "gte" -> actual.compareTo(value) >= 0;
                case "less_than", "lt" -> actual.compareTo(value) < 0;
                case "less_than_or_equal", "lte" -> actual.compareTo(value) <= 0;
                default -> false;
            };
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private UUID resolveCategory(UUID userId, String value) {
        String input = blankToNull(value);
        if (input == null) {
            return null;
        }

        try {
            UUID categoryId = UUID.fromString(input);
            Optional<Category> byId = categoryRepository.findById(categoryId);
            if (byId.isPresent() && (userId.equals(byId.get().getUserId()) || byId.get().getUserId() == null)) {
                return categoryId;
            }
        } catch (IllegalArgumentException ignored) {
            // Continue with name lookup.
        }

        return categoryRepository.findByUserIdAndNameIgnoreCase(userId, input)
                .or(() -> categoryRepository.findByUserIdIsNullAndNameIgnoreCase(input))
                .map(Category::getId)
                .orElse(null);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase().replace('-', '_');
    }

    private <T> T fromJson(String raw, Class<T> type) {
        try {
            return objectMapper.readValue(raw, type);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
