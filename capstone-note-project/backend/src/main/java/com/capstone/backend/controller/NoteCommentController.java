package com.capstone.backend.controller;

import com.capstone.backend.dto.NoteCommentRequestDto;
import com.capstone.backend.dto.NoteCommentResponseDto;
import com.capstone.backend.service.NoteCommentService;
import com.capstone.backend.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notes/{noteId}/comments")
@RequiredArgsConstructor
public class NoteCommentController {

    private final NoteCommentService noteCommentService;

    // 댓글 작성
    @PostMapping
    public ResponseEntity<NoteCommentResponseDto> createComment(
            @PathVariable Long noteId,
            @RequestBody NoteCommentRequestDto requestDto,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        NoteCommentResponseDto response =
                noteCommentService.createComment(noteId, loginUserId, requestDto);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
    
    // 댓글 목록 조회
    @GetMapping
    public ResponseEntity<List<NoteCommentResponseDto>> getComments(
            @PathVariable Long noteId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        return ResponseEntity.ok(
                noteCommentService.getComments(noteId, loginUserId)
        );
    }

    // 댓글 수정
    @PutMapping("/{commentId}")
    public ResponseEntity<NoteCommentResponseDto> updateComment(
            @PathVariable Long noteId,
            @PathVariable Long commentId,
            @RequestBody NoteCommentRequestDto requestDto,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        return ResponseEntity.ok(
                noteCommentService.updateComment(noteId, commentId, loginUserId, requestDto)
        );
    }

    // 댓글 삭제
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long noteId,
            @PathVariable Long commentId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        noteCommentService.deleteComment(noteId, commentId, loginUserId);

        return ResponseEntity.noContent().build();
    }

    // 로그인 사용자 확인
    private Long getLoginUserId(HttpSession httpSession) {

        Long loginUserId = (Long) httpSession.getAttribute("loginUserId");

        if (loginUserId == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "로그인이 필요합니다."
            );
        }

        return loginUserId;
    }
}