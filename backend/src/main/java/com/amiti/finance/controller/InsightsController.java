package com.amiti.finance.controller;

import com.amiti.finance.service.InsightsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/insights")
public class InsightsController {
    private final InsightsService insightsService;

    public InsightsController(InsightsService insightsService) {
        this.insightsService = insightsService;
    }

    public record FactorScore(
            String key,
            int score,
            String detail
    ) {
    }

    public record HealthScoreResponse(
            int score,
            List<FactorScore> factors,
            List<String> suggestions
    ) {
    }

    public record InsightItem(
            String title,
            String message,
            String tone,
            BigDecimal value
    ) {
    }

    public record InsightsResponse(
            HealthScoreResponse healthScore,
            List<InsightItem> highlights
    ) {
    }

    @GetMapping("/health-score")
    public HealthScoreResponse healthScore() {
        return insightsService.healthScore();
    }

    @GetMapping
    public InsightsResponse insights() {
        return insightsService.insights();
    }
}
