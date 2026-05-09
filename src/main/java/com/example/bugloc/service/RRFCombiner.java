package com.example.bugloc.service;

import java.util.*;

public class RRFCombiner {
    private final int K;

    public RRFCombiner(int k) { this.K = k; }

    public Map<String, Double> fuse(Map<String, Integer> lexRanks, Map<String, Integer> deepRanks) {
        Set<String> all = new HashSet<>();
        all.addAll(lexRanks.keySet());
        all.addAll(deepRanks.keySet());
        Map<String, Double> rrf = new HashMap<>();
        int big = Integer.MAX_VALUE / 4;
        for (String id : all) {
            int r1 = lexRanks.getOrDefault(id, big);
            int r2 = deepRanks.getOrDefault(id, big);
            double score = 1.0 / (K + (double) r1) + 1.0 / (K + (double) r2);
            rrf.put(id, score);
        }
        return rrf;
    }
}
