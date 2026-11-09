package com.capstone.backend.controller;

import com.capstone.backend.dto.NoteLikeResponseDto;
import com.capstone.backend.service.NoteLikeService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/notes/{noteId}/likes")
@RequiredArgsConstructor
public class NoteLikeController {

    private final NoteLikeService noteLikeService;

    // 좋아요 개수 및 내 좋아요 여부 조회
    @GetMapping
    public NoteLikeResponseDto getLikeStatus(
            @PathVariable Long noteId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        return noteLikeService.getLikeStatus(
                noteId,
                loginUserId
        );
    }

    // 좋아요 등록 또는 취소
    @PostMapping("/toggle")
    public NoteLikeResponseDto toggleLike(
            @PathVariable Long noteId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);
        
        return noteLikeService.toggleLike(
                noteId,
                loginUserId
        );
    }
    
    // 로그인 사용자 확인
    private Long getLoginUserId(HttpSession httpSession) {

        Object loginUserId = httpSession.getAttribute("loginUserId");

        if (!(loginUserId instanceof Number)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "로그인이 필요합니다."
            );
        }

        return ((Number) loginUserId).longValue();
    }
}
