package com.hoeng.mrts.config;

import java.util.List;

public record LocationPreset(String id, String displayName, GeoLocation location) {
    public static final List<LocationPreset> DEFAULTS = List.of(
            new LocationPreset("seoul", "서울시청", GeoLocation.SEOUL_CITY_HALL),
            new LocationPreset("busan", "부산", new GeoLocation(35.1796, 129.0756)),
            new LocationPreset("jeju", "제주", new GeoLocation(33.4996, 126.5312)),
            new LocationPreset("tokyo", "도쿄", new GeoLocation(35.6762, 139.6503)),
            new LocationPreset("new_york", "뉴욕", new GeoLocation(40.7128, -74.0060)),
            new LocationPreset("london", "런던", new GeoLocation(51.5074, -0.1278)),
            new LocationPreset("tromso", "트롬쇠 (극지)", new GeoLocation(69.6492, 18.9553))
    );

    public static final List<String> TIMEZONE_PRESETS = List.of(
            "Asia/Seoul",
            "Asia/Tokyo",
            "UTC",
            "America/New_York",
            "Europe/London",
            "system"
    );
}
