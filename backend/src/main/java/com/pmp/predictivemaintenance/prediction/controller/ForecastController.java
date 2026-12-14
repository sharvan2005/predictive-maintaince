package com.pmp.predictivemaintenance.prediction.controller;

import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse;
import com.pmp.predictivemaintenance.prediction.service.HealthForecastService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/machines")
public class ForecastController {

    private final HealthForecastService healthForecastService;

    public ForecastController(HealthForecastService healthForecastService) {
        this.healthForecastService = healthForecastService;
    }

    @GetMapping("/{machineCode}/forecast")
    public ResponseEntity<MachineForecastResponse> getMachineForecast(
            @PathVariable("machineCode") String machineCode) {
        return ResponseEntity.ok(healthForecastService.getForecast(machineCode));
    }
}
