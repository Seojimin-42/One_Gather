package com.capstone.backend.controller;

import com.capstone.backend.dto.ImageSearchNoteResult;
import com.capstone.backend.service.ImageSearchService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageSearchController {

    private final ImageSearchService imageSearchService;

    // 업로드한 이미지로 노트 검색
    @PostMapping(
            value = "/search",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<List<ImageSearchNoteResult>> search(
            @RequestParam("file") MultipartFile file,
            HttpSession httpSession
    ) throws Exception {
        
        // 서버 세션에서 로그인한 사용자 ID 확인
        Long loginUserId = (Long) httpSession.getAttribute("loginUserId");

        if (loginUserId == null) {
            return ResponseEntity.status(401).build();
        }

        // 이미지 임베딩 → 유사도 검색 → 접근 권한 검사
        List<ImageSearchNoteResult> results =
                imageSearchService.searchNotes(
                    file, loginUserId
                );

        return ResponseEntity.ok(results);
    }
}
