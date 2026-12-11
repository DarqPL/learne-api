package com.learne.backend.student.learning.ai;

import com.learne.backend.shared.api.ApiException;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpAiLearningPathClient implements AiLearningPathClient {
    private final AiServiceProperties properties;
    private final RestClient restClient;

    public HttpAiLearningPathClient(AiServiceProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofMillis(properties.timeoutMs());
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);

        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .defaultHeaders(headers -> {
                    if (!properties.internalToken().isBlank()) {
                        headers.set("X-Internal-Service-Token", properties.internalToken());
                    }
                })
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public AiLearningPathResponse generateLearningPath(AiLearningPathRequest request) {
        if (!properties.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is disabled.");
        }

        try {
            return restClient.post()
                    .uri("/learning-path/generate")
                    .body(request)
                    .retrieve()
                    .body(AiLearningPathResponse.class);
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is unavailable.");
        } catch (HttpMessageConversionException ex) {
            // A body that cannot be decoded into the expected contract is a malformed response.
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service returned an invalid learning path response.");
        }
    }

    @Override
    public AiCourseRecommendationResponse generateCourseRecommendations(AiCourseRecommendationRequest request) {
        if (!properties.enabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is disabled.");
        }

        try {
            return restClient.post()
                    .uri("/course-recommendations/generate")
                    .body(request)
                    .retrieve()
                    .body(AiCourseRecommendationResponse.class);
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is unavailable.");
        } catch (HttpMessageConversionException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI service returned an invalid course recommendation response.");
        }
    }
}
