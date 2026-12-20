package com.clearplay.util;

public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    private GeoUtils() {
    }

    /** Great-circle distance in kilometres (Haversine formula). */
    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /** Rough bounding box of India, used only to catch typos in custom coordinates. */
    public static boolean looksLikeIndia(double lat, double lon) {
        return lat >= 6.0 && lat <= 37.5 && lon >= 68.0 && lon <= 98.0;
    }
}
