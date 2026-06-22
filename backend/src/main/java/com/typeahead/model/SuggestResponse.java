package com.typeahead.model;

import java.util.List;

public class SuggestResponse {
    private String prefix;
    private List<SuggestionItem> suggestions;
    private boolean cacheHit;
    private String cacheNode;
    private long latencyMs;

    public SuggestResponse() {}

    public SuggestResponse(String prefix, List<SuggestionItem> suggestions,
                           boolean cacheHit, String cacheNode, long latencyMs) {
        this.prefix      = prefix;
        this.suggestions = suggestions;
        this.cacheHit    = cacheHit;
        this.cacheNode   = cacheNode;
        this.latencyMs   = latencyMs;
    }

    public String getPrefix()                    { return prefix; }
    public List<SuggestionItem> getSuggestions() { return suggestions; }
    public boolean isCacheHit()                  { return cacheHit; }
    public String getCacheNode()                 { return cacheNode; }
    public long getLatencyMs()                   { return latencyMs; }

    // ─── Nested SuggestionItem ────────────────────────────────────────────────

    public static class SuggestionItem {
        private String query;
        private double score;
        private long totalCount;
        private long recentCount;

        public SuggestionItem() {}

        public SuggestionItem(String query, double score, long totalCount, long recentCount) {
            this.query       = query;
            this.score       = score;
            this.totalCount  = totalCount;
            this.recentCount = recentCount;
        }

        public String getQuery()      { return query; }
        public double getScore()      { return score; }
        public long getTotalCount()   { return totalCount; }
        public long getRecentCount()  { return recentCount; }

        public void setQuery(String query)        { this.query = query; }
        public void setScore(double score)        { this.score = score; }
        public void setTotalCount(long c)         { this.totalCount = c; }
        public void setRecentCount(long c)        { this.recentCount = c; }
    }
}
