package com.hoeng.mrts.astronomy;

import com.hoeng.mrts.config.GeoLocation;
import org.shredzone.commons.suncalc.MoonIllumination;
import org.shredzone.commons.suncalc.SunTimes;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SunTimeCalculator {
    private static final long SUNRISE_TICK = 0L;
    private static final long NOON_TICK = 6000L;
    private static final long SUNSET_TICK = 12000L;
    private static final long NADIR_TICK = 18000L;
    private static final long TICKS_PER_DAY = 24000L;

    private final Map<CacheKey, DailySunEvents> cache = new ConcurrentHashMap<>();

    public SunCalculationResult calculate(GeoLocation location, Instant now) {
        return calculate(location, now, ZoneOffset.UTC);
    }

    public SunCalculationResult calculate(GeoLocation location, Instant now, ZoneId displayZone) {
        LocalDate utcDate = now.atOffset(ZoneOffset.UTC).toLocalDate();
        LocalDate displayDate = now.atZone(displayZone).toLocalDate();
        int moonPhase = calculateMoonPhase(now);

        DailySunEvents yesterday = getOrCompute(location, utcDate.minusDays(1), ZoneOffset.UTC);
        DailySunEvents today = getOrCompute(location, utcDate, ZoneOffset.UTC);
        DailySunEvents tomorrow = getOrCompute(location, utcDate.plusDays(1), ZoneOffset.UTC);
        DailySunEvents displayToday = displayZone.equals(ZoneOffset.UTC)
                ? today
                : getOrCompute(location, displayDate, displayZone);

        if (today.alwaysUp()) {
            return new SunCalculationResult(
                    NOON_TICK,
                    moonPhase,
                    PolarState.MIDNIGHT_SUN,
                    Optional.empty(),
                    Optional.ofNullable(displayToday.noon()),
                    Optional.empty(),
                    Optional.ofNullable(displayToday.nadir())
            );
        }

        if (today.alwaysDown()) {
            return new SunCalculationResult(
                    NADIR_TICK,
                    moonPhase,
                    PolarState.POLAR_NIGHT,
                    Optional.empty(),
                    Optional.ofNullable(displayToday.noon()),
                    Optional.empty(),
                    Optional.ofNullable(displayToday.nadir())
            );
        }

        List<SunAnchor> anchors = new ArrayList<>(12);
        addAnchors(anchors, yesterday);
        addAnchors(anchors, today);
        addAnchors(anchors, tomorrow);
        anchors.sort(Comparator.comparing(SunAnchor::instant));

        long dayTime = interpolateTick(anchors, now);
        return new SunCalculationResult(
                dayTime,
                moonPhase,
                PolarState.NORMAL,
                Optional.ofNullable(displayToday.sunrise()),
                Optional.ofNullable(displayToday.noon()),
                Optional.ofNullable(displayToday.sunset()),
                Optional.ofNullable(displayToday.nadir())
        );
    }

    public int calculateMoonPhase(Instant now) {
        double phaseDegrees = MoonIllumination.compute()
                .on(now)
                .execute()
                .getPhase();
        double normalized = ((phaseDegrees % 360.0) + 360.0) % 360.0;
        return (int) Math.floor(((normalized + 22.5) % 360.0) / 45.0) % 8;
    }

    public void clearCache() {
        cache.clear();
    }

    private DailySunEvents getOrCompute(GeoLocation location, LocalDate date, ZoneId zoneId) {
        if (cache.size() > 256) {
            cache.clear();
        }
        CacheKey key = new CacheKey(location, date, zoneId.getId());
        return cache.computeIfAbsent(key, k -> computeDailyEvents(k.location(), k.date(), zoneId));
    }

    private DailySunEvents computeDailyEvents(GeoLocation location, LocalDate date, ZoneId zoneId) {
        ZonedDateTime startOfDay = date.atStartOfDay(zoneId);
        SunTimes sunTimes = SunTimes.compute()
                .on(startOfDay)
                .at(location.latitude(), location.longitude())
                .elevation(location.elevation())
                .oneDay()
                .execute();

        return new DailySunEvents(
                sunTimes.isAlwaysUp(),
                sunTimes.isAlwaysDown(),
                toInstant(sunTimes.getRise()),
                toInstant(sunTimes.getNoon()),
                toInstant(sunTimes.getSet()),
                toInstant(sunTimes.getNadir())
        );
    }

    private static Instant toInstant(ZonedDateTime dateTime) {
        return dateTime == null ? null : dateTime.toInstant();
    }

    private static void addAnchors(List<SunAnchor> anchors, DailySunEvents events) {
        if (events.sunrise() != null) {
            anchors.add(new SunAnchor(events.sunrise(), SUNRISE_TICK));
        }
        if (events.noon() != null) {
            anchors.add(new SunAnchor(events.noon(), NOON_TICK));
        }
        if (events.sunset() != null) {
            anchors.add(new SunAnchor(events.sunset(), SUNSET_TICK));
        }
        if (events.nadir() != null) {
            anchors.add(new SunAnchor(events.nadir(), NADIR_TICK));
        }
    }

    private static long interpolateTick(List<SunAnchor> anchors, Instant now) {
        SunAnchor prev = null;
        SunAnchor next = null;

        for (SunAnchor anchor : anchors) {
            if (!anchor.instant().isAfter(now)) {
                prev = anchor;
            } else {
                next = anchor;
                break;
            }
        }

        if (prev == null && next != null) {
            return next.tick();
        }
        if (prev != null && next == null) {
            return prev.tick();
        }
        if (prev == null) {
            return NOON_TICK;
        }

        long spanMillis = Duration.between(prev.instant(), next.instant()).toMillis();
        if (spanMillis <= 0L) {
            return prev.tick();
        }

        long elapsedMillis = Duration.between(prev.instant(), now).toMillis();
        double progress = Math.clamp((double) elapsedMillis / (double) spanMillis, 0.0, 1.0);
        long tickDelta = Math.floorMod(next.tick() - prev.tick(), TICKS_PER_DAY);
        if (tickDelta == 0L) {
            tickDelta = TICKS_PER_DAY;
        }
        return Math.floorMod(prev.tick() + Math.round(tickDelta * progress), TICKS_PER_DAY);
    }

    private record CacheKey(GeoLocation location, LocalDate date, String zoneId) {
    }

    private record DailySunEvents(
            boolean alwaysUp,
            boolean alwaysDown,
            Instant sunrise,
            Instant noon,
            Instant sunset,
            Instant nadir
    ) {
    }

    private record SunAnchor(Instant instant, long tick) {
    }
}
