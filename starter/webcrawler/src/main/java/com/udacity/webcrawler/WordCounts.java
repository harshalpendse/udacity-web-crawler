package com.udacity.webcrawler;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

final class WordCounts {

    static Map<String, Integer> sort(Map<String, Integer> wordCounts, int popularWordCount) {
        return wordCounts.entrySet().stream()
                .sorted(new WordCountComparator())
                .limit(popularWordCount)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));
    }

    private static final class WordCountComparator implements Comparator<Map.Entry<String, Integer>> {
        @Override
        public int compare(Map.Entry<String, Integer> o1, Map.Entry<String, Integer> o2) {
            int freqCompare = o2.getValue().compareTo(o1.getValue());
            if (freqCompare != 0) {
                return freqCompare;
            }
            int lengthCompare = Integer.compare(o2.getKey().length(), o1.getKey().length());
            if (lengthCompare != 0) {
                return lengthCompare;
            }
            return o1.getKey().compareTo(o2.getKey());
        }
    }
}
