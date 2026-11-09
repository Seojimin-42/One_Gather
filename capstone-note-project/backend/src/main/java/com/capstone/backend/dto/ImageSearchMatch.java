package com.capstone.backend.dto;

public record ImageSearchMatch(
        Long noteId,
        Long pageId,
        String imageUrl,
        double similarity
) {}
