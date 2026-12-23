package com.hoeng.mrts.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ConfigFileWatcherTest {
    @Test
    void detectsExternalFileModificationAutomatically(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("config.yml");
        Files.writeString(configFile, "enabled: true\n", StandardCharsets.UTF_8);

        CountDownLatch latch = new CountDownLatch(1);
        try (ConfigFileWatcher watcher = new ConfigFileWatcher(configFile, latch::countDown)) {
            watcher.start();
            Thread.sleep(150L);
            Files.writeString(configFile, "enabled: false\n", StandardCharsets.UTF_8);
            assertTrue(latch.await(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void ignoresSelfSaveEvents(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("hoeng_mrts.json");
        Files.writeString(configFile, "{\"enabled\":true}", StandardCharsets.UTF_8);

        AtomicInteger triggers = new AtomicInteger(0);
        try (ConfigFileWatcher watcher = new ConfigFileWatcher(configFile, triggers::incrementAndGet)) {
            watcher.start();
            Thread.sleep(150L);
            watcher.markSelfSave();
            Files.writeString(configFile, "{\"enabled\":false}", StandardCharsets.UTF_8);
            Thread.sleep(600L);
            assertEquals(0, triggers.get());
        }
    }

    @Test
    void validatesTimezoneIdentifiers() {
        assertTrue(MrtsConfig.isValidTimezone("Asia/Seoul"));
        assertTrue(MrtsConfig.isValidTimezone("UTC"));
        assertTrue(MrtsConfig.isValidTimezone("system"));
        assertFalse(MrtsConfig.isValidTimezone("Invalid/Timezone_XYZ"));
        assertFalse(MrtsConfig.isValidTimezone(""));
    }
}
