package com.clearplay.service;

import com.clearplay.data.GroundCatalog;
import com.clearplay.model.Models.Assessment;
import com.clearplay.model.Models.Dashboard;
import com.clearplay.model.Models.Ground;
import com.clearplay.model.Models.HourPoint;
import com.clearplay.model.Models.Station;
import com.clearplay.model.Models.WeatherSummary;
import com.clearplay.util.GeoUtils;
import com.clearplay.util.TimeUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Builds everything the page (and the AWS endpoints) need for one ground. */
@Service
public class DashboardService {

    private static final double FAR_STATION_KM = 15.0;

    private final GroundCatalog catalog;
    private final OpenAqClient openAq;
    private final SyntheticService synthetic;
    private final WeatherService weather;
    private final AssessmentService assessments;

    public DashboardService(GroundCatalog catalog, OpenAqClient openAq, SyntheticService synthetic,
                            WeatherService weather, AssessmentService assessments) {
        this.catalog = catalog;
        this.openAq = openAq;
        this.synthetic = synthetic;
        this.weather = weather;
        this.assessments = assessments;
    }

    /**
     * @param groundId catalog id; ignored when both lat and lon are given
     * @param mode     "live" or "synthetic"; blank means live when an OpenAQ key exists, else synthetic
     * @throws IllegalArgumentException for invalid input (shown to the user)
     */
    public Dashboard build(String groundId, String mode, Double lat, Double lon) {
        Ground ground = resolveGround(groundId, lat, lon);
        boolean custom = "custom".equals(ground.id());
        boolean live = useLive(mode);

        List<String> notes = new ArrayList<>();
        List<Station> nearby = List.of();
        Station primary = null;

        if (live) {
            try {
                nearby = openAq.nearbyPm25(ground.lat(), ground.lon());
                primary = pickPrimary(nearby);
                if (nearby.isEmpty()) {
                    notes.add("No OpenAQ PM2.5 stations were found within " + openAq.radiusKm()
                            + " km of this location.");
                } else if (primary == null) {
                    notes.add("Nearby stations were found but none has a latest PM2.5 reading.");
                }
            } catch (DataSourceException e) {
                notes.add(e.getMessage());
            }
        } else {
            primary = synthetic.stationFor(ground);
            nearby = List.of(primary);
            notes.add("SYNTHETIC DEMO: this PM2.5 value is generated and fake. Do not use it for real decisions.");
        }

        if (primary != null && !primary.synthetic()) {
            if ("Stale".equals(primary.freshness())) {
                notes.add("The latest reading is stale (over 6 hours old). Treat it with caution.");
            }
            if (primary.distanceKm() > FAR_STATION_KM) {
                notes.add(String.format(Locale.ROOT,
                        "The nearest station is %.1f km away and may not match conditions at the ground.",
                        primary.distanceKm()));
            }
        }

        List<HourPoint> hours = List.of();
        WeatherSummary weatherSummary;
        try {
            hours = weather.next24Hours(ground.lat(), ground.lon());
            weatherSummary = weather.summarise(hours);
        } catch (DataSourceException e) {
            weatherSummary = WeatherSummary.unavailable(e.getMessage());
            notes.add(e.getMessage());
        }

        Double pm25 = primary == null ? null : primary.pm25();
        Assessment assessment = assessments.assess(pm25, weatherSummary, hours);

        Instant now = Instant.now();
        return new Dashboard(
                ground, custom,
                live ? "Live OpenAQ" : "Synthetic demo (fake data)",
                !live,
                primary, nearby, weatherSummary, assessment, notes,
                googleMapsUrl(ground), embedMapUrl(ground),
                now, TimeUtils.formatIst(now));
    }

    private boolean useLive(String mode) {
        if (mode == null || mode.isBlank()) {
            return openAq.isConfigured();
        }
        return !"synthetic".equalsIgnoreCase(mode.trim());
    }

    private Ground resolveGround(String groundId, Double lat, Double lon) {
        if (lat != null || lon != null) {
            if (lat == null || lon == null) {
                throw new IllegalArgumentException("Enter both latitude and longitude, or leave both empty.");
            }
            if (!GeoUtils.looksLikeIndia(lat, lon)) {
                throw new IllegalArgumentException(
                        "Those coordinates are outside India. Check that latitude comes first (for example 19.07, 72.87).");
            }
            return new Ground("custom", "Custom", "Custom coordinates", "Custom location", lat, lon);
        }
        if (groundId == null || groundId.isBlank()) {
            return catalog.defaultGround();
        }
        return catalog.find(groundId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown ground: " + groundId));
    }

    /** Nearest station that has a reading, preferring ones that are not stale. */
    private Station pickPrimary(List<Station> stations) {
        return stations.stream()
                .filter(s -> s.pm25() != null)
                .min(Comparator
                        .comparing((Station s) -> "Stale".equals(s.freshness()))
                        .thenComparingDouble(Station::distanceKm))
                .orElse(null);
    }

    private static String googleMapsUrl(Ground g) {
        return String.format(Locale.ROOT, "https://www.google.com/maps?q=%.5f,%.5f", g.lat(), g.lon());
    }

    private static String embedMapUrl(Ground g) {
        double d = 0.02;
        return String.format(Locale.ROOT,
                "https://www.openstreetmap.org/export/embed.html?bbox=%.5f%%2C%.5f%%2C%.5f%%2C%.5f&layer=mapnik&marker=%.5f%%2C%.5f",
                g.lon() - d, g.lat() - d, g.lon() + d, g.lat() + d, g.lat(), g.lon());
    }
}
