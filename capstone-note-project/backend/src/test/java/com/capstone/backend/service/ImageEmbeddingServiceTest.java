
package com.capstone.backend.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ImageEmbeddingServiceTest {

    @Test
    void cloudinaryImageEmbeddingTest() throws Exception {

        // 실제 Cloudinary 이미지 URL 입력
        String imageUrl =
                "https://res.cloudinary.com/ddfpsuszd/image/upload/v1780206200/lnp1pplhddzkynmqkmmy.png";

        String cloudName = "ddfpsuszd";

        ImageEmbeddingService service =
                new ImageEmbeddingService(cloudName);

        try {
            float[] embedding = service.embedImage(imageUrl);

            assertNotNull(embedding);
            assertEquals(512, embedding.length);

            System.out.println("Cloudinary 이미지 임베딩 성공!");
            System.out.println("벡터 차원: " + embedding.length);

            for (int i = 0; i < 10; i++) {
                System.out.println(
                        "embedding[" + i + "] = " + embedding[i]
                );
            }

        } finally {
            service.close();
        }
    }
}
