package vn.edu.studygroup.server.service;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Bounded sliding-window limiter; call separately for LOGIN and REGISTER. */
public final class IpRateLimiter {
    private final Map<String, ArrayDeque<Long>> attempts = new HashMap<>();
    private final int limit;
    private final Clock clock;
    private static final long WINDOW = 60_000;
    public IpRateLimiter(int limit, Clock clock) {
        if (limit < 1) throw new IllegalArgumentException("Rate limit must be positive");
        this.limit = limit; this.clock = clock;
    }
    public synchronized boolean allow(String ip) {
        long cutoff = clock.millis() - WINDOW;
        attempts.values().forEach(queue -> { while (!queue.isEmpty() && queue.peekFirst() <= cutoff) queue.removeFirst(); });
        attempts.values().removeIf(ArrayDeque::isEmpty);
        if (!attempts.containsKey(ip) && attempts.size() >= 10_000) return false;
        ArrayDeque<Long> queue = attempts.computeIfAbsent(ip, ignored -> new ArrayDeque<>());
        if (queue.size() >= limit) return false;
        queue.addLast(clock.millis()); return true;
    }
}
