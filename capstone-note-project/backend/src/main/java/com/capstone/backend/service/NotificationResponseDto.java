package com.capstone.backend.service;

import com.capstone.backend.entity.NotificationType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class NotificationResponseDto {

    private Long id;

    private Long senderId;
    private String senderNickname;

    private Long noteId;
    private String noteTitle;

    private NotificationType type;

    private boolean isRead;

    private LocalDateTime createdAt;
}
