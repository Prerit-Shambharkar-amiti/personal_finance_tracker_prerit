package com.amiti.finance.service;

import com.amiti.finance.controller.ForecastController.DailyForecastPoint;
import com.amiti.finance.controller.ForecastController.ForecastMonthResponse;

import java.util.List;

public interface ForecastService {
    ForecastMonthResponse monthForecast();

    List<DailyForecastPoint> dailyForecast();
}
