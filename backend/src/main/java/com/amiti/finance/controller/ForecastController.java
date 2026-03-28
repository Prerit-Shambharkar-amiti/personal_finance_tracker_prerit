package com.amiti.finance.controller;

import com.amiti.finance.service.ForecastService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/forecast")
public class ForecastController {
    private final ForecastService forecastService;

    public ForecastController(ForecastService forecastService) {
        this.forecastService = forecastService;
    }

    public record UpcomingExpense(
            UUID recurringId,
            String title,
            LocalDate dueDate,
            BigDecimal amount
    ) {
    }

    public record ForecastMonthResponse(
            BigDecimal currentBalance,
            BigDecimal forecastedEndBalance,
            BigDecimal safeToSpend,
            List<String> riskWarnings,
            List<UpcomingExpense> upcomingExpenses
    ) {
    }

    public record DailyForecastPoint(
            LocalDate date,
            BigDecimal projectedBalance
    ) {
    }

    @GetMapping("/month")
    public ForecastMonthResponse monthForecast() {
        return forecastService.monthForecast();
    }

    @GetMapping("/daily")
    public List<DailyForecastPoint> dailyForecast() {
        return forecastService.dailyForecast();
    }
}
