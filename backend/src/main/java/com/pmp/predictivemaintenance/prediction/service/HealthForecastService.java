package com.pmp.predictivemaintenance.prediction.service;

import com.pmp.predictivemaintenance.common.exception.ResourceNotFoundException;
import com.pmp.predictivemaintenance.machine.Machine;
import com.pmp.predictivemaintenance.machine.repository.MachineRepository;
import com.pmp.predictivemaintenance.prediction.Prediction;
import com.pmp.predictivemaintenance.prediction.client.MlPredictionClient;
import com.pmp.predictivemaintenance.prediction.client.dto.MlForecastRequest;
import com.pmp.predictivemaintenance.prediction.client.dto.MlForecastResponse;
import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse;
import com.pmp.predictivemaintenance.prediction.dto.MachineForecastResponse.HealthScorePoint;
import com.pmp.predictivemaintenance.prediction.repository.PredictionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class HealthForecastService {

    private static final Logger log = LoggerFactory.getLogger(HealthForecastService.class);

    private static final int MIN_OBSERVATIONS = 5;
    private static final int DEFAULT_HORIZON_MINUTES = 15;
    private static final int DEFAULT_STEPS = 5;
    private static final int MAX_CHART_HISTORY_POINTS = 60;
    private static final Duration STALE_WARNING_THRESHOLD = Duration.ofMinutes(30);
    private static final Duration STALE_UNAVAILABLE_THRESHOLD = Duration.ofHours(24);

    private final MachineRepository machineRepository;
    private final PredictionRepository predictionRepository;
    private final MlPredictionClient mlPredictionClient;

    public HealthForecastService(
            MachineRepository machineRepository,
            PredictionRepository predictionRepository,
            MlPredictionClient mlPredictionClient) {
        this.machineRepository = machineRepository;
        this.predictionRepository = predictionRepository;
        this.mlPredictionClient = mlPredictionClient;
    }

    public MachineForecastResponse getForecast(String machineCode) {
        Machine machine = resolveMachine(machineCode);
        String exactCode = machine.getMachineCode();

        List<Prediction> rawPredictions =
                predictionRepository.findTop300ByMachineIdOrderByTsDesc(machine.getId());

        List<HealthScorePoint> validChronological = rawPredictions.stream()
                .filter(p -> p.getTs() != null
                        && p.getHealthScore() != null
                        && Double.isFinite(p.getHealthScore())
                        && p.getHealthScore() >= 0.0
                        && p.getHealthScore() <= 100.0)
                .sorted(Comparator.comparing(Prediction::getTs))
                .map(p -> new HealthScorePoint(p.getTs(), p.getHealthScore()))
                .toList();

        List<HealthScorePoint> chartHistory = tailPoints(validChronological, MAX_CHART_HISTORY_POINTS);

        if (validChronological.size() < MIN_OBSERVATIONS) {
            Double latestScore = validChronological.isEmpty()
                    ? null
                    : validChronological.get(validChronological.size() - 1).healthScore();
            Instant latestTs = validChronological.isEmpty()
                    ? null
                    : validChronological.get(validChronological.size() - 1).timestamp();
            Instant startTs = validChronological.isEmpty()
                    ? null
                    : validChronological.get(0).timestamp();

            return MachineForecastResponse.unavailable(
                    exactCode,
                    "INSUFFICIENT_DATA",
                    "At least " + MIN_OBSERVATIONS + " valid historical predictions are required "
                            + "to compute a health forecast (found " + validChronological.size() + ").",
                    false,
                    latestScore,
                    latestTs,
                    chartHistory,
                    validChronological.size(),
                    startTs,
                    latestTs
            );
        }

        Instant earliestTs = validChronological.get(0).timestamp();
        Instant latestTs = validChronological.get(validChronological.size() - 1).timestamp();
        Double latestScore = validChronological.get(validChronological.size() - 1).healthScore();
        Duration age = Duration.between(latestTs, Instant.now());

        if (age.compareTo(STALE_UNAVAILABLE_THRESHOLD) > 0) {
            return MachineForecastResponse.unavailable(
                    exactCode,
                    "STALE_DATA",
                    "Latest health observation is older than 24 hours (" + latestTs + "). "
                            + "Collect recent telemetry before generating a current health forecast.",
                    true,
                    latestScore,
                    latestTs,
                    chartHistory,
                    validChronological.size(),
                    earliestTs,
                    latestTs
            );
        }

        boolean isStale = age.compareTo(STALE_WARNING_THRESHOLD) > 0;

        MlForecastRequest request = new MlForecastRequest(
                exactCode,
                validChronological.stream()
                        .map(pt -> new MlForecastRequest.ObservationInput(
                                pt.timestamp().toString(),
                                pt.healthScore()))
                        .toList(),
                DEFAULT_HORIZON_MINUTES,
                DEFAULT_STEPS
        );

        MlForecastResponse mlResponse;
        try {
            mlResponse = mlPredictionClient.forecast(request);
        } catch (ResourceAccessException ex) {
            log.error("ML forecasting service unavailable or timed out for machine '{}': {}",
                    exactCode, ex.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "ML forecasting service is unavailable or timed out."
            );
        } catch (RestClientResponseException ex) {
            log.error("ML forecasting service returned HTTP {} for machine '{}': {}",
                    ex.getStatusCode(), exactCode, ex.getMessage());
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "ML forecasting service failed to process the forecast request."
            );
        }

        if (mlResponse == null || mlResponse.status() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "ML forecasting service returned an empty or malformed response."
            );
        }

        if (!mlResponse.available()) {
            return MachineForecastResponse.unavailable(
                    exactCode,
                    mlResponse.status(),
                    mlResponse.reason(),
                    isStale,
                    mlResponse.latestHealthScore() != null ? mlResponse.latestHealthScore() : latestScore,
                    latestTs,
                    chartHistory,
                    mlResponse.sampleCount() != null ? mlResponse.sampleCount() : validChronological.size(),
                    earliestTs,
                    latestTs
            );
        }

        List<HealthScorePoint> forecastPoints = mlResponse.forecastPoints() == null
                ? List.of()
                : mlResponse.forecastPoints().stream()
                        .map(pt -> new HealthScorePoint(Instant.parse(pt.timestamp()), pt.healthScore()))
                        .toList();

        if (forecastPoints.isEmpty() || mlResponse.predictedHealthScore() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "ML forecasting service returned incomplete forecast points."
            );
        }

        String reason = isStale
                ? "Note: Latest observation is more than 30 minutes old (" + latestTs + "); forecast reflects historical trend."
                : mlResponse.reason();

        return new MachineForecastResponse(
                exactCode,
                true,
                mlResponse.status(),
                reason,
                isStale,
                mlResponse.latestHealthScore() != null ? mlResponse.latestHealthScore() : latestScore,
                latestTs,
                chartHistory,
                forecastPoints,
                mlResponse.horizonMinutes() != null ? mlResponse.horizonMinutes() : DEFAULT_HORIZON_MINUTES,
                mlResponse.predictedHealthScore(),
                mlResponse.estimatedHealthChange(),
                mlResponse.trend(),
                mlResponse.modelName(),
                mlResponse.sampleCount() != null ? mlResponse.sampleCount() : validChronological.size(),
                mlResponse.holdoutMae(),
                earliestTs,
                latestTs,
                mlResponse.generatedAt() != null ? Instant.parse(mlResponse.generatedAt()) : Instant.now()
        );
    }

    private Machine resolveMachine(String machineCode) {
        if (machineCode == null || machineCode.isBlank()) {
            throw new IllegalArgumentException("Machine code cannot be empty.");
        }

        String normalized = machineCode.trim();
        Optional<Machine> machineOpt = machineRepository.findByMachineCode(normalized);
        if (machineOpt.isEmpty()) {
            machineOpt = machineRepository.findByMachineCode(normalized.toUpperCase());
        }
        if (machineOpt.isEmpty() && normalized.contains("-")) {
            machineOpt = machineRepository.findByMachineCode(normalized.replace("-", "").toUpperCase());
        }

        return machineOpt.orElseThrow(() ->
                new ResourceNotFoundException("Machine not found with code: " + normalized));
    }

    private static List<HealthScorePoint> tailPoints(List<HealthScorePoint> points, int maxCount) {
        if (points.size() <= maxCount) {
            return points;
        }
        return points.subList(points.size() - maxCount, points.size());
    }
}
