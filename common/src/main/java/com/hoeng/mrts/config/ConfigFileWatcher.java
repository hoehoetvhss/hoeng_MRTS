package com.hoeng.mrts.config;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class ConfigFileWatcher implements AutoCloseable {
    private static final long DEBOUNCE_MILLIS = 300L;
    private static final long SELF_SAVE_IGNORE_MILLIS = 1200L;

    private final Path targetFile;
    private final Runnable onFileChanged;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong ignoreUntilMillis = new AtomicLong(0L);
    private final ScheduledExecutorService debouncer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "hoeng-mrts-config-debounce");
        thread.setDaemon(true);
        return thread;
    });

    private WatchService watchService;
    private Thread watcherThread;
    private volatile ScheduledFuture<?> pendingReload;

    public ConfigFileWatcher(Path targetFile, Runnable onFileChanged) {
        this.targetFile = Objects.requireNonNull(targetFile, "targetFile must not be null").toAbsolutePath().normalize();
        this.onFileChanged = Objects.requireNonNull(onFileChanged, "onFileChanged must not be null");
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        Path parent = targetFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path dirToWatch = parent == null ? Path.of(".").toAbsolutePath().normalize() : parent;
        this.watchService = FileSystems.getDefault().newWatchService();
        dirToWatch.register(
                watchService,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_CREATE
        );

        this.watcherThread = new Thread(this::watchLoop, "hoeng-mrts-config-watcher");
        this.watcherThread.setDaemon(true);
        this.watcherThread.start();
    }

    public void markSelfSave() {
        ignoreUntilMillis.set(System.currentTimeMillis() + SELF_SAVE_IGNORE_MILLIS);
    }

    private void watchLoop() {
        Path expectedName = targetFile.getFileName();
        while (running.get()) {
            WatchKey key;
            try {
                key = watchService.take();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception ex) {
                break;
            }

            boolean matched = false;
            for (WatchEvent<?> event : key.pollEvents()) {
                if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                    continue;
                }
                Object context = event.context();
                if (context instanceof Path changedName && changedName.equals(expectedName)) {
                    matched = true;
                }
            }

            if (matched && System.currentTimeMillis() >= ignoreUntilMillis.get()) {
                scheduleReload();
            }

            if (!key.reset()) {
                break;
            }
        }
    }

    private void scheduleReload() {
        ScheduledFuture<?> previous = pendingReload;
        if (previous != null) {
            previous.cancel(false);
        }
        pendingReload = debouncer.schedule(() -> {
            if (running.get() && System.currentTimeMillis() >= ignoreUntilMillis.get() && Files.exists(targetFile)) {
                onFileChanged.run();
            }
        }, DEBOUNCE_MILLIS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        ScheduledFuture<?> pending = pendingReload;
        if (pending != null) {
            pending.cancel(false);
        }
        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException ignored) {
            }
        }
        if (watcherThread != null) {
            watcherThread.interrupt();
        }
        debouncer.shutdownNow();
    }
}
