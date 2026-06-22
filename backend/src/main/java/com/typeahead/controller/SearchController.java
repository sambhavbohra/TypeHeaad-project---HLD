package com.typeahead.controller;

import com.typeahead.service.BatchWriteService;
import com.typeahead.service.TrendingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/search")
public class SearchController {

    private static final Logger log = LoggerFactory.getLogger(SearchController.class);

    private final BatchWriteService batchWriteService;
    private final TrendingService   trendingService;

    public SearchController(BatchWriteService batchWriteService,
                            TrendingService trendingService) {
        this.batchWriteService = batchWriteService;
        this.trendingService   = trendingService;
    }

    /**
     * POST /search
     * Body: { "query": "..." }
     * Returns: { "message": "Searched" }
     *
     * Side effects:
     *  - Buffers count increment in BatchWriteService (flushed every 5s).
     *  - Records search event in TrendingService sliding window.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> search(@RequestBody Map<String, String> body) {
        String query = body.getOrDefault("query", "").trim();
        if (query.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "query must not be empty"));
        }

        // Buffer for batch write (non-blocking)
        batchWriteService.buffer(query);

        // Record in trending window
        trendingService.record(query);

        log.info("SearchController: Queued '{}' | buffer size={}", query,
                batchWriteService.bufferSize());

        return ResponseEntity.ok(Map.of(
                "message",       "Searched",
                "query",         query,
                "bufferSize",    batchWriteService.bufferSize(),
                "totalBuffered", batchWriteService.getTotalBuffered()
        ));
    }
}
