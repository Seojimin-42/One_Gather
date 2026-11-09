
package com.capstone.backend.service;

import com.capstone.backend.dto.NoteImageInfo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class NoteImageSyncService {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // HTML의 img 태그에서 src 속성 추출
    private static final Pattern IMG_PATTERN = Pattern.compile(
            "<img\\b[^>]*?\\bsrc\\s*=\\s*([\"'])(.*?)\\1",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    // pages_json에서 이미지 정보 추출
    public List<NoteImageInfo> extractImages(String pagesJson) {

        Set<NoteImageInfo> imageSet = new LinkedHashSet<>();

        if (pagesJson == null || pagesJson.isBlank()) {
            return new ArrayList<>();
        }

        try {
            JsonNode pages = objectMapper.readTree(pagesJson);

            if (!pages.isArray()) {
                return new ArrayList<>();
            }

            // 노트의 모든 페이지 확인
            for (int i = 0; i < pages.size(); i++) {

                JsonNode page = pages.get(i);

                // 페이지 ID 가져오기
                String pageIdText = page.path("id").asText();

                Long pageId;

                try {
                    pageId = Long.parseLong(pageIdText);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                            "숫자로 변환할 수 없는 페이지 ID: " + pageIdText, e
                    );
                }

                // 1. images 배열에서 URL 추출
                JsonNode images = page.path("images");

                if (images.isArray()) {
                    // 이미지 URL 추출
                    for (JsonNode image : images) {

                        JsonNode urlNode = image.path("url");

                        if (urlNode.isTextual() && !urlNode.asText().isBlank()) {
                            imageSet.add(
                                    new NoteImageInfo(pageId, urlNode.asText())
                            );
                        }
                    }
                }

                // 2. contentHtml에서 img 태그 URL 추출
                String contentHtml = page.path("contentHtml").asText("");

                Matcher matcher = IMG_PATTERN.matcher(contentHtml);

                while (matcher.find()) {

                    String imageUrl = matcher.group(2);

                    if (!imageUrl.isBlank()) {
                        imageSet.add(
                                new NoteImageInfo(pageId, imageUrl)
                        );
                    }
                }
            }

            return new ArrayList<>(imageSet);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "노트 이미지 정보를 읽지 못했습니다.", e
            );
        }
    }
}
