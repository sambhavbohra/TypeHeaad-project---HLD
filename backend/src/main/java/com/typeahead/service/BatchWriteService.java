package com.typeahead.service;

import com.typeahead.repository.QueryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Batch write service — buffers search count updates and flushes periodically.
 *
 * Design:
 *  - ConcurrentHashMap<query, AtomicLong delta> accumulates in-coming increments.
 *  - @Scheduled flush every N ms (default 5000ms):
 *      1. Drain the buffer (swap-out strategy for atomicity).
 *      2. Upsert each (query, delta) into H2.
 *      3. Re-insert updated queries into the Trie with new scores.
 *      4. Invalidate affected cache entries.
 *  - Logs "Buffered X unique queries → wrote Y to DB" to demonstrate batching.
 *
 * Trade-off: if JVM crashes before flush, up to `flushIntervalMs` of updates are lost.
 * This eventual consistency is acceptable for a search suggestion system.
 */
@Service
public class BatchWriteService {

    private static final Logger log = LoggerFactory.getLogger(BatchWriteService.class);

    @Value("${typeahead.batch.flush.interval.ms:5000}")
    private long flushIntervalMs;

    private final QueryRepository queryRepository;
    private final TrieService trieService;
    private final TrendingService trendingService;
    private final CacheService cacheService;

    // In-memory delta buffer: query → accumulated count delta
    private final ConcurrentHashMap<String, AtomicLong> buffer = new ConcurrentHashMap<>();

    // Metrics
    private final AtomicLong totalBuffered = new AtomicLong(0);
    private final AtomicLong totalWritten  = new AtomicLong(0);

    public BatchWriteService(QueryRepository queryRepository,
                             TrieService trieService,
                             TrendingService trendingService,
                             CacheService cacheService) {
        this.queryRepository = queryRepository;
        this.trieService     = trieService;
        this.trendingService = trendingService;
        this.cacheService    = cacheService;
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /** Buffer a search event (non-blocking, O(1)). */
    public void buffer(String query) {
        String key = query.toLowerCase().trim();
        buffer.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
        totalBuffered.incrementAndGet();
    }

    /** Current buffer size (for monitoring). */
    public int bufferSize() {
        return buffer.size();
    }

    public long getTotalBuffered() { return totalBuffered.get(); }
    public long getTotalWritten()  { return totalWritten.get();  }

    // ─── Scheduled flush ──────────────────────────────────────────────────────

    @Transactional
    @Scheduled(fixedDelayString = "${typeahead.batch.flush.interval.ms:5000}")
    public void flush() {
        if (buffer.isEmpty()) return;

        // Drain buffer atomically: snapshot and clear
        List<Map.Entry<String, AtomicLong>> snapshot = new ArrayList<>(buffer.entrySet());
        snapshot.forEach(e -> buffer.remove(e.getKey(), e.getValue()));

        if (snapshot.isEmpty()) return;

        log.info("BatchWriteService: Flushing {} buffered updates → writing {} unique queries to DB",
                snapshot.stream().mapToLong(e -> e.getValue().get()).sum(),
                snapshot.size());

        int written = 0;
        for (Map.Entry<String, AtomicLong> entry : snapshot) {
            String query = entry.getKey();
            long delta   = entry.getValue().get();
            try {
                // Upsert into H2
                com.typeahead.model.Query existing = queryRepository.findByQuery(query).orElse(null);
                long newTotal;
                if (existing != null) {
                    newTotal = existing.getTotalCount() + delta;
                    existing.setTotalCount(newTotal);
                    queryRepository.save(existing);
                } else {
                    newTotal = delta;
                    queryRepository.save(new com.typeahead.model.Query(query, delta));
                }

                // Update trending counts
                trendingService.setTotalCount(query, newTotal);

                // Re-insert into Trie with updated score
                double score = trendingService.computeScore(query);
                trieService.insert(query, newTotal, trendingService.recentCount(query), score);

                // Invalidate all prefix cache entries for this query
                invalidatePrefixes(query);

                written++;
            } catch (Exception e) {
                log.error("BatchWriteService: Failed to write query '{}': {}", query, e.getMessage());
            }
        }

        totalWritten.addAndGet(written);
        log.info("BatchWriteService: Done. Total buffered={}, total DB writes={}",
                totalBuffered.get(), totalWritten.get());
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private void invalidatePrefixes(String query) {
        String normalized = query.toLowerCase().trim();
        // Invalidate every prefix of this query from the cache
        for (int len = 1; len <= normalized.length(); len++) {
            cacheService.invalidate(normalized.substring(0, len));
        }
    }
}
