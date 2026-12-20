package com.clearplay;

import com.clearplay.util.GeoUtils;
import com.clearplay.util.TimeUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeoUtilsTest {

    @Test
    void mumbaiToDelhiIsAboutElevenHundredFiftyKm() {
        double km = GeoUtils.haversineKm(19.0760, 72.8777, 28.6139, 77.2090);
        assertThat(km).isBetween(1130.0, 1170.0);
    }

    @Test
    void samePointIsZero() {
        assertThat(GeoUtils.haversineKm(12.9, 77.5, 12.9, 77.5)).isZero();
    }

    @Test
    void indiaBoundingBox() {
        assertThat(GeoUtils.looksLikeIndia(19.07, 72.87)).isTrue();
        assertThat(GeoUtils.looksLikeIndia(72.87, 19.07)).isFalse();
    }

    @Test
    void freshnessLabels() {
        assertThat(TimeUtils.freshness(30)).isEqualTo("Fresh");
        assertThat(TimeUtils.freshness(200)).isEqualTo("Aging");
        assertThat(TimeUtils.freshness(500)).isEqualTo("Stale");
    }
}
