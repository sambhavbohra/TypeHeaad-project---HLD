package com.typeahead.data;

import com.typeahead.model.Query;
import com.typeahead.repository.QueryRepository;
import com.typeahead.service.CacheService;
import com.typeahead.service.ConsistentHashingService;
import com.typeahead.service.TrendingService;
import com.typeahead.service.TrieService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Loads query data into H2 and builds the in-memory Trie on startup.
 */
@Component
public class DataLoader {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    @Autowired private QueryRepository queryRepository;
    @Autowired private TrieService trieService;
    @Autowired private TrendingService trendingService;
    @Autowired private CacheService cacheService;
    @Autowired private ConsistentHashingService hashingService;

    private static final String[] TOPICS = {
        "how to", "best", "what is", "where is", "when did", "why does", "who is",
        "apple", "google", "amazon", "python", "java", "spring boot", "react",
        "weather", "news", "sports", "movies", "restaurants near", "hotels in",
        "recipe for", "difference between", "how does", "top 10", "review of",
        "buy", "cheap", "free", "download", "install", "tutorial", "course",
        "laptop", "phone", "iphone", "android", "mac", "windows", "linux",
        "coffee", "pizza", "burger", "sushi", "thai food", "italian food",
        "covid", "vaccine", "health tips", "workout", "diet plan", "yoga",
        "bitcoin", "ethereum", "stock market", "investment", "mutual fund",
        "cricket", "football", "tennis", "formula 1", "olympics", "world cup",
        "netflix", "amazon prime", "hotstar", "youtube", "spotify", "music",
        "flight ticket", "train ticket", "bus ticket", "hotel booking", "visa",
        "programming", "machine learning", "artificial intelligence", "data science",
        "web development", "mobile app", "cloud computing", "devops", "kubernetes"
    };

    private static final String[] SUFFIXES = {
        " tutorial", " for beginners", " 2024", " 2025", " review",
        " price", " near me", " online", " free", " download",
        " course", " guide", " tips", " tricks", " explained",
        " vs", " comparison", " alternatives", " example", " interview questions",
        " certification", " salary", " jobs", " projects", " tools",
        " best practices", " cheat sheet", " documentation", " github", ""
    };

