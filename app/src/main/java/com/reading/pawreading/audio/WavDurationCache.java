package com.reading.pawreading.audio;

import android.content.Context;

import java.io.InputStream;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Потокобезпечний кеш тривалостей WAV-файлів (Рівень 2):
 * виконує читання 44-байтних RIFF-заголовків у фоновому демон-потоці,
 * не блокуючи Main Thread під час {@link SoundManager#preload(int...)}.
 */
final class WavDurationCache {

    static final long FALLBACK_DURATION_MS = 600L;
    private static final long MIN_DURATION_MS = 160L;

    private final Context appContext;
    private final ConcurrentHashMap<Integer, Long> durations = new ConcurrentHashMap<>();
    private final Set<Integer> inFlight = ConcurrentHashMap.newKeySet();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "paw-wav-header");
        thread.setDaemon(true);
        return thread;
    });

    WavDurationCache(Context appContext) {
        this.appContext = appContext.getApplicationContext();
    }

    void preloadAsync(int rawResId) {
        if (rawResId == 0 || durations.containsKey(rawResId) || !inFlight.add(rawResId)) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    durations.putIfAbsent(rawResId, readWavDurationMs(rawResId));
                } finally {
                    inFlight.remove(rawResId);
                }
            });
        } catch (RuntimeException ignored) {
            inFlight.remove(rawResId);
        }
    }

    long getDurationMs(int rawResId) {
        if (rawResId == 0) {
            return 0L;
        }
        Long cached = durations.get(rawResId);
        if (cached != null) {
            return cached;
        }
        long measured = readWavDurationMs(rawResId);
        Long existing = durations.putIfAbsent(rawResId, measured);
        return existing != null ? existing : measured;
    }

    boolean isCached(int rawResId) {
        return durations.containsKey(rawResId);
    }

    boolean awaitPendingForTesting(long timeoutMs) {
        try {
            Future<?> barrier = executor.submit(() -> {});
            barrier.get(timeoutMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    void shutdown() {
        executor.shutdownNow();
    }

    private long readWavDurationMs(int rawResId) {
        try (InputStream is = appContext.getResources().openRawResource(rawResId)) {
            byte[] header = new byte[44];
            int read = 0;
            while (read < 44) {
                int n = is.read(header, read, 44 - read);
                if (n <= 0) break;
                read += n;
            }
            if (read >= 44
                    && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F') {
                long byteRate = ((header[28] & 0xFFL))
                        | ((header[29] & 0xFFL) << 8)
                        | ((header[30] & 0xFFL) << 16)
                        | ((header[31] & 0xFFL) << 24);
                long dataSize = ((header[40] & 0xFFL))
                        | ((header[41] & 0xFFL) << 8)
                        | ((header[42] & 0xFFL) << 16)
                        | ((header[43] & 0xFFL) << 24);
                if (byteRate > 0 && dataSize > 0) {
                    return Math.max(MIN_DURATION_MS, (dataSize * 1000L) / byteRate);
                }
            }
        } catch (Exception ignored) {
        }
        return FALLBACK_DURATION_MS;
    }
}
