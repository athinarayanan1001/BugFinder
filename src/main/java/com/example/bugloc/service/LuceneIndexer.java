package com.example.bugloc.service;

import com.example.bugloc.model.Chunk;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.*;
import org.apache.lucene.index.*;
import org.apache.lucene.store.*;
import org.apache.lucene.search.*;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.similarities.BM25Similarity;

import java.io.IOException;
import java.util.*;

public class LuceneIndexer {
    private Directory directory;
    private Analyzer analyzer;

    public LuceneIndexer() throws IOException {
        directory = new RAMDirectory();
        analyzer = new StandardAnalyzer();
    }

    public void indexChunks(List<Chunk> chunks) throws IOException {
        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setOpenMode(IndexWriterConfig.OpenMode.CREATE);
        config.setSimilarity(new BM25Similarity());
        try (IndexWriter writer = new IndexWriter(directory, config)) {
            for (Chunk c : chunks) {
                Document doc = new Document();
                doc.add(new StringField("id", c.id, Field.Store.YES));
                doc.add(new StringField("path", c.filePath, Field.Store.YES));
                doc.add(new StoredField("startLine", c.startLine));
                doc.add(new StoredField("endLine", c.endLine));
                doc.add(new TextField("content", c.text, Field.Store.YES));
                writer.addDocument(doc);
            }
            writer.commit();
        }
    }

    public Map<String, Float> search(String queryText, int topK) throws Exception {
        Map<String, Float> scores = new HashMap<>();
        try (DirectoryReader reader = DirectoryReader.open(directory)) {
            IndexSearcher searcher = new IndexSearcher(reader);
            searcher.setSimilarity(new BM25Similarity());
            QueryParser parser = new QueryParser("content", analyzer);
            String safe = QueryParser.escape(queryText);
            Query q = parser.parse(safe);
            TopDocs td = searcher.search(q, topK);
            for (ScoreDoc sd : td.scoreDocs) {
                Document doc = searcher.doc(sd.doc);
                String id = doc.get("id");
                scores.put(id, sd.score);
            }
        }
        return scores;
    }
}
