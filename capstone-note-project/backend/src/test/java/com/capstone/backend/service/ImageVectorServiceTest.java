package com.capstone.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(
        classes = ImageVectorServiceTest.TestConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
public class ImageVectorServiceTest {

    @org.springframework.context.annotation.Configuration
    @org.springframework.context.annotation.Import({
            ImageVectorService.class
    })
    @EnableAutoConfiguration(exclude = {
            org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration.class,
            org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration.class
    })
    static class TestConfig {

        @org.springframework.context.annotation.Bean("pgVectorJdbcTemplate")
        JdbcTemplate jdbcTemplate(
                @org.springframework.beans.factory.annotation.Value(
                        "${app.pgvector.datasource.url}"
                ) String url,
                @org.springframework.beans.factory.annotation.Value(
                        "${app.pgvector.datasource.username}"
                ) String username,
                @org.springframework.beans.factory.annotation.Value(
                        "${app.pgvector.datasource.password}"
                ) String password
        ) {
            org.springframework.jdbc.datasource.DriverManagerDataSource ds =
                    new org.springframework.jdbc.datasource.DriverManagerDataSource();

            ds.setDriverClassName("org.postgresql.Driver");
            ds.setUrl(url);
            ds.setUsername(username);
            ds.setPassword(password);

            return new JdbcTemplate(ds);
        }
    }

    @Autowired
    private ImageVectorService imageVectorService;

    @Autowired
    @Qualifier("pgVectorJdbcTemplate")
    private JdbcTemplate jdbcTemplate;

    @Test
    void saveImageVectorTest() {

        // 테스트용 512차원 벡터 생성
        float[] embedding;

        try {
            embedding = ClipImageEmbeddingTest.embedImage(
                    "models/test-image.jpg"
            );
        } catch (Exception e) {
            throw new RuntimeException("이미지 임베딩 실패", e);
        }

        Long noteId = -999999L;
        Long pageId = -1L;
        String imageUrl = "https://example.com/test-image.jpg";

        try {
            imageVectorService.saveImageVector(
                    noteId,
                    pageId,
                    imageUrl,
                    embedding
            );

            Integer count = jdbcTemplate.queryForObject(
                """
                    SELECT COUNT(*)
                    FROM note_image_embeddings
                    WHERE note_id = ?
                      AND page_id = ?
                      AND image_url = ?
                    """,
                    Integer.class,
                    noteId,
                    pageId,
                    imageUrl
            );

            assertEquals(1, count);

            System.out.println("PostgreSQL 저장 테스트 성공!");
        } finally {
            // 테스트 데이터 정리
            jdbcTemplate.update(
                    """
                        DELETE FROM note_image_embeddings
                        WHERE note_id = ?
                          AND page_id = ?
                          AND image_url = ?
                        """,
                        noteId,
                        pageId,
                        imageUrl
            );
        }
    }
}
