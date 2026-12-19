package com.airtribe.meditrack.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Singleton (lazy holder idiom): one shared generator for the whole application.
 *
 * <p>The class is not loaded until {@link #getInstance()} is first called. The JVM guarantees
 * that the holder is initialized only once, even with several threads, so no 'synchronized' is needed.
 * Each kind of entity ("doctor", "patient", ...) has its own counter, backed by an AtomicInteger
 * so that ids stay unique when several threads ask for one at the same time.
 */
public final class IdGenerator {

    private final Map<String, AtomicInteger> counters = new ConcurrentHashMap<>();

    private IdGenerator() {
    }

    private static final class Holder {
        private static final IdGenerator INSTANCE = new IdGenerator();
    }

    public static IdGenerator getInstance() {
        return Holder.INSTANCE;
    }

    /** Returns the next id for this kind, starting at 1. */
    public int nextId(String kind) {
        return counters.computeIfAbsent(kind, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /** After loading saved data, make sure new ids do not clash with loaded ones. */
    public void ensureAtLeast(String kind, int lastUsedId) {
        counters.computeIfAbsent(kind, k -> new AtomicInteger(0))
                .accumulateAndGet(lastUsedId, Math::max);
    }
}
