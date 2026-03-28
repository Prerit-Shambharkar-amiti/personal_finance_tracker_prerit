package com.amiti.finance.service;

import com.amiti.finance.controller.InsightsController.HealthScoreResponse;
import com.amiti.finance.controller.InsightsController.InsightsResponse;

public interface InsightsService {
    HealthScoreResponse healthScore();

    InsightsResponse insights();
}
