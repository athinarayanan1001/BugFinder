package com.example.bugloc.model;

public class Chunk {
    public String id;
    public String filePath;
    public int startLine;
    public int endLine;
    public String text;

    public Chunk(String id, String filePath, int startLine, int endLine, String text) {
        this.id = id;
        this.filePath = filePath;
        this.startLine = startLine;
        this.endLine = endLine;
        this.text = text;
    }
}
