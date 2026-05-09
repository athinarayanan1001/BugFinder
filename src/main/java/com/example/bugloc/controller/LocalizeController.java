package com.example.bugloc.controller;

import com.example.bugloc.model.Chunk;
import com.example.bugloc.service.*;
import com.example.bugloc.util.UnzipUtil;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;

import java.nio.file.*;
import java.util.*;
import java.io.*;

@RestController
public class LocalizeController {

    @PostMapping("/localize")
    public ResponseEntity<?> localize(@RequestParam("bug_report") String bugReport,
                                      @RequestParam("project_zip") MultipartFile projectZip) throws Exception {

        Path tmp = Files.createTempDirectory("proj_");
        try (InputStream is = projectZip.getInputStream()) {
            UnzipUtil.unzipToDir(is, tmp);
        }

        List<Chunk> chunks = DynamicChunker.chunkProject(tmp);

        LuceneIndexer indexer = new LuceneIndexer();
        indexer.indexChunks(chunks);

        Map<String, Float> bm25Scores = indexer.search(bugReport, Math.min(200, Math.max(20, chunks.size())));
        // lex ranks
        List<Map.Entry<String, Float>> lexSorted = new ArrayList<>(bm25Scores.entrySet());
        lexSorted.sort((a,b) -> Float.compare(b.getValue(), a.getValue()));
        Map<String, Integer> lexRanks = new HashMap<>();
        int pos = 1;
        for (Map.Entry<String, Float> e : lexSorted) lexRanks.put(e.getKey(), pos++);

        // TF-IDF / deep-style similarity
        TextVectorizer tv = new TextVectorizer();
        tv.build(chunks);
        double[] qvec = tv.vectorize(bugReport);

        Map<String, double[]> docVecs = tv.getDocVectors();
        Map<String, Double> deepScoreMap = new HashMap<>();
        for (Map.Entry<String, double[]> e : docVecs.entrySet()) {
            double s = TextVectorizer.cosine(qvec, e.getValue());
            deepScoreMap.put(e.getKey(), s);
        }

        // deep ranks
        List<Map.Entry<String, Double>> deepSorted = new ArrayList<>(deepScoreMap.entrySet());
        deepSorted.sort((a,b) -> Double.compare(b.getValue(), a.getValue()));
        Map<String, Integer> deepRanks = new HashMap<>();
        int p = 1;
        for (Map.Entry<String, Double> e : deepSorted) deepRanks.put(e.getKey(), p++);

        // fuse
        RRFCombiner combiner = new RRFCombiner(60);
        Map<String, Double> fused = combiner.fuse(lexRanks, deepRanks);

        // aggregate per file (max chunk fused score)
        Map<String, Double> fileAgg = new HashMap<>();
        for (Chunk c : chunks) {
            double s = fused.getOrDefault(c.id, 0.0);
            fileAgg.compute(c.filePath, (k,v) -> (v == null) ? s : Math.max(v, s));
        }

        List<Map.Entry<String, Double>> out = new ArrayList<>(fileAgg.entrySet());
        out.sort((a,b) -> Double.compare(b.getValue(), a.getValue()));

        List<Map<String, Object>> resp = new ArrayList<>();
        int top = Math.min(20, out.size());
        for (int i = 0; i < top; i++) {
            Map<String, Object> it = new HashMap<>();
            it.put("file", out.get(i).getKey());
            it.put("score", out.get(i).getValue());
            it.put("rank", i+1);
            resp.add(it);
        }

        return ResponseEntity.ok(resp);
    }
}
