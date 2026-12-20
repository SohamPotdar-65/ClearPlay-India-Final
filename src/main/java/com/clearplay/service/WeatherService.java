package com.clearplay.service;

import com.clearplay.config.AppProperties;
import com.clearplay.model.Models.HourPoint;
import com.clearplay.model.Models.WeatherSummary;
import com.clearplay.util.TimeUtils;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Hourly forecast from Open-Meteo (no API key). */
@Component
public class WeatherService {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ENGLISH);

    private final RestClient http;

    public WeatherService(AppProperties props, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.http = builder.baseUrl(props.weather().baseUrl()).requestFactory(factory).build();
    }

    /** The next 24 forecast hours, in IST, starting from the current hour. */
    public List<HourPoint> next24Hours(double lat, double lon) {
        try {
            JsonNode root = http.get()
                    .uri("/forecast?latitude={lat}&longitude={lon}"
                                    + "&hourly=temperature_2m,relative_humidity_2m,dew_point_2m,precipitation_probability"
                                    + "&timezone={tz}&forecast_days=2",
                            lat, lon, TimeUtils.IST.getId())
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return List.of();
            }
            JsonNode hourly = root.path("hourly");
            JsonNode times = hourly.path("time");
            JsonNode temp = hourly.path("temperature_2m");
            JsonNode rh = hourly.path("relative_humidity_2m");
            JsonNode dew = hourly.path("dew_point_2m");
            JsonNode rain = hourly.path("precipitation_probability");

            LocalDateTime start = LocalDateTime.now(TimeUtils.IST).truncatedTo(ChronoUnit.HOURS);
            LocalDateTime end = start.plusHours(24);
            List<HourPoint> out = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                LocalDateTime t = LocalDateTime.parse(times.get(i).asText());
                if (t.isBefore(start) || !t.isBefore(end)) {
                    continue;
                }
                if (!hasValue(temp, i) || !hasValue(rh, i) || !hasValue(dew, i)) {
                    continue;
                }
                int rainProb = hasValue(rain, i) ? (int) Math.round(rain.get(i).asDouble()) : 0;
                out.add(new HourPoint(t, temp.get(i).asDouble(), rh.get(i).asDouble(),
                        dew.get(i).asDouble(), rainProb));
            }
            return out;
        } catch (RestClientException e) {
            throw new DataSourceException("Weather forecast unavailable: " + e.getMessage(), e);
        }
    }

    private static boolean hasValue(JsonNode array, int i) {
        return array.has(i) && !array.get(i).isNull();
    }

    /** Summary of the next 12 hours for dew point, humidity and rain probability. */
    public WeatherSummary summarise(List<HourPoint> hours) {
        List<HourPoint> window = hours.stream().limit(12).toList();
        if (window.isEmpty()) {
            return WeatherSummary.unavailable("The forecast returned no hours.");
        }
        double temp = window.stream().mapToDouble(HourPoint::tempC).average().orElse(0);
        double rh = window.stream().mapToDouble(HourPoint::humidity).average().orElse(0);
        double dewAvg = window.stream().mapToDouble(HourPoint::dewPointC).average().orElse(0);
        double dewMax = window.stream().mapToDouble(HourPoint::dewPointC).max().orElse(0);
        int rain = window.stream().mapToInt(HourPoint::rainProb).max().orElse(0);
        String label = window.get(0).time().format(LABEL) + " to "
                + window.get(window.size() - 1).time().format(LABEL) + " IST";
        return new WeatherSummary(true, "", temp, rh, dewAvg, dewMax, rain, label);
    }
}
