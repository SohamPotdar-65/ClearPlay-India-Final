package com.clearplay.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/** Plain data carriers used by the services and the page. */
public final class Models {

    private Models() {
    }

    public record Ground(String id, String state, String district, String name, double lat, double lon) {
    }

    public record Station(String name, String provider, double lat, double lon, double distanceKm,
                          Double pm25, Instant lastReported, String lastReportedIst,
                          String freshness, long ageMinutes, boolean synthetic) {
    }

    /** One forecast hour in IST. */
    public record HourPoint(LocalDateTime time, double tempC, double humidity, double dewPointC, int rainProb) {
    }

    public record WeatherSummary(boolean available, String message, double avgTempC, double avgHumidity,
                                 double avgDewPointC, double maxDewPointC, int maxRainProb, String windowLabel) {
        public static WeatherSummary unavailable(String message) {
            return new WeatherSummary(false, message, 0, 0, 0, 0, 0, "");
        }
    }

    public record Assessment(String band, String level, String headline, String advice,
                             String batting, String bowling, String timing) {
    }

    public record Dashboard(Ground ground, boolean customGround, String modeLabel, boolean synthetic,
                            Station station, List<Station> nearby, WeatherSummary weather,
                            Assessment assessment, List<String> notes,
                            String googleMapsUrl, String embedMapUrl,
                            Instant generatedAt, String generatedIst) {
    }
}
