package com.typeahead.controller;

import com.typeahead.model.SuggestResponse;
import com.typeahead.service.BatchWriteService;
import com.typeahead.service.CacheService;
import com.typeahead.service.TrieService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/trending")
public class TrendingController {

    private static final Logger log = LoggerFactory.getLogger(TrendingController.class);

    private final TrieService trieService;
    private final CacheService cacheService;
    private final BatchWriteService batchWriteService;

    public TrendingController(TrieService trieService, CacheService cacheService,
                              BatchWriteService batchWriteService) {
        this.trieService       = trieService;
        this.cacheService      = cacheService;
        this.batchWriteService = batchWriteService;
    }

    /**
     * GET /trending
     * Returns global top-10 queries (empty prefix lookup in Trie).
     * Also returns system metrics.
     */
    @GetMapping
    public Map<String, Object> trending() {
        var suggestions = trieService.suggest("");
        return Map.of(
                "trending",      suggestions,
                "totalBuffered", batchWriteService.getTotalBuffered(),
                "totalWritten",  batchWriteService.getTotalWritten(),
                "cacheStats",    cacheService.getAllStats()
        );
    }
}
