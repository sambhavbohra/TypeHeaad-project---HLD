package com.typeahead.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Consistent Hashing ring with virtual nodes.
 *
 * Design:
 *  - Physical nodes placed on a 2^32 ring.
 *  - Each physical node gets `virtualNodes` replicas: hash("{node}:{i}") per replica.
 *  - getNode(key) → TreeMap.ceilingEntry(hash(key)) → O(log V) lookup.
 *  - This ensures minimal key remapping when a node is added or removed.
 *
 * Simulates 3 logical cache nodes (no real Redis required).
 */
@Service
public class ConsistentHashingService {

    private static final Logger log = LoggerFactory.getLogger(ConsistentHashingService.class);

    @Value("${typeahead.cache.virtual.nodes:150}")
    private int virtualNodes;

    private final List<String> physicalNodes = List.of(
            "cache-node-0", "cache-node-1", "cache-node-2"
    );

    // Sorted ring: ring position → physical node name
    private final TreeMap<Long, String> ring = new TreeMap<>();

    @PostConstruct
    public void buildRing() {
        for (String node : physicalNodes) {
            for (int i = 0; i < virtualNodes; i++) {
                long hash = md5Hash(node + ":" + i);
                ring.put(hash, node);
            }
        }
        log.info("ConsistentHashingService: Ring built with {} virtual nodes across {} physical nodes",
                virtualNodes * physicalNodes.size(), physicalNodes.size());
        logDistribution();
    }

    /**
     * Return the physical cache node responsible for the given key.
     * Finds the first node at or after hash(key) on the ring (wrap around).
     */
    public String getNode(String key) {
        if (ring.isEmpty()) throw new IllegalStateException("Hash ring is empty");
        long hash = md5Hash(key);
        Map.Entry<Long, String> entry = ring.ceilingEntry(hash);
        if (entry == null) entry = ring.firstEntry(); // wrap around
        return entry.getValue();
    }

    public List<String> getPhysicalNodes() {
        return physicalNodes;
    }

    /**
     * Returns ring position (hash) for a given key — used by debug API.
     */
    public long getRingPosition(String key) {
        return md5Hash(key);
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private long md5Hash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes());
            // Use first 8 bytes → Long, then mask to positive
            BigInteger bigInt = new BigInteger(1, Arrays.copyOf(digest, 8));
            return bigInt.longValue() & 0xFFFFFFFFL; // fit in [0, 2^32)
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 not available", e);
        }
    }

    private void logDistribution() {
        Map<String, Integer> counts = new HashMap<>();
        for (String node : physicalNodes) counts.put(node, 0);
        ring.values().forEach(n -> counts.merge(n, 1, Integer::sum));
        counts.forEach((node, count) -> {
            double pct = 100.0 * count / ring.size();
            log.info("  {} -> {} virtual nodes ({}%)", node, count, String.format("%.1f", pct));
        });
    }
}
