package com.clearplay.service;

import com.clearplay.config.AppProperties;
import com.clearplay.model.Models.Station;
import com.clearplay.util.GeoUtils;
import com.clearplay.util.TimeUtils;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Finds PM2.5 stations near a point and reads their latest values from OpenAQ v3. */
@Component
public class OpenAqClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAqClient.class);
    private static final String PM25_PARAMETER_ID = "2";

    private final RestClient http;
    private final AppProperties.OpenAq cfg;

    public OpenAqClient(AppProperties props, RestClient.Builder builder) {
        this.cfg = props.openaq();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(12_000);
        this.http = builder
                .baseUrl(cfg.baseUrl())
                .requestFactory(factory)
                .defaultHeader("X-API-Key", cfg.apiKey() == null ? "" : cfg.apiKey())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public boolean isConfigured() {
        return cfg.apiKey() != null && !cfg.apiKey().isBlank();
    }

    public int radiusKm() {
        return cfg.radiusMeters() / 1000;
    }

    /** Nearest stations (closest first) that report PM2.5, each with its latest value if available. */
    public List<Station> nearbyPm25(double lat, double lon) {
        if (!isConfigured()) {
            throw new DataSourceException(
                    "OPENAQ_API_KEY is not set. Set it and restart, or choose Synthetic demo.");
        }
        try {
            String coordinates = String.format(Locale.ROOT, "%.5f,%.5f", lat, lon);
            JsonNode locations = http.get()
                    .uri("/locations?coordinates={c}&radius={r}&parameters_id={p}&limit=100",
                            coordinates, cfg.radiusMeters(), PM25_PARAMETER_ID)
                    .retrieve()
                    .body(JsonNode.class);
            if (locations == null) {
                return List.of();
            }

            List<Candidate> candidates = new ArrayList<>();
            for (JsonNode loc : locations.path("results")) {
                long sensorId = pm25SensorId(loc);
                JsonNode coords = loc.path("coordinates");
                if (sensorId < 0 || !coords.hasNonNull("latitude") || !coords.hasNonNull("longitude")) {
                    continue;
                }
                double sLat = coords.path("latitude").asDouble();
                double sLon = coords.path("longitude").asDouble();
                candidates.add(new Candidate(
                        loc.path("id").asLong(),
                        loc.path("name").asText("Unnamed station"),
                        loc.path("provider").path("name").asText("Unknown provider"),
                        sLat, sLon, sensorId,
                        GeoUtils.haversineKm(lat, lon, sLat, sLon)));
            }
            candidates.sort(Comparator.comparingDouble(Candidate::distanceKm));

            List<Station> stations = new ArrayList<>();
            for (Candidate c : candidates.stream().limit(cfg.maxStations()).toList()) {
                stations.add(withLatest(c));
            }
            return stations;
        } catch (RestClientResponseException e) {
            throw new DataSourceException(describe(e), e);
        } catch (RestClientException e) {
            throw new DataSourceException("Could not reach OpenAQ: " + e.getMessage(), e);
        }
    }

    private static long pm25SensorId(JsonNode location) {
        for (JsonNode sensor : location.path("sensors")) {
            if ("pm25".equalsIgnoreCase(sensor.path("parameter").path("name").asText())) {
                return sensor.path("id").asLong(-1);
            }
        }
        return -1;
    }

    private Station withLatest(Candidate c) {
        Double value = null;
        Instant reported = null;
        try {
            JsonNode latest = http.get().uri("/locations/{id}/latest", c.id())
                    .retrieve().body(JsonNode.class);
            if (latest != null) {
                for (JsonNode item : latest.path("results")) {
                    if (item.path("sensorsId").asLong(-1) != c.sensorId()) {
                        continue;
                    }
                    JsonNode v = item.path("value");
                    String utc = item.path("datetime").path("utc").asText(null);
                    if (v.isNumber() && v.asDouble() >= 0 && utc != null) {
                        value = v.asDouble();
                        reported = Instant.parse(utc);
                    }
                    break;
                }
            }
        } catch (RestClientException | DateTimeParseException e) {
            log.warn("Latest PM2.5 lookup failed for OpenAQ location {}: {}", c.id(), e.getMessage());
        }

        long age = reported == null ? 0 : Math.max(0, Duration.between(reported, Instant.now()).toMinutes());
        return new Station(
                c.name(), c.provider(), c.lat(), c.lon(), c.distanceKm(),
                value, reported,
                reported == null ? "No reading" : TimeUtils.formatIst(reported),
                reported == null ? "No data" : TimeUtils.freshness(age),
                age, false);
    }

    private static String describe(RestClientResponseException e) {
        int status = e.getStatusCode().value();
        return switch (status) {
            case 401, 403 -> "OpenAQ rejected the API key (HTTP " + status + "). Check OPENAQ_API_KEY.";
            case 429 -> "OpenAQ rate limit reached (HTTP 429). Wait a minute and try again.";
            default -> "OpenAQ returned HTTP " + status + ". Try again shortly.";
        };
    }

    private record Candidate(long id, String name, String provider, double lat, double lon,
                             long sensorId, double distanceKm) {
    }
}
