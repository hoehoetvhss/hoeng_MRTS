package com.hoeng.mrts.config;

import java.util.Objects;

public record WorldSyncConfig(boolean enabled, GeoLocation location) {
    public WorldSyncConfig {
        Objects.requireNonNull(location, "location must not be null");
    }
}
