package com.capstone.backend.dto;

public record ImageSearchNoteResult(
        Long noteId,
        Long ownerId,
        String title,
        Long pageId,
        String imageUrl,
        double similarity
) {}
