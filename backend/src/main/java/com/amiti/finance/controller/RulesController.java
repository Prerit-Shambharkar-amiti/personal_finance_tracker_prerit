package com.amiti.finance.controller;

import com.amiti.finance.service.RuleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rules")
public class RulesController {
    private final RuleService ruleService;

    public RulesController(RuleService ruleService) {
        this.ruleService = ruleService;
    }

    public record RuleCondition(
            @NotBlank String field,
            @NotBlank String operator,
            @NotBlank String value
    ) {
    }

    public record RuleAction(
            @NotBlank String type,
            @NotBlank String value
    ) {
    }

    public record RuleRequest(
            @NotNull @Valid RuleCondition condition,
            @NotNull @Valid RuleAction action,
            Boolean active,
            @Min(1) @Max(1000) Integer priority
    ) {
    }

    public record RuleResponse(
            UUID id,
            RuleCondition condition,
            RuleAction action,
            boolean active,
            int priority
    ) {
    }

    @GetMapping
    public List<RuleResponse> list() {
        return ruleService.list();
    }

    @PostMapping
    public ResponseEntity<RuleResponse> create(@RequestBody @Valid RuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ruleService.create(request));
    }

    @PutMapping("/{id}")
    public RuleResponse update(@PathVariable UUID id, @RequestBody @Valid RuleRequest request) {
        return ruleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        ruleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
