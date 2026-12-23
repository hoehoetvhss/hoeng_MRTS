package com.hoeng.mrts.platform;

import java.util.Set;

public interface WorldTimeAdapter {
    Set<String> getLoadedWorldNames();

    long getFullTime(String worldName);

    void setFullTime(String worldName, long fullTime);

    void setDaylightCycle(String worldName, boolean enabled);
}
