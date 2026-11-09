
package com.capstone.backend.service;

import com.capstone.backend.dto.NoteImageInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class NoteImageSyncServiceTest {

    @Test
    void extractImagesTest() {

        NoteImageSyncService service =
                new NoteImageSyncService();

        String pagesJson = """
                [
                  {
                    "id": 1,
                    "images": [
                      {
                        "url": "https://res.cloudinary.com/test/image/upload/a.png"
                      },
                      {
                        "url": "https://res.cloudinary.com/test/image/upload/b.png"
                      }
                    ]
                  },
                  {
                    "id": 2,
                    "images": [
                      {
                        "url": "https://res.cloudinary.com/test/image/upload/c.png"
                      }
                    ]
                  }
                ]
                """;

        List<NoteImageInfo> images =
                service.extractImages(pagesJson);

        assertEquals(3, images.size());
        assertEquals(1L, images.get(0).pageId());
        assertEquals(2L, images.get(2).pageId());

        for (var image : images) {
            System.out.println(
                    "페이지 ID: " + image.pageId()
                            + ", 이미지 URL: " + image.imageUrl()
            );
        }

        System.out.println("이미지 URL 추출 테스트 성공!");
    }

    @Test
    void extractImagesFromHtmlTest() {

        NoteImageSyncService service = new NoteImageSyncService();

        String pagesJson = """
            [
              {
                "id": "1",
                "title": "데이터 통신",
                "images": [],
                "contentHtml": "<p>데이터 통신</p><img src=\\"https://res.cloudinary.com/ddfpsuszd/image/upload/test.png\\">"
              }
            ]
            """;

        List<NoteImageInfo> images = service.extractImages(pagesJson);

        assertEquals(1, images.size());
        assertEquals(1L, images.get(0).pageId());
        assertEquals(
                "https://res.cloudinary.com/ddfpsuszd/image/upload/test.png",
                images.get(0).imageUrl()
        );

        System.out.println("HTML 이미지 URL 추출 성공!");
    }
}
