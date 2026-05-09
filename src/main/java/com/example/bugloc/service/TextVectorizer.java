package com.example.bugloc.service;

import com.example.bugloc.model.Chunk;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

import java.io.*;
import java.util.*;

public class TextVectorizer {

    private final Analyzer analyzer = new StandardAnalyzer();
    private Map<String, Integer> tokenIndex;      // token -> index
    private double[] idf;                         // idf per index
    private Map<String, double[]> docVectors;     // chunkId -> normalized vector
    private int vocabSize = 0;
    private int docCount = 0;

    public void build(List<Chunk> chunks) throws IOException {
        docCount = chunks.size();
        Map<String, Integer> df = new HashMap<>(); // document frequency per token

        // compute df
        for (Chunk c : chunks) {
            Set<String> seen = new HashSet<>();
            List<String> toks = tokenize(c.text);
            for (String t : toks) seen.add(t);
            for (String t : seen) df.put(t, df.getOrDefault(t, 0) + 1);
        }

        // build tokenIndex
        tokenIndex = new HashMap<>();
        int idx = 0;
        for (String t : df.keySet()) tokenIndex.put(t, idx++);
        vocabSize = idx;

        // compute idf array
        idf = new double[vocabSize];
        for (Map.Entry<String, Integer> e : df.entrySet()) {
            int i = tokenIndex.get(e.getKey());
            int dfi = e.getValue();
            idf[i] = Math.log(1.0 + ((double) docCount / (dfi + 1.0)));
        }

        // compute doc vectors
        docVectors = new HashMap<>();
        for (Chunk c : chunks) {
            double[] vec = new double[vocabSize];
            List<String> toks = tokenize(c.text);
            Map<Integer, Integer> tf = new HashMap<>();
            for (String t : toks) {
                Integer id = tokenIndex.get(t);
                if (id != null) tf.put(id, tf.getOrDefault(id, 0) + 1);
            }
            for (Map.Entry<Integer, Integer> e : tf.entrySet()) {
                int i = e.getKey();
                double tfval = e.getValue();
                vec[i] = tfval * idf[i];
            }
            normalize(vec);
            docVectors.put(c.id, vec);
        }
    }

    public double[] vectorize(String text) throws IOException {
        double[] vec = new double[vocabSize];
        if (vocabSize == 0) return vec;
        List<String> toks = tokenize(text);
        Map<Integer, Integer> tf = new HashMap<>();
        for (String t : toks) {
            Integer id = tokenIndex.get(t);
            if (id != null) tf.put(id, tf.getOrDefault(id, 0) + 1);
        }
        for (Map.Entry<Integer, Integer> e : tf.entrySet()) {
            int i = e.getKey();
            double tfval = e.getValue();
            vec[i] = tfval * idf[i];
        }
        normalize(vec);
        return vec;
    }

    public Map<String, double[]> getDocVectors() {
        return docVectors;
    }

    private void normalize(double[] v) {
        double sum = 0;
        for (double d : v) sum += d * d;
        double norm = Math.sqrt(sum);
        if (norm == 0) return;
        for (int i = 0; i < v.length; i++) v[i] /= norm;
    }

    private List<String> tokenize(String text) throws IOException {
        List<String> tokens = new ArrayList<>();
        try (TokenStream ts = analyzer.tokenStream("field", new StringReader(text))) {
            ts.reset();
            CharTermAttribute tfAttr = ts.addAttribute(CharTermAttribute.class);
            while (ts.incrementToken()) {
                String token = tfAttr.toString();
                tokens.add(token);
            }
            ts.end();
        }
        return tokens;
    }

    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null) return 0.0;
        double dot = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) dot += a[i] * b[i];
        return dot; // both vectors are normalized, so dot is cosine
    }
}
