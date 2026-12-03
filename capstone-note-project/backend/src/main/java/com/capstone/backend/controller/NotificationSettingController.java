package com.capstone.backend.controller;

import com.capstone.backend.dto.NotificationSettingResponseDto;
import com.capstone.backend.service.NotificationSettingService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/notifications/settings")
@RequiredArgsConstructor
public class NotificationSettingController {

    private final NotificationSettingService notificationSettingService;

    // 로그인한 사용자의 알림 설정 조회
    @GetMapping
    public NotificationSettingResponseDto getSettings(
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);

        return notificationSettingService.getSettings(loginUserId);
    }
    
    // 로그인한 사용자의 알림 설정 변경
    @PutMapping
    public NotificationSettingResponseDto updateSettings(
            @RequestBody NotificationSettingResponseDto request,
            HttpSession httpSession
    ) {
        Long loginUserId = getLoginUserId(httpSession);
        
        return notificationSettingService.updateSettings(
                loginUserId, request
        );
    }
    
    // 로그인 세션에서 사용자 ID 가져오기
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
