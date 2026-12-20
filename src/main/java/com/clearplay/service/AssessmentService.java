package com.clearplay.service;

import com.clearplay.model.Models.Assessment;
import com.clearplay.model.Models.HourPoint;
import com.clearplay.model.Models.WeatherSummary;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns a PM2.5 value plus a short forecast into practice-planning guidance.
 * Bands follow the CPCB PM2.5 breakpoints (ug/m3) but this is a planning aid,
 * not an AQI calculator or a health assessment.
 */
@Component
public class AssessmentService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    public Assessment assess(Double pm25, WeatherSummary weather, List<HourPoint> hours) {
        String band;
        String level;
        String headline;
        String advice;

        if (pm25 == null) {
            band = "No reading";
            level = "unknown";
            headline = "No PM2.5 reading available";
            advice = "Check the nearest CPCB or state pollution board station before deciding, "
                    + "and judge visibility and air quality on the day.";
        } else if (pm25 <= 30) {
            band = "Good";
            level = "good";
            headline = "Clear to practise";
            advice = "Full sessions are fine for most players.";
        } else if (pm25 <= 60) {
            band = "Satisfactory";
            level = "satisfactory";
            headline = "Fine for normal practice";
            advice = "Normal sessions work. Players with asthma or heart conditions should take it easier.";
        } else if (pm25 <= 90) {
            band = "Moderate";
            level = "moderate";
            headline = "Trim the intensity";
            advice = "Keep sessions shorter, add rest breaks and skip hard conditioning. "
                    + "Children and anyone with breathing problems should do light skills only.";
        } else if (pm25 <= 120) {
            band = "Poor";
            level = "poor";
            headline = "Light nets only";
            advice = "Limit practice to about an hour of low-intensity skills. No sprints or fitness blocks outdoors.";
        } else if (pm25 <= 250) {
            band = "Very poor";
            level = "verypoor";
            headline = "Move indoors";
            advice = "Avoid outdoor practice. Use indoor nets, video review or mobility work instead.";
        } else {
            band = "Severe";
            level = "severe";
            headline = "Do not practise outdoors";
            advice = "Cancel outdoor sessions and follow official CPCB/state advisories.";
        }

        return new Assessment(band, level, headline, advice,
                batting(pm25, weather), bowling(weather), timing(pm25, hours));
    }

    private String batting(Double pm25, WeatherSummary w) {
        List<String> parts = new ArrayList<>();
        if (w.available()) {
            if (w.maxDewPointC() >= 20 || w.avgHumidity() >= 80) {
                parts.add("Dew is likely later in the day, which makes the outfield slick and the ball skid on, "
                        + "so batting usually gets easier into the evening.");
            }
            if (w.maxRainProb() >= 60) {
                parts.add("Rain is likely, so expect interruptions and a damp surface.");
            }
            if (w.avgTempC() >= 34 && w.avgHumidity() < 40) {
                parts.add("Hot and dry: the pitch may dry out and take more turn as the day goes on.");
            }
        }
        if (pm25 != null && pm25 > 120) {
            parts.add("Haze makes the ball harder to pick up against the sky, so take extra care with high catches.");
        }
        if (!w.available()) {
            return "Forecast unavailable, so judge the pitch and light on the day.";
        }
        return parts.isEmpty() ? "Conditions look neutral for batting." : String.join(" ", parts);
    }

    private String bowling(WeatherSummary w) {
        if (!w.available()) {
            return "Forecast unavailable, so judge the pitch and light on the day.";
        }
        List<String> parts = new ArrayList<>();
        if (w.avgHumidity() >= 70 && w.avgTempC() <= 30 && w.maxDewPointC() < 20) {
            parts.add("Humid, mild air can help the new ball swing early on.");
        }
        if (w.maxDewPointC() >= 20) {
            parts.add("Dew makes the ball wet and hard to grip, and spinners feel it most. "
                    + "Keep towels handy and plan ball changes.");
        }
        if (w.avgTempC() >= 34 && w.avgHumidity() < 40) {
            parts.add("Dry heat can help spin as the pitch wears; keep seam spells short and drink often.");
        }
        if (w.maxRainProb() >= 30 && w.maxRainProb() < 60) {
            parts.add("Showers are possible, so have a backup plan.");
        }
        return parts.isEmpty() ? "Conditions look neutral for bowling." : String.join(" ", parts);
    }

    private String timing(Double pm25, List<HourPoint> hours) {
        if (pm25 != null && pm25 > 120) {
            return "Postpone outdoor practice. Recheck the reading later; if it improves, "
                    + "early afternoon is usually the cleanest part of the day.";
        }
        if (hours.size() < 2) {
            return pm25 != null && pm25 > 60
                    ? "Smog often eases around midday and early afternoon (about 11:00 to 16:00), "
                    + "so aim for that rather than early morning or late evening."
                    : "No forecast available. Pick a time that avoids heat and rain, and recheck the reading first.";
        }

        double bestScore = Double.MAX_VALUE;
        int bestIndex = -1;
        for (int i = 0; i + 1 < hours.size(); i++) {
            HourPoint a = hours.get(i);
            HourPoint b = hours.get(i + 1);
            if (!b.time().equals(a.time().plusHours(1))) {
                continue;
            }
            if (a.time().getHour() < 6 || b.time().getHour() > 19) {
                continue;
            }
            double score = (score(a, pm25) + score(b, pm25)) / 2.0;
            if (score < bestScore) {
                bestScore = score;
                bestIndex = i;
            }
        }
        if (bestIndex < 0) {
            return "No daylight window in the next 24 hours. Plan for the next morning and recheck the reading.";
        }

        HourPoint first = hours.get(bestIndex);
        HourPoint second = hours.get(bestIndex + 1);
        LocalDateTime start = first.time();
        LocalDateTime end = start.plusHours(2);
        String when = start.toLocalDate().equals(LocalDate.now(com.clearplay.util.TimeUtils.IST)) ? "today" : "tomorrow";
        int rain = Math.max(first.rainProb(), second.rainProb());
        double dew = Math.max(first.dewPointC(), second.dewPointC());
        return String.format(Locale.ROOT,
                "Best two-hour window in the next 24 hours: %s %s to %s IST (%s). Rain chance up to %d%%, dew point about %.0f\u00B0C.",
                DAY.format(start), HOUR.format(start), HOUR.format(end), when, rain, dew);
    }

    /** Lower is better. */
    private double score(HourPoint h, Double pm25) {
        double s = h.rainProb();
        int hour = h.time().getHour();
        if (h.dewPointC() >= 20 && (hour >= 17 || hour < 9)) {
            s += 15;
        }
        if (pm25 != null && pm25 >= 60 && (hour < 10 || hour >= 17)) {
            s += 25;
        }
        return s;
    }
}
