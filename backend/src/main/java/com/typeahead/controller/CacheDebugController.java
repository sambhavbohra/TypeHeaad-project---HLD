package com.typeahead.controller;

import com.typeahead.service.CacheService;
import com.typeahead.service.CacheService.CacheLookupResult;
import com.typeahead.service.ConsistentHashingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/cache")
public class CacheDebugController {

    private static final Logger log = LoggerFactory.getLogger(CacheDebugController.class);

    private final CacheService cacheService;
    private final ConsistentHashingService hashingService;

    public CacheDebugController(CacheService cacheService,
                                ConsistentHashingService hashingService) {
        this.cacheService   = cacheService;
        this.hashingService = hashingService;
    }

    /**
     * GET /cache/debug?prefix=<string>
     * Returns:
     *  - Which cache node the prefix hashes to (consistent hashing)
     *  - Ring position (hash value)
     *  - Whether the prefix is currently a cache HIT or MISS
     *  - Per-node stats (hits, misses, hit rate)
     */
    @GetMapping("/debug")
    public Map<String, Object> debug(@RequestParam(defaultValue = "") String prefix) {
        String normalized = prefix.toLowerCase().trim();
        String node = hashingService.getNode(normalized.isEmpty() ? "_empty_" : normalized);
        long ringPos = hashingService.getRingPosition(normalized.isEmpty() ? "_empty_" : normalized);

        // Peek cache without recording a new stat
        CacheLookupResult result = cacheService.get(normalized);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("prefix",       prefix);
        response.put("cacheNode",    node);
        response.put("ringPosition", String.format("0x%08X", ringPos));
        response.put("hit",          result.hit());
        response.put("ttlRemainingMs", result.hit() ? result.ttlRemainingMs() : 0);
        response.put("nodeStats",    cacheService.getNodeStats(node));
        response.put("allStats",     cacheService.getAllStats());
        return response;
    }

    /**
     * GET /cache/stats
     * Aggregate hit/miss across all nodes.
     */
    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return cacheService.getAllStats();
    }
}
