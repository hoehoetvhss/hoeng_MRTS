package com.hoeng.mrts.astronomy;

import java.time.Instant;
import java.util.Optional;

public record SunCalculationResult(
        long dayTime,
        int moonPhase,
        PolarState polarState,
        Optional<Instant> sunrise,
        Optional<Instant> noon,
        Optional<Instant> sunset,
        Optional<Instant> nadir
) {
    public static final long TICKS_PER_DAY = 24000L;

    public long computeFullTime(long currentFullTime, boolean syncMoonPhase) {
        long safeFullTime = Math.max(0L, currentFullTime);
        long currentDay = safeFullTime / TICKS_PER_DAY;
        if (!syncMoonPhase) {
            return currentDay * TICKS_PER_DAY + dayTime;
        }
        int currentPhase = (int) Math.floorMod(currentDay, 8L);
        int phaseDelta = Math.floorMod(moonPhase - currentPhase, 8);
        long adjustedDay = currentDay + phaseDelta;
        return adjustedDay * TICKS_PER_DAY + dayTime;
    }
}