    @PostConstruct
    public void load() {
        log.info("DataLoader: Starting data load...");
        long startMs = System.currentTimeMillis();

        cacheService.initNodes(hashingService.getPhysicalNodes());

        List<Query> queries;
        try {
            queries = loadFromCsv();
            log.info("DataLoader: Loaded {} queries from queries.csv", queries.size());
            if (queries.size() < 100_000) {
                int needed = 100_000 - queries.size();
                log.info("DataLoader: CSV has {} real entries — supplementing with {} synthetic queries to reach 100K",
                        queries.size(), needed);
                queries.addAll(generateSynthetic(needed));
            }
        } catch (Exception e) {
            log.warn("DataLoader: queries.csv not found — generating synthetic dataset");
            queries = generateSynthetic(100_000);
            log.info("DataLoader: Generated {} synthetic queries", queries.size());
        }

        log.info("DataLoader: Inserting into H2 (batch size 500)...");

        // Deduplicate: keep highest count per query string
        java.util.Map<String, Query> deduped = new java.util.LinkedHashMap<>();
        for (Query q : queries) {
            deduped.merge(q.getQuery().toLowerCase().trim(), q, (existing, newQ) ->
                new Query(existing.getQuery(), Math.max(existing.getTotalCount(), newQ.getTotalCount())));
        }
        List<Query> uniqueQueries = new ArrayList<>(deduped.values());
        log.info("DataLoader: {} unique queries after dedup (was {})", uniqueQueries.size(), queries.size());

        List<Query> batch = new ArrayList<>();
        int inserted = 0;
        for (Query q : uniqueQueries) {
            batch.add(q);
            if (batch.size() == 500) {
                queryRepository.saveAll(batch);
                inserted += batch.size();
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            queryRepository.saveAll(batch);
            inserted += batch.size();
        }
        log.info("DataLoader: Inserted {} queries into H2", inserted);

        log.info("DataLoader: Building Trie...");
        int triePop = 0;
        for (Query q : uniqueQueries) {
            trendingService.setTotalCount(q.getQuery(), q.getTotalCount());
            double score = q.getTotalCount();
            trieService.insert(q.getQuery(), q.getTotalCount(), 0, score);
            triePop++;
        }


        long elapsed = System.currentTimeMillis() - startMs;
        log.info("DataLoader: Done. Trie populated with {} queries in {}ms", triePop, elapsed);
    }

    private List<Query> loadFromCsv() throws Exception {
        ClassPathResource resource = new ClassPathResource("queries.csv");
        List<Query> queries = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream()))) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) { firstLine = false; continue; }
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split(",", 2);
                if (parts.length < 2) continue;
                String query = parts[0].trim().replace("\"", "").toLowerCase();
                long count;
                try {
                    count = Long.parseLong(parts[1].trim().replace("\"", ""));
                } catch (NumberFormatException ex) {
                    count = 1;
                }
                if (!query.isEmpty()) queries.add(new Query(query, count));
            }
        }
        if (queries.isEmpty()) throw new RuntimeException("Empty CSV");
        return queries;
    }

    private List<Query> generateSynthetic(int target) {
        List<Query> queries = new ArrayList<>(target);
        Random rng = new Random(42);

        // Base phrase components
        String[] actions = {
            "how to", "best", "what is", "where is", "when did", "why does", "who is",
            "buy cheap", "find best", "review of", "download", "install", "learn",
            "difference between", "top rated", "free online", "near me", "2024 guide",
            "beginner guide", "advanced tutorial", "compare", "alternative to"
        };
        String[] objects = {
            "python", "java", "javascript", "react", "spring boot", "nodejs",
            "machine learning", "deep learning", "data science", "cloud computing",
            "iphone", "android", "macbook", "windows laptop", "gaming pc",
            "coffee maker", "air fryer", "standing desk", "mechanical keyboard",
            "netflix show", "amazon prime", "spotify playlist", "youtube video",
            "pizza recipe", "pasta recipe", "sushi recipe", "vegan meal",
            "workout plan", "yoga routine", "diet plan", "weight loss",
            "bitcoin", "ethereum", "nft", "stock market", "mutual fund",
            "cricket score", "football match", "tennis tournament", "f1 race",
            "flight ticket", "hotel booking", "visa application", "travel insurance",
            "web development", "mobile app", "devops", "kubernetes", "docker",
            "sql query", "mongodb", "redis cache", "elasticsearch", "kafka",
            "chatgpt", "openai api", "gemini ai", "copilot", "stable diffusion"
        };
        String[] modifiers = {
            "", " tutorial", " for beginners", " 2024", " 2025", " review",
            " free", " online", " course", " guide", " tips", " tricks",
            " vs", " alternatives", " example", " interview questions",
            " salary", " jobs", " certification", " tools", " best practices",
            " price", " near me", " download", " install", " setup"
        };

        // Generate combinations
        Set<String> seen = new java.util.HashSet<>();
        int attempts = 0;
        while (queries.size() < target && attempts < target * 20) {
            attempts++;
            String action = actions[rng.nextInt(actions.length)];
            String object = objects[rng.nextInt(objects.length)];
            String modifier = modifiers[rng.nextInt(modifiers.length)];

            // Add variation: sometimes include a number (year, version, rank)
            String variation = "";
            if (rng.nextInt(5) == 0) variation = " " + (2015 + rng.nextInt(11)); // year
            if (rng.nextInt(8) == 0) variation = " v" + (rng.nextInt(5) + 1) + "." + rng.nextInt(10);

            String query = (action + " " + object + modifier + variation).trim();
            if (seen.add(query)) {
                long count = (long) (1000 + rng.nextInt(4_999_000)); // 1K to 5M
                queries.add(new Query(query, count));
            }
        }

        // Fill remaining with unique single terms + number suffix
        String[] singleTerms = {
            "leetcode", "hackerrank", "stackoverflow", "github", "gitlab",
            "coursera", "udemy", "edx", "pluralsight", "linkedinlearning",
            "wikipedia", "reddit", "quora", "medium", "hashnode",
            "instagram", "twitter", "facebook", "tiktok", "snapchat",
            "walmart", "target", "bestbuy", "amazon", "ebay"
        };
        int seq = 1;
        while (queries.size() < target) {
            String base = singleTerms[rng.nextInt(singleTerms.length)];
            String q = base + " " + seq++;
            if (seen.add(q)) {
                queries.add(new Query(q, rng.nextInt(100_000) + 1));
            }
        }

        return queries;
    }
}
