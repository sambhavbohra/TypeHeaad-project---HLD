package com.typeahead.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Trending query tracker using a sliding time-window.
 *
 * Design:
 *  - Events stored in a ConcurrentLinkedDeque<SearchEvent> ordered by timestamp.
 *  - recent_count(query) = number of events in last `windowMinutes`.
 *  - score = α * total_count + β * recent_count
 *  - Periodic cleanup removes events older than the window.
 *  - Anti-spike: β is bounded so recent activity can't dominate by more than 5×.
 */
@Service
public class TrendingService {

    private static final Logger log = LoggerFactory.getLogger(TrendingService.class);

    @Value("${typeahead.trending.window.minutes:60}")
    private long windowMinutes;

    @Value("${typeahead.trending.alpha:1.0}")
    private double alpha;

    @Value("${typeahead.trending.beta:5.0}")
    private double beta;

    // All-time counts (from Trie/DB sync)
    private final Map<String, AtomicLong> totalCounts = new ConcurrentHashMap<>();

    // Sliding window events
    private final Deque<SearchEvent> recentEvents = new ConcurrentLinkedDeque<>();

    // ─── Inner class ──────────────────────────────────────────────────────────

    record SearchEvent(String query, long timestamp) {}

    // ─── Public API ───────────────────────────────────────────────────────────

    /** Record a search event (called on every POST /search). */
    public void record(String query) {
        recentEvents.addLast(new SearchEvent(query.toLowerCase().trim(),
                System.currentTimeMillis()));
    }

    /** Update all-time count for a query (called after batch flush). */
    public void setTotalCount(String query, long count) {
        totalCounts.put(query.toLowerCase().trim(), new AtomicLong(count));
    }

    /** Compute composite score: α*total + β*recent */
    public double computeScore(String query) {
        String key = query.toLowerCase().trim();
        long total  = totalCounts.getOrDefault(key, new AtomicLong(0)).get();
        long recent = recentCount(key);
        return alpha * total + beta * recent;
    }

    /** How many times was this query searched in the recent window? */
    public long recentCount(String query) {
        String key = query.toLowerCase().trim();
        long cutoff = System.currentTimeMillis() - windowMinutes * 60_000L;
        return recentEvents.stream()
                .filter(e -> e.timestamp() >= cutoff && e.query().equals(key))
                .count();
    }

    public long getTotalCount(String query) {
        return totalCounts.getOrDefault(query.toLowerCase().trim(), new AtomicLong(0)).get();
    }

    /** Cleanup events older than the window (runs every 5 minutes). */
    @Scheduled(fixedDelay = 300_000)
    public void cleanupOldEvents() {
        long cutoff = System.currentTimeMillis() - windowMinutes * 60_000L;
        int removed = 0;
        while (!recentEvents.isEmpty() && recentEvents.peekFirst().timestamp() < cutoff) {
            recentEvents.pollFirst();
            removed++;
        }
        if (removed > 0) {
            log.info("TrendingService: Cleaned {} expired events from sliding window", removed);
        }
    }
}
