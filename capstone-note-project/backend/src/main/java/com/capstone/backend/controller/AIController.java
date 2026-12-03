package com.capstone.backend.controller;

import com.capstone.backend.dto.StudyReviewDto;
import com.capstone.backend.service.AIService;
import com.capstone.backend.service.NoteService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class AIController {
    @Autowired
    private AIService aiService;

    @Autowired
    private NoteService noteService;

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

    // 사용자별·기능별 대화 ID 생성
    private String createConversationId(
            HttpSession httpSession,
            String type,
            Long noteId
    ) {
        Long userId = getLoginUserId(httpSession);

        // 현재 노트 질문, 노트 관리, 복습하기: 사용자별 + 노트별 구분
        if (noteId != null && (
                "current-note".equals(type)
                        || "tools".equals(type)
                        || "review".equals(type))) {

            return userId + ":" + type + ":" + noteId;
        }

        // 전체 노트 질문, 복습 등 기능별 구분
        return userId + ":" + type;
    }

    // 현재 노트 AI 질문
    @PostMapping("/chat-stream-model")
    public Flux<String> chatStreamModel(
            String question,
            String role,
            String noteContent,
            @RequestParam(required = false) Long noteId,
            HttpSession httpSession){

        String conversationId = createConversationId(httpSession, "current-note", noteId);

        return aiService.generateStreamText(question, role, noteContent, conversationId);
    }

    // 노트 복습
    @PostMapping("/review-note")
    public StudyReviewDto reviewNote(
            String noteContent,
            @RequestParam(required = false) Long noteId,
            HttpSession httpSession) {

        String conversationId =
                createConversationId(httpSession, "review", noteId);

        return aiService.beanOutput(noteContent, conversationId);
    }

    // 전체 노트 RAG 질문
    @PostMapping("/chat-all-notes")
    public Flux<String> chatAllNotes(
            String question,
            String role,
            HttpSession httpSession) {

        Long userId = getLoginUserId(httpSession);

        String conversationId = createConversationId(httpSession, "all-notes", null);

        return aiService.generateAllNotesStreamText(question, role, userId, conversationId);
    }

    // Tool Calling - 내부 도구 호출
    @PostMapping("/chat-tools")
    public Flux<String> chatTools(
            String question,
            String role,
            @RequestParam(required = false) Long noteId,
            HttpSession httpSession) {

        Long userId = getLoginUserId(httpSession);

        // 개인 노트 관리와 현재 노트 관리의 대화 기억 분리
        String conversationId = createConversationId(httpSession, "tools", noteId);

        return aiService.generateToolsStreamText(
                question,
                role,
                userId,
                noteId,
                conversationId
        );
    }

    // MCP Client - 외부 기술 문서 검색
    @PostMapping("/chat-mcp")
    public Flux<String> chatMcp(String question, HttpSession httpSession) {

        // 사용자별 MCP 대화 기억 분리
        String conversationId = createConversationId(httpSession, "mcp", null);

        return aiService.generateMcpStreamText(question, conversationId);
    }

    @PostMapping("/index-notes")
    public void indexNotes(Long userId) {
        noteService.indexExistingNotes(userId);
    }
}
