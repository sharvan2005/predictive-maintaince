package com.pmp.predictivemaintenance.prediction.client;

import com.pmp.predictivemaintenance.prediction.client.dto.ExtractFeaturesRequest;
import com.pmp.predictivemaintenance.prediction.client.dto.ExtractFeaturesResponse;
import com.pmp.predictivemaintenance.prediction.client.dto.MlForecastRequest;
import com.pmp.predictivemaintenance.prediction.client.dto.MlForecastResponse;
import com.pmp.predictivemaintenance.prediction.client.dto.PredictRequest;
import com.pmp.predictivemaintenance.prediction.client.dto.PredictResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Service
public class MlPredictionClient {

    private final RestClient restClient;
    private final RestClient forecastRestClient;

    public MlPredictionClient(@Value("${ml.service.base-url:http://localhost:8000}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.forecastRestClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public ExtractFeaturesResponse extractFeatures(ExtractFeaturesRequest request) {
        return restClient.post()
                .uri("/features/extract")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(ExtractFeaturesResponse.class);
    }

    public PredictResponse predict(PredictRequest request) {
        return restClient.post()
                .uri("/predict")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(PredictResponse.class);
    }

    public MlForecastResponse forecast(MlForecastRequest request) {
        return forecastRestClient.post()
                .uri("/forecast")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(MlForecastResponse.class);
    }
}
