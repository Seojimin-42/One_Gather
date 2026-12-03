package com.capstone.backend.controller;

import com.capstone.backend.dto.ShelfIndexRequestDto;
import com.capstone.backend.dto.ShelfIndexResponseDto;
import com.capstone.backend.service.ShelfIndexService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/shelf-indexes")
@RequiredArgsConstructor
public class ShelfIndexController {

    private final ShelfIndexService shelfIndexService;

    // 현재 로그인한 사용자 ID 확인
    private Long getLoginUserId(HttpSession httpSession) {

        Long userId = (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "로그인이 필요합니다."
            );
        }

        return userId;
    }

    // 인덱스 목록 조회
    @GetMapping
    public List<ShelfIndexResponseDto> getAllShelfIndexes(
            HttpSession httpSession
    ) {
        Long userId = getLoginUserId(httpSession);

        return shelfIndexService.getAllShelfIndexes(userId);
    }

    // 인덱스 생성
    @PostMapping
    public ShelfIndexResponseDto createShelfIndex(
            @RequestBody ShelfIndexRequestDto dto,
            HttpSession httpSession
    ) {

        Long userId = getLoginUserId(httpSession);

        return shelfIndexService.createShelfIndex(dto, userId);
    }

    // 인덱스 삭제
    @DeleteMapping("/{id}")
    public void deleteShelfIndex(
            @PathVariable("id") Long id,
            HttpSession httpSession
    ) {
        Long userId = getLoginUserId(httpSession);

        shelfIndexService.deleteShelfIndex(id, userId);
    }
}