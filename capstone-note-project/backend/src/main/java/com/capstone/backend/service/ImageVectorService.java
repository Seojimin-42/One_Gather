package com.capstone.backend.service;

import com.capstone.backend.dto.ImageSearchMatch;
import com.capstone.backend.dto.NoteImageInfo;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class ImageVectorService {

    private final JdbcTemplate jdbcTemplate;

    public ImageVectorService(
            @Qualifier("pgVectorJdbcTemplate")
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // 이미지 임베딩 벡터 저장
    public void saveImageVector(
            Long noteId,
            Long pageId,
            String imageUrl,
            float[] embedding
    ) {
        if (embedding == null || embedding.length != 512) {
            throw new IllegalArgumentException(
                    "이미지 임베딩은 512차원이어야 합니다."
            );
        }

        // float 배열을 PostgreSQL vector 문자열로 반환
        String vectorString = Arrays.toString(embedding)
                .replace(" ", "");

        String sql = """
                INSERT INTO note_image_embeddings
                    (note_id, page_id, image_url, embedding)
                VALUES (?, ?, ?, ?::vector)
                ON CONFLICT (note_id, page_id, image_url)
                DO UPDATE SET embedding = EXCLUDED.embedding
                """;

        jdbcTemplate.update(
                sql,
                noteId,
                pageId,
                imageUrl,
                vectorString
        );

        System.out.println("이미지 벡터 저장 성공!");
    }

    // 해당 이미지 벡터가 이미 저장되어 있는지 확인
    public boolean existsImageVector(
            Long noteId,
            Long pageId,
            String imageUrl
    ) {
        String sql = """
                SELECT COUNT(*)
                FROM note_image_embeddings
                WHERE note_id = ?
                  AND page_id = ?
                  AND image_url = ?
                """;

        Integer count = jdbcTemplate.queryForObject(
                sql,
                Integer.class,
                noteId,
                pageId,
                imageUrl
        );

        return count != null && count > 0;
    }

    // 이미지 벡터 삭제
    public void deleteImageVector(
            Long noteId,
            Long pageId,
            String imageUrl
    ) {
        String sql = """
                DELETE FROM note_image_embeddings
                WHERE note_id = ?
                  AND page_id = ?
                  AND image_url = ?
                """;

        jdbcTemplate.update(
                sql,
                noteId,
                pageId,
                imageUrl
        );
    }

    // 특정 노트에 저장된 이미지 벡터 목록 조회
    public List<NoteImageInfo> findImagesByNoteId(Long noteId) {

        String sql = """
                SELECT page_id, image_url
                FROM note_image_embeddings
                WHERE note_id = ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new NoteImageInfo(
                        rs.getLong("page_id"),
                        rs.getString("image_url")
                ),
                noteId
        );
    }

    // 특정 노트의 모든 이미지 벡터 삭제
    public void deleteAllImageVectors(Long noteId) {

        String sql = """
                DELETE FROM note_image_embeddings
                WHERE note_id = ?
                """;

        int deletedCount = jdbcTemplate.update(sql, noteId);

        System.out.println(
                "노트 ID " + noteId
                        + "의 이미지 벡터 " + deletedCount
                        + "개 삭제 완료"
        );
    }

    // 이미지 벡터를 기반으로 유사한 이미지 검색
    public List<ImageSearchMatch> searchSimilarImages(
            float[] queryEmbedding,
            int limit
    ) {

        // 1. 검색 벡터 검증
        if (queryEmbedding == null || queryEmbedding.length != 512) {
            throw new IllegalArgumentException(
                    "검색 이미지 임베딩은 512차원이어야 합니다."
            );
        }

        for (float value : queryEmbedding) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "유효하지 않은 이미지 벡터입니다."
                );
            }
        }

        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException(
                    "검색 결과 수는 1~100이어야 합니다."
            );
        }

        // 2. float[]를 PostgreSQL vector 형식으로 변환
        String vectorString = Arrays.toString(queryEmbedding)
                .replace(" ", "");

        // 3. 코사인 거리 기준으로 유사한 이미지 검색
        String sql = """
                SELECT
                    note_id,
                    page_id,
                    image_url,
                    1 - (embedding <=> ?::vector) AS similarity
                FROM note_image_embeddings
                WHERE embedding IS NOT NULL
                ORDER BY embedding <=> ?::vector
                LIMIT ?
                """;

        // 4. 검색 결과를 DTO로 변환
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ImageSearchMatch(
                        rs.getLong("note_id"),
                        rs.getLong("page_id"),
                        rs.getString("image_url"),
                        rs.getDouble("similarity")
                ),
                vectorString,
                vectorString,
                limit
        );
    }
}
