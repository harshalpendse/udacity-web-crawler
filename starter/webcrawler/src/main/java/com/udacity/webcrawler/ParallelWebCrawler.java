package com.udacity.webcrawler;

import com.udacity.webcrawler.json.CrawlResult;
import com.udacity.webcrawler.parser.PageParser;
import com.udacity.webcrawler.parser.PageParserFactory;

import javax.inject.Inject;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class ParallelWebCrawler implements WebCrawler {

    private final Clock clock;
    private final Duration timeout;
    private final int popularWordCount;
    private final ForkJoinPool pool;
    private final PageParserFactory parserFactory;
    private final List<Pattern> ignoredUrls;
    private final int maxDepth;

    @Inject
    ParallelWebCrawler(
            Clock clock,
            @Timeout Duration timeout,
            @PopularWordCount int popularWordCount,
            @TargetParallelism int threadCount,
            PageParserFactory parserFactory,
            @IgnoredUrls List<Pattern> ignoredUrls,
            @MaxDepth int maxDepth) {
        this.clock = clock;
        this.timeout = timeout;
        this.popularWordCount = popularWordCount;
        this.pool = new ForkJoinPool(Math.min(threadCount, getMaxParallelism()));
        this.parserFactory = parserFactory;
        this.ignoredUrls = ignoredUrls;
        this.maxDepth = maxDepth;
    }

    @Override
    public CrawlResult crawl(List<String> startingUrls) {
        Instant deadline = clock.instant().plus(timeout);
        ConcurrentHashMap<String, Integer> counts = new ConcurrentHashMap<>();
        Set<String> visitedUrls = new ConcurrentSkipListSet<>();

        for (String url : startingUrls) {
            pool.invoke(new CrawlTask(url, deadline, maxDepth, counts, visitedUrls));
        }

        if (counts.isEmpty()) {
            return new CrawlResult.Builder()
                    .setWordCounts(counts)
                    .setUrlsVisited(visitedUrls.size())
                    .build();
        }

        return new CrawlResult.Builder()
                .setWordCounts(WordCounts.sort(counts, popularWordCount))
                .setUrlsVisited(visitedUrls.size())
                .build();
    }

    @Override
    public int getMaxParallelism() {
        return Runtime.getRuntime().availableProcessors();
    }

    private class CrawlTask extends RecursiveAction {
        private final String url;
        private final Instant deadline;
        private final int maxDepth;
        private final ConcurrentHashMap<String, Integer> counts;
        private final Set<String> visitedUrls;

        public CrawlTask(
                String url,
                Instant deadline,
                int maxDepth,
                ConcurrentHashMap<String, Integer> counts,
                Set<String> visitedUrls) {
            this.url = url;
            this.deadline = deadline;
            this.maxDepth = maxDepth;
            this.counts = counts;
            this.visitedUrls = visitedUrls;
        }

        @Override
        protected void compute() {
            if (maxDepth == 0 || clock.instant().isAfter(deadline)) {
                return;
            }
            for (Pattern pattern : ignoredUrls) {
                if (pattern.matcher(url).matches()) {
                    return;
                }
            }
            if (!visitedUrls.add(url)) {
                return;
            }

            try {
                PageParser.Result result = parserFactory.get(url).parse();
                for (Map.Entry<String, Integer> e : result.getWordCounts().entrySet()) {
                    counts.compute(e.getKey(), (k, v) -> (v == null) ? e.getValue() : v + e.getValue());
                }

                List<CrawlTask> subtasks = new ArrayList<>();
                for (String link : result.getLinks()) {
                    subtasks.add(new CrawlTask(link, deadline, maxDepth - 1, counts, visitedUrls));
                }
                invokeAll(subtasks);
            } catch (Exception e) {
                // Page parsing failed, but URL is still considered visited
            }
        }
    }
}
