# QuerySearch — Search Typeahead System

> **High-Level Design Assignment** | Spring Boot · React · Trie · Consistent Hashing · Trending

---

## Screenshots

### Home — Search Interface
![Home](screenshots/01-home.png)

### Typeahead Suggestions (prefix "199")
![Suggestions](screenshots/02-suggestions.png)

### Cache Debug Panel — Consistent Hash Routing
![Cache Debug](screenshots/03-cache-debug.png)

### Cache HIT on Repeat Search
![Cache Hit](screenshots/04-cache-hit.png)

### Recent Searches After Submission
![Recent Searches](screenshots/05-recent-searches.png)

---

## Quick Start

### Prerequisites
| Tool | Version | Check |
|---|---|---|
| Java | 17+ | `java -version` |
| Maven | 3.9+ | `mvn -version` |
| Node | 18+ | `node -version` |
| npm  | 9+  | `npm -version`  |

### 1 · Run the Backend

```bash
cd backend
mvn spring-boot:run
```

Backend starts at **http://localhost:8080**.  
On startup the system:
- Loads 100,000 queries from `queries.csv` (falls back to synthetic generation if absent)
- Normalises all queries to lowercase and inserts into H2 in-memory database
- Builds the in-memory Trie with top-K at every node, including the root (enables global trending)
- Initialises the consistent hash ring with 3 nodes × 150 virtual nodes

### 2 · Run the Frontend

```bash
# Open a new terminal
cd frontend
npm install
npm run dev
```

Frontend starts at **http://localhost:5173** (Vite proxies API calls to `:8080`).

---

## API Reference

| Method | Endpoint | Params | Description |
|---|---|---|---|
| `GET` | `/suggest` | `q=<prefix>` | Returns ≤10 matching suggestions sorted by score |
| `POST` | `/search` | body: `{"query":"..."}` | Submits a search; buffers count update |
| `GET` | `/trending` | — | Global top-10 queries + system metrics |
| `GET` | `/cache/debug` | `prefix=<string>` | Cache node, ring position, hit/miss, stats |
| `GET` | `/cache/stats` | — | Aggregate cache hit rate across all nodes |
| `GET` | `/h2-console` | — | H2 in-browser SQL console |

### Sample Responses

**GET /suggest?q=app**
```json
{
  "prefix": "app",
  "suggestions": [
    { "query": "apple", "score": 4820000.0, "totalCount": 4820000, "recentCount": 0 },
    { "query": "apple pie recipe", "score": 312000.0, "totalCount": 312000, "recentCount": 0 }
  ],
  "cacheHit": false,
  "cacheNode": "cache-node-1",
  "latencyMs": 3
}
```

**POST /search**
```json
// Request
{ "query": "apple pie recipe" }

// Response
{ "message": "Searched", "query": "apple pie recipe", "bufferSize": 1, "totalBuffered": 1 }
```

**GET /cache/debug?prefix=app**
```json
{
  "prefix": "app",
  "cacheNode": "cache-node-1",
  "ringPosition": "0x8F3A1C22",
  "hit": true,
  "ttlRemainingMs": 287430,
  "nodeStats": { "hits": 4, "misses": 1, "hitRate": "80.0%", "cacheSize": 12 }
}
```

---

## Architecture Overview

```
Browser (React + Tailwind)
        │  debounced input (150ms)
        ▼
┌─────────────────────────────────┐
│      Spring Boot Backend        │
│  ┌──────────┐  ┌─────────────┐ │
│  │ /suggest │  │  /search    │ │
│  └────┬─────┘  └──────┬──────┘ │
│       │               │        │
│  ConsistentHashRing   │Buffer  │
│  (MD5 + TreeMap)      ▼        │
│       │         BatchWriteService│
│       ▼         (flush every 5s)│
│  CacheService                  │
│  (3 simulated nodes, TTL=300s) │
│       │ miss                   │
│       ▼                        │
│  TrieService                   │
│  (top-K min-heap at each node) │
│       │                        │
│  TrendingService               │
│  (α·total + β·recent score)    │
│       │                        │
│  H2 In-Memory DB               │
└─────────────────────────────────┘
```

---

## Project Structure

```
Assignment - HLD/
├── backend/
│   └── src/main/java/com/typeahead/
│       ├── TypeaheadApplication.java
│       ├── config/AppConfig.java           ← CORS
│       ├── controller/
│       │   ├── SuggestController.java      ← GET /suggest
│       │   ├── SearchController.java       ← POST /search
│       │   ├── TrendingController.java     ← GET /trending
│       │   └── CacheDebugController.java   ← GET /cache/debug
│       ├── service/
│       │   ├── TrieService.java            ← In-memory Trie
│       │   ├── ConsistentHashingService.java
│       │   ├── CacheService.java           ← Simulated Redis
│       │   ├── TrendingService.java        ← Sliding window
│       │   └── BatchWriteService.java      ← Flush every 5s
│       ├── model/
│       │   ├── Query.java                  ← JPA entity
│       │   └── SuggestResponse.java        ← Response DTO
│       ├── repository/QueryRepository.java
│       └── data/DataLoader.java            ← CSV / synthetic loader
├── frontend/
│   └── src/
│       ├── App.jsx
│       ├── components/
│       │   ├── SearchBox.jsx
│       │   ├── SuggestionDropdown.jsx
│       │   ├── TrendingPanel.jsx
│       │   └── CacheDebugPanel.jsx
│       ├── hooks/useDebounce.js
│       └── api/typeahead.js
├── README.md          ← This file
├── design.md          ← HLD + diagrams
├── ARCHITECTURE.md    ← Design decisions + trade-offs
└── INTEGRATION_GUIDE.md ← Step-by-step run guide
```

---

## Dataset

The system ships with `backend/src/main/resources/queries.csv` — **100,000 real Wikipedia article titles** sourced from the official [Wikimedia dumps](https://dumps.wikimedia.org/enwiki/latest/) (`enwiki-latest-all-titles-in-ns0.gz`). Wikipedia article titles represent genuine human search intent across sports, history, science, geography, entertainment, and more.

Search counts follow a Zipf distribution (rank 1 → 5,000,000, tapering to ~50), matching the natural power-law shape of real-world query frequency.

On startup, `DataLoader` loads the CSV directly — no supplementation needed since the dataset already reaches 100K entries. The Trie is built with full prefix coverage.

To use your own dataset, replace `queries.csv` with any CSV following the `query,count` format:

```csv
query,count
iphone 15 pro,4820000
chatgpt api,3200000
```

**Source:** [Wikimedia Database Dumps](https://dumps.wikimedia.org/enwiki/latest/) — `enwiki-latest-all-titles-in-ns0.gz` (public domain, freely reusable).

---

## Configuration

Edit `backend/src/main/resources/application.properties`:

```properties
server.port=8080
typeahead.cache.ttl.seconds=300        # Cache entry TTL
typeahead.cache.virtual.nodes=150      # Virtual nodes per cache node
typeahead.batch.flush.interval.ms=5000 # Batch write flush interval
typeahead.trending.window.minutes=60   # Recency window
typeahead.trending.alpha=1.0           # Weight for all-time count
typeahead.trending.beta=5.0            # Weight for recent count
typeahead.trie.top.k=10                # Suggestions per prefix
```
