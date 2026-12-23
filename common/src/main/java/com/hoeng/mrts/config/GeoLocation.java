package com.hoeng.mrts.config;

public record GeoLocation(double latitude, double longitude, double elevation) {
    public static final GeoLocation SEOUL_CITY_HALL = new GeoLocation(37.5663, 126.9779, 0.0);

    public GeoLocation {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Latitude must be between -90.0 and 90.0: " + latitude);
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Longitude must be between -180.0 and 180.0: " + longitude);
        }
        if (!Double.isFinite(elevation) || elevation < -500.0 || elevation > 10000.0) {
            throw new IllegalArgumentException("Elevation must be between -500.0 and 10000.0 meters: " + elevation);
        }
    }

    public GeoLocation(double latitude, double longitude) {
        this(latitude, longitude, 0.0);
    }
}
