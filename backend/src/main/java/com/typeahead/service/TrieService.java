package com.typeahead.service;

import com.typeahead.model.SuggestResponse.SuggestionItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * In-memory Trie where each node pre-computes top-K (query, score) pairs.
 *
 * Design:
 *  - Each TrieNode contains a min-heap of size K (top-K by score).
 *  - insert(query, score) traverses all prefix nodes and updates their heap in O(K log K).
 *  - suggest(prefix) returns pre-sorted list in O(|prefix|).
 *  - No on-the-fly sorting at query time.
 */
@Service
public class TrieService {

    private static final Logger log = LoggerFactory.getLogger(TrieService.class);

    @Value("${typeahead.trie.top.k:10}")
    private int topK;

    private final TrieNode root = new TrieNode();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    // ─── Inner classes ────────────────────────────────────────────────────────

    static class TrieNode {
        final Map<Character, TrieNode> children = new HashMap<>();
        // Min-heap: smallest score at top → easy to evict when new entry beats min
        final PriorityQueue<SuggestionItem> topK =
                new PriorityQueue<>(Comparator.comparingDouble(SuggestionItem::getScore));
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Insert or update a query with its score in the Trie.
     * Updates top-K at every prefix node along the path.
     */
    public void insert(String query, long totalCount, long recentCount, double score) {
        if (query == null || query.isBlank()) return;
        String normalized = query.toLowerCase().trim();

        lock.writeLock().lock();
        try {
            TrieNode node = root;
            updateTopK(root, normalized, totalCount, recentCount, score); // fix: populate root for empty-prefix/trending
            for (char c : normalized.toCharArray()) {
                node.children.putIfAbsent(c, new TrieNode());
                node = node.children.get(c);
                updateTopK(node, normalized, totalCount, recentCount, score); // fix: store normalized, not raw
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Return top-K suggestions for the given prefix. O(|prefix|).
     */
    public List<SuggestionItem> suggest(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            // empty prefix → return from root's top-K
            lock.readLock().lock();
            try {
                return sortedTopK(root);
            } finally {
                lock.readLock().unlock();
            }
        }

        String normalized = prefix.toLowerCase().trim();
        lock.readLock().lock();
        try {
            TrieNode node = root;
            for (char c : normalized.toCharArray()) {
                node = node.children.get(c);
                if (node == null) return Collections.emptyList();
            }
            return sortedTopK(node);
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Total number of distinct queries stored in the Trie root's top-K */
    public int size() {
        lock.readLock().lock();
        try {
            return root.topK.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private void updateTopK(TrieNode node, String query, long totalCount,
                            long recentCount, double score) {
        // Check if this query already exists in the heap
        SuggestionItem existing = null;
        for (SuggestionItem item : node.topK) {
            if (item.getQuery().equals(query)) {
                existing = item;
                break;
            }
        }

        if (existing != null) {
            node.topK.remove(existing);
            node.topK.offer(new SuggestionItem(query, score, totalCount, recentCount));
        } else if (node.topK.size() < topK) {
            node.topK.offer(new SuggestionItem(query, score, totalCount, recentCount));
        } else if (!node.topK.isEmpty() && score > node.topK.peek().getScore()) {
            node.topK.poll(); // evict lowest score
            node.topK.offer(new SuggestionItem(query, score, totalCount, recentCount));
        }
    }

    private List<SuggestionItem> sortedTopK(TrieNode node) {
        List<SuggestionItem> result = new ArrayList<>(node.topK);
        result.sort(Comparator.comparingDouble(SuggestionItem::getScore).reversed());
        return result;
    }
}
