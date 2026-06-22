package com.typeahead.model;

import jakarta.persistence.*;

@Entity
@Table(name = "queries", indexes = {
    @Index(name = "idx_query", columnList = "query")
})
public class Query {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "query", nullable = false, unique = true, length = 512)
    private String query;

    @Column(name = "total_count", nullable = false)
    private long totalCount;

    public Query() {}

    public Query(String query, long totalCount) {
        this.query = query;
        this.totalCount = totalCount;
    }

    public Long getId() { return id; }
    public String getQuery() { return query; }
    public long getTotalCount() { return totalCount; }
    public void setTotalCount(long totalCount) { this.totalCount = totalCount; }
    public void setQuery(String query) { this.query = query; }
}

