package com.example.bugloc.service;

import com.example.bugloc.model.Chunk;
import com.github.javaparser.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.CompilationUnit;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class DynamicChunker {

    private static final int CLASS_SPLIT_COST = 1;
    private static final int METHOD_SPLIT_COST = 5;
    private static final int DEFAULT_SPLIT_COST = 100;
    private static final int WINDOW_SIZE = 400; // max lines per chunk

    public static List<Chunk> chunkProject(Path projectRoot) throws IOException {
        List<Chunk> all = new ArrayList<>();
        Files.walk(projectRoot)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(p -> {
                    try {
                        all.addAll(chunkFile(p));
                    } catch (IOException ex) {
                        // ignore problematic files
                    }
                });
        return all;
    }

    public static List<Chunk> chunkFile(Path javaFile) throws IOException {
        String code = Files.readString(javaFile);
        String[] lines = code.split("\\R");
        int totalLines = lines.length;

        int[] splitCostMap = new int[totalLines + 1];
        Arrays.fill(splitCostMap, DEFAULT_SPLIT_COST);

        try {
            CompilationUnit cu = JavaParser.parse(code);
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(c -> {
                c.getRange().ifPresent(r -> {
                    int start = r.begin.line;
                    int end = r.end.line;
                    if (start >= 1 && start <= totalLines) splitCostMap[start] = Math.min(splitCostMap[start], CLASS_SPLIT_COST);
                    if (end >= 1 && end <= totalLines) splitCostMap[end] = Math.min(splitCostMap[end], CLASS_SPLIT_COST);
                });
            });
            cu.findAll(MethodDeclaration.class).forEach(m -> {
                m.getRange().ifPresent(r -> {
                    int start = r.begin.line;
                    int end = r.end.line;
                    if (start >= 1 && start <= totalLines) splitCostMap[start] = Math.min(splitCostMap[start], METHOD_SPLIT_COST);
                    if (end >= 1 && end <= totalLines) splitCostMap[end] = Math.min(splitCostMap[end], METHOD_SPLIT_COST);
                });
            });
        } catch (Exception e) {
            // parsing failed -> keep defaults
        }

        double[] dp = new double[totalLines + 1];
        int[] prev = new int[totalLines + 1];
        Arrays.fill(dp, Double.POSITIVE_INFINITY);
        dp[0] = 0;
        prev[0] = -1;

        for (int i = 1; i <= totalLines; i++) {
            int jStart = Math.max(0, i - WINDOW_SIZE);
            for (int j = jStart; j < i; j++) {
                int cost = splitCostMap[i];
                double candidate = dp[j] + cost;
                if (candidate < dp[i]) {
                    dp[i] = candidate;
                    prev[i] = j;
                }
            }
        }

        List<int[]> segments = new ArrayList<>();
        int cur = totalLines;
        while (cur > 0 && prev[cur] >= 0) {
            int p = prev[cur];
            segments.add(new int[] {p+1, cur});
            cur = p;
        }
        Collections.reverse(segments);

        List<Chunk> chunks = new ArrayList<>();
        for (int[] seg : segments) {
            int s = seg[0];
            int e = seg[1];
            StringBuilder sb = new StringBuilder();
            for (int l = s - 1; l < e && l < lines.length; l++) {
                sb.append(lines[l]).append("\n");
            }
            String chunkText = sb.toString();
            String id = javaFile.toString() + ":" + s + "-" + e;
            chunks.add(new Chunk(id, javaFile.toString(), s, e, chunkText));
        }
        return chunks;
    }
}
