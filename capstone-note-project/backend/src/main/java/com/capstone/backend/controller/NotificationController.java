package com.capstone.backend.controller;

import com.capstone.backend.service.NotificationResponseDto;
import com.capstone.backend.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // 내 알림 목록 조회
    @GetMapping
    public List<NotificationResponseDto> getNotifications(
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        return notificationService.getNotifications(loginUserId);
    }

    // 읽지 않은 알림 개수 조회
    @GetMapping("/unread-count")
    public Map<String, Long> getUnreadCount(
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);
        
        long unreadCount = notificationService.getUnreadCount(
                loginUserId
        );
        
        return Map.of("unreadCount", unreadCount);
    }
    
    // 알림 읽음 처리
    @PatchMapping("/{notificationId}/read")
    public void markAsRead(
            @PathVariable("notificationId") Long notificationId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        notificationService.markAsRead(
                notificationId,
                loginUserId
        );
    }
    
    // 개별 알림 삭제
    @DeleteMapping("/{notificationId}")
    public void deleteNotification(
            @PathVariable("notificationId") Long notificationId,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        notificationService.deleteNotification(
                notificationId,
                loginUserId
        );
    }

    // 로그인 세션에서 사용자 ID 확인
    private Long getLoginUserId(HttpSession httpSession) {
        Object loginUserId = httpSession.getAttribute("loginUserId");

        if(!(loginUserId instanceof Number)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "로그인이 필요합니다."
            );
        }

        return ((Number) loginUserId).longValue();
    }
}
