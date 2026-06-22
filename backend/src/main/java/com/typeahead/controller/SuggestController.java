package com.typeahead.controller;

import com.typeahead.model.SuggestResponse;
import com.typeahead.model.SuggestResponse.SuggestionItem;
import com.typeahead.service.CacheService;
import com.typeahead.service.CacheService.CacheLookupResult;
import com.typeahead.service.TrieService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/suggest")
public class SuggestController {

    private static final Logger log = LoggerFactory.getLogger(SuggestController.class);

    private final TrieService trieService;
    private final CacheService cacheService;

    public SuggestController(TrieService trieService, CacheService cacheService) {
        this.trieService  = trieService;
        this.cacheService = cacheService;
    }

    /**
     * GET /suggest?q=<prefix>
     * Returns up to 10 matching queries sorted by descending score.
     *
     * Flow:
     *  1. Normalize q (lowercase, trim).
     *  2. Hash q → cache node via consistent hashing.
     *  3. Check cache → HIT: return cached suggestions.
     *  4. MISS: query Trie → cache result → return.
     */
    @GetMapping
    public SuggestResponse suggest(@RequestParam(value = "q", defaultValue = "") String q) {
        long start = System.currentTimeMillis();
        String normalized = q.toLowerCase().trim();

        // 1. Cache lookup
        CacheLookupResult cacheResult = cacheService.get(normalized);

        List<SuggestionItem> suggestions;
        if (cacheResult.hit()) {
            suggestions = cacheResult.suggestions();
            log.debug("CACHE HIT  prefix='{}' node={}", normalized, cacheResult.cacheNode());
        } else {
            // 2. Trie lookup (O(|prefix|))
            suggestions = trieService.suggest(normalized);
            // 3. Cache the result
            if (!suggestions.isEmpty()) {
                cacheService.put(normalized, suggestions);
            }
            log.debug("CACHE MISS prefix='{}' node={} → {} suggestions",
                    normalized, cacheResult.cacheNode(), suggestions.size());
        }

        long latency = System.currentTimeMillis() - start;
        return new SuggestResponse(
                q,
                suggestions,
                cacheResult.hit(),
                cacheResult.cacheNode(),
                latency
        );
    }
}
