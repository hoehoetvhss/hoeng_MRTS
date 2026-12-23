package com.hoeng.mrts.astronomy;

import com.hoeng.mrts.config.GeoLocation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SunTimeCalculatorTest {
    private static final ZoneId SEOUL_ZONE = ZoneId.of("Asia/Seoul");
    private static final GeoLocation TROMSO = new GeoLocation(69.6492, 18.9553);

    @Test
    void seoulSummerSolsticeMatchesRealSunriseAndSunset() {
        SunTimeCalculator calculator = new SunTimeCalculator();
        Instant middaySeoul = ZonedDateTime.of(LocalDateTime.of(2026, 6, 21, 12, 0), SEOUL_ZONE).toInstant();

        SunCalculationResult result = calculator.calculate(GeoLocation.SEOUL_CITY_HALL, middaySeoul);

        assertEquals(PolarState.NORMAL, result.polarState());
        assertTrue(result.sunrise().isPresent());
        assertTrue(result.sunset().isPresent());

        ZonedDateTime sunrise = result.sunrise().get().atZone(SEOUL_ZONE);
        ZonedDateTime sunset = result.sunset().get().atZone(SEOUL_ZONE);

        assertEquals(5, sunrise.getHour());
        assertTrue(sunrise.getMinute() >= 8 && sunrise.getMinute() <= 14);
        assertEquals(19, sunset.getHour());
        assertTrue(sunset.getMinute() >= 54 && sunset.getMinute() <= 59);
    }

    @Test
    void seoulWinterSolsticeMatchesRealSunriseAndSunset() {
        SunTimeCalculator calculator = new SunTimeCalculator();
        Instant middaySeoul = ZonedDateTime.of(LocalDateTime.of(2026, 12, 21, 12, 0), SEOUL_ZONE).toInstant();

        SunCalculationResult result = calculator.calculate(GeoLocation.SEOUL_CITY_HALL, middaySeoul);

        assertEquals(PolarState.NORMAL, result.polarState());
        assertTrue(result.sunrise().isPresent());
        assertTrue(result.sunset().isPresent());

        ZonedDateTime sunrise = result.sunrise().get().atZone(SEOUL_ZONE);
        ZonedDateTime sunset = result.sunset().get().atZone(SEOUL_ZONE);

        assertEquals(7, sunrise.getHour());
        assertTrue(sunrise.getMinute() >= 40 && sunrise.getMinute() <= 47);
        assertEquals(17, sunset.getHour());
        assertTrue(sunset.getMinute() >= 15 && sunset.getMinute() <= 21);
    }

    @Test
    void anchorPointsMapToExactMinecraftTicks() {
        SunTimeCalculator calculator = new SunTimeCalculator();
        Instant reference = ZonedDateTime.of(LocalDateTime.of(2026, 3, 21, 12, 0), SEOUL_ZONE).toInstant();
        SunCalculationResult sample = calculator.calculate(GeoLocation.SEOUL_CITY_HALL, reference);

        assertTrue(sample.sunrise().isPresent());
        assertTrue(sample.noon().isPresent());
        assertTrue(sample.sunset().isPresent());
        assertTrue(sample.nadir().isPresent());

        assertEquals(0L, calculator.calculate(GeoLocation.SEOUL_CITY_HALL, sample.sunrise().get()).dayTime());
        assertEquals(6000L, calculator.calculate(GeoLocation.SEOUL_CITY_HALL, sample.noon().get()).dayTime());
        assertEquals(12000L, calculator.calculate(GeoLocation.SEOUL_CITY_HALL, sample.sunset().get()).dayTime());
        assertEquals(18000L, calculator.calculate(GeoLocation.SEOUL_CITY_HALL, sample.nadir().get()).dayTime());
    }

    @Test
    void ticksAdvanceMonotonicallyAcrossFullDayIncludingMidnightBoundary() {
        SunTimeCalculator calculator = new SunTimeCalculator();
        Instant start = Instant.parse("2026-06-21T00:00:00Z");
        long prevTick = calculator.calculate(GeoLocation.SEOUL_CITY_HALL, start).dayTime();

        for (int minute = 1; minute <= 1440; minute++) {
            Instant current = start.plusSeconds(minute * 60L);
            long currentTick = calculator.calculate(GeoLocation.SEOUL_CITY_HALL, current).dayTime();
            long forwardDelta = Math.floorMod(currentTick - prevTick, 24000L);
            assertTrue(forwardDelta >= 0L && forwardDelta <= 100L,
                    "Unexpected tick jump at minute " + minute + ": prev=" + prevTick + ", current=" + currentTick);
            prevTick = currentTick;
        }
    }

    @Test
    void polarRegionsHandleMidnightSunAndPolarNightSafely() {
        SunTimeCalculator calculator = new SunTimeCalculator();

        Instant summerPolar = Instant.parse("2026-06-21T12:00:00Z");
        SunCalculationResult midnightSun = calculator.calculate(TROMSO, summerPolar);
        assertEquals(PolarState.MIDNIGHT_SUN, midnightSun.polarState());
        assertEquals(6000L, midnightSun.dayTime());

        Instant winterPolar = Instant.parse("2026-12-21T12:00:00Z");
        SunCalculationResult polarNight = calculator.calculate(TROMSO, winterPolar);
        assertEquals(PolarState.POLAR_NIGHT, polarNight.polarState());
        assertEquals(18000L, polarNight.dayTime());
    }

    @Test
    void fullTimePreservesMoonPhaseWhenEnabled() {
        SunCalculationResult result = new SunCalculationResult(
                6000L,
                3,
                PolarState.NORMAL,
                java.util.Optional.empty(),
                java.util.Optional.empty(),
                java.util.Optional.empty(),
                java.util.Optional.empty()
        );

        long fullTimeWithMoon = result.computeFullTime(24000L * 10 + 500L, true);
        assertEquals(6000L, Math.floorMod(fullTimeWithMoon, 24000L));
        assertEquals(3L, Math.floorMod(fullTimeWithMoon / 24000L, 8L));

        long fullTimeWithoutMoon = result.computeFullTime(24000L * 10 + 500L, false);
        assertEquals(24000L * 10 + 6000L, fullTimeWithoutMoon);
    }

    @Test
    void invalidCoordinatesThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new GeoLocation(95.0, 126.9779));
        assertThrows(IllegalArgumentException.class, () -> new GeoLocation(-91.0, 126.9779));
        assertThrows(IllegalArgumentException.class, () -> new GeoLocation(37.5663, 181.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoLocation(37.5663, -181.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoLocation(Double.NaN, 126.9779));
    }
}
