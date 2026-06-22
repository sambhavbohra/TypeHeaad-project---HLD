package com.typeahead.service;

import com.typeahead.model.SuggestResponse.SuggestionItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Simulated distributed cache (replaces real Redis for local demo).
 *
 * Design:
 *  - Each physical node has its own ConcurrentHashMap<String, CacheEntry>.
 *  - Consistent hashing decides which node a prefix key routes to.
 *  - TTL-based expiry: lazily evicted on get().
 *  - Per-node hit/miss counters for observability.
 *
 * Swap-in note: Replace ConcurrentHashMap with Jedis/Lettuce pool
 * pointing to real Redis nodes to productionize.
 */
@Service
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    @Value("${typeahead.cache.ttl.seconds:300}")
    private long ttlSeconds;

    private final ConsistentHashingService hashingService;

    // Physical node name → its cache store
    private final Map<String, Map<String, CacheEntry>> nodeStores = new ConcurrentHashMap<>();

    // Per-node stats
    private final Map<String, AtomicLong> hitCounts  = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> missCounts = new ConcurrentHashMap<>();

    public CacheService(ConsistentHashingService hashingService) {
        this.hashingService = hashingService;
    }

    // ─── Inner classes ────────────────────────────────────────────────────────

    record CacheEntry(List<SuggestionItem> data, long expiresAt) {
        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    public record CacheLookupResult(
        List<SuggestionItem> suggestions,
        boolean hit,
        String cacheNode,
        long ttlRemainingMs
    ) {}

    // ─── Lifecycle ────────────────────────────────────────────────────────────

    public void initNodes(List<String> nodes) {
        for (String node : nodes) {
            nodeStores.put(node, new ConcurrentHashMap<>());
            hitCounts.put(node,  new AtomicLong(0));
            missCounts.put(node, new AtomicLong(0));
        }
        log.info("CacheService: Initialized {} cache nodes", nodes.size());
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /** Get suggestions from cache. Returns hit=false if absent or expired. */
    public CacheLookupResult get(String prefix) {
        String node = hashingService.getNode(prefix);
        Map<String, CacheEntry> store = nodeStores.computeIfAbsent(node,
                k -> new ConcurrentHashMap<>());

        CacheEntry entry = store.get(prefix.toLowerCase());

        if (entry != null && !entry.isExpired()) {
            hitCounts.computeIfAbsent(node, k -> new AtomicLong()).incrementAndGet();
            long remaining = entry.expiresAt() - System.currentTimeMillis();
            return new CacheLookupResult(entry.data(), true, node, remaining);
        }

        // Evict if expired
        if (entry != null) store.remove(prefix.toLowerCase());
        missCounts.computeIfAbsent(node, k -> new AtomicLong()).incrementAndGet();
        return new CacheLookupResult(null, false, node, 0);
    }

    /** Store suggestions in cache with TTL. */
    public void put(String prefix, List<SuggestionItem> suggestions) {
        String node = hashingService.getNode(prefix);
        Map<String, CacheEntry> store = nodeStores.computeIfAbsent(node,
                k -> new ConcurrentHashMap<>());
        long expiresAt = System.currentTimeMillis() + (ttlSeconds * 1000L);
        store.put(prefix.toLowerCase(), new CacheEntry(new ArrayList<>(suggestions), expiresAt));
    }

    /** Invalidate a prefix (call after batch flush changes scores). */
    public void invalidate(String prefix) {
        String node = hashingService.getNode(prefix);
        Map<String, CacheEntry> store = nodeStores.get(node);
        if (store != null) store.remove(prefix.toLowerCase());
    }

    /** Stats for a specific node. */
    public Map<String, Object> getNodeStats(String node) {
        long hits   = hitCounts.getOrDefault(node, new AtomicLong()).get();
        long misses = missCounts.getOrDefault(node, new AtomicLong()).get();
        long total  = hits + misses;
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("node", node);
        stats.put("hits", hits);
        stats.put("misses", misses);
        stats.put("total", total);
        stats.put("hitRate", total > 0 ? String.format("%.1f%%", 100.0 * hits / total) : "N/A");
        stats.put("cacheSize", nodeStores.getOrDefault(node, Map.of()).size());
        return stats;
    }

    /** Aggregate stats across all nodes. */
    public Map<String, Object> getAllStats() {
        long totalHits   = hitCounts.values().stream().mapToLong(AtomicLong::get).sum();
        long totalMisses = missCounts.values().stream().mapToLong(AtomicLong::get).sum();
        long total       = totalHits + totalMisses;
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalHits",   totalHits);
        stats.put("totalMisses", totalMisses);
        stats.put("hitRate",     total > 0 ? String.format("%.1f%%", 100.0 * totalHits / total) : "N/A");
        List<Map<String, Object>> nodeStats = new ArrayList<>();
        for (String node : nodeStores.keySet()) nodeStats.add(getNodeStats(node));
        stats.put("nodes", nodeStats);
        return stats;
    }
}
