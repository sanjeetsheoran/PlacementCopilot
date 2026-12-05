package com.placementcopilot.ai.rag.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class RagChunker {

    public static final int DEFAULT_MAX_CHARS = 1800;
    public static final int DEFAULT_OVERLAP_CHARS = 300;

    public List<TextChunk> chunkText(String rawText) {
        return chunkText(rawText, DEFAULT_MAX_CHARS, DEFAULT_OVERLAP_CHARS);
    }

    public List<TextChunk> chunkText(String rawText, int maxChars, int overlapChars) {
        if (!StringUtils.hasText(rawText)) {
            return List.of();
        }
        if (maxChars < 100) {
            throw new IllegalArgumentException("maxChars must be at least 100");
        }
        int safeOverlap = Math.max(0, Math.min(overlapChars, maxChars / 2));
        String normalized = rawText.replace("\r\n", "\n").replace('\r', '\n').trim();

        List<TextChunk> chunks = new ArrayList<>();
        int len = normalized.length();
        int start = 0;
        int index = 0;

        while (start < len) {
            int maxEnd = Math.min(len, start + maxChars);
            int end = maxEnd;

            if (end < len) {
                int split = findNaturalBoundary(normalized, start, maxEnd);
                if (split > start + (maxChars / 3)) {
                    end = split;
                }
            }

            String slice = normalized.substring(start, end).trim();
            if (StringUtils.hasText(slice)) {
                int tokenEstimate = Math.max(1, (slice.length() + 3) / 4);
                chunks.add(new TextChunk(index++, slice, tokenEstimate, slice.length()));
            }

            if (end >= len) {
                break;
            }
            int nextStart = Math.max(start + 1, end - safeOverlap);
            start = nextStart;
        }

        return chunks;
    }

    private int findNaturalBoundary(String text, int start, int maxEnd) {
        int paraBreak = text.lastIndexOf("\n\n", maxEnd);
        if (paraBreak > start) {
            return paraBreak + 2;
        }
        int lineBreak = text.lastIndexOf('\n', maxEnd);
        if (lineBreak > start) {
            return lineBreak + 1;
        }
        for (int i = maxEnd - 1; i > start; i--) {
            char c = text.charAt(i);
            if (c == '.' || c == '?' || c == '!' || c == ';') {
                return i + 1;
            }
        }
        int space = text.lastIndexOf(' ', maxEnd);
        return space > start ? space + 1 : maxEnd;
    }

    public record TextChunk(int chunkIndex, String content, int tokenEstimate, int charCount) {
    }
}
