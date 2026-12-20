package com.clearplay.service;

import com.clearplay.model.Models.Ground;
import com.clearplay.model.Models.Station;
import com.clearplay.util.TimeUtils;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Random;

/** Produces a clearly fake PM2.5 reading so the app can be demoed without an API key. */
@Component
public class SyntheticService {

    public Station stationFor(Ground ground) {
        Instant now = Instant.now();
        int hour = now.atZone(TimeUtils.IST).getHour();
        long day = now.atZone(TimeUtils.IST).toLocalDate().toEpochDay();

        Random random = new Random(Objects.hash(Math.round(ground.lat() * 100), Math.round(ground.lon() * 100), day));
        double base = 40 + random.nextInt(160);
        double dailyCurve = 1.0 + 0.25 * Math.cos(2 * Math.PI * (hour - 7) / 24.0);
        double pm25 = Math.round(base * dailyCurve * 10.0) / 10.0;

        Instant reported = now.minus(12, ChronoUnit.MINUTES);
        return new Station("Synthetic demo station (FAKE DATA)", "Synthetic generator",
                ground.lat(), ground.lon(), 1.0, pm25, reported,
                TimeUtils.formatIst(reported), "Fresh", 12, true);
    }
}
