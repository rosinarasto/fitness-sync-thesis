package io.github.rosinarasto.sync.adapter.strava.client.request;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Shared helper for building HTTP requests to Strava.
 * <p>
 * Centralizes common headers and safe URI query parameter construction.
 */
@Component
public class StravaRequestFactory {

    public HttpRequest authorizedGet(String accessToken, URI uri) {
        return HttpRequest.newBuilder(uri)
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .build();
    }

    public HttpRequest formPost(URI uri, String formBody) {
        return HttpRequest.newBuilder(uri)
                .POST(HttpRequest.BodyPublishers.ofString(formBody))
                .header("Accept", "application/json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .build();
    }

    public HttpRequest formPost(URI uri, Map<String, String> formData) {
        return formPost(uri, buildFormBody(formData));
    }

    public URI buildUri(String baseUrl, Map<String, String> queryParams) {
        if (queryParams == null || queryParams.isEmpty()) {
            return URI.create(baseUrl);
        }

        String query = queryParams.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));

        return URI.create(baseUrl + "?" + query);
    }

    public String buildFormBody(Map<String, String> formData) {
        if (formData == null || formData.isEmpty()) {
            return "";
        }

        return formData.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
