package com.capstone.backend.service;

import com.capstone.backend.entity.*;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.NotificationRepository;
import com.capstone.backend.repository.NotificationSettingRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final NoteRepository noteRepository;

    // 알림 생성
    @Transactional
    public void createNotification(
            Long receiverId,
            Long senderId,
            Long noteId,
            NotificationType type
    ) {

        // 본인 활동은 알림 생성하지 않음
        if (receiverId.equals(senderId)) {
            return;
        }

        // 수신자의 알림 설정 확인
        NotificationSetting setting = settingRepository
                .findByUser_Id(receiverId)
                .orElse(null);

        // 설정이 없다면 기본값 OFF
        if (setting == null) {
            return;
        }

        boolean enabled = switch (type) {
            case FRIEND_REQUEST -> setting.isFriendRequestEnabled();

            case COMMENT -> setting.isCommentEnabled();

            case LIKE -> setting.isLikeEnabled();
        };

        if (!enabled) {
            return;
        }

        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "알림 수신자를 찾을 수 없습니다."
                        )
                );

        User sender = userRepository.findById(senderId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "알림 발신자를 찾을 수 없습니다."
                        )
                );

        Notification notification = new Notification();

        notification.setReceiver(receiver);
        notification.setSender(sender);
        notification.setType(type);
        notification.setRead(false);

        // 댓글과 좋아요는 노트 연결
        if (type == NotificationType.COMMENT
                || type == NotificationType.LIKE) {

            if (noteId == null) {
                throw new IllegalArgumentException(
                        "노트 ID가 필요합니다."
                );
            }

            Note note = noteRepository.findById(noteId)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "노트를 찾을 수 없습니다."
                            )
                    );

            notification.setNote(note);
        }
        notificationRepository.save(notification);
    }

    // 내 알림 목록 조회
    @Transactional(readOnly = true)
    public List<NotificationResponseDto> getNotifications(
            Long userId
    ) {
        return notificationRepository
                .findByReceiver_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    // 읽지 않은 알림 개수
    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository
                .countByReceiver_IdAndIsReadFalse(userId);
    }

    // 알림 읽음 처리
    @Transactional
    public void markAsRead(
            Long notificationId,
            Long userId
    ) {
        Notification notification = getOwnNotification(notificationId, userId);
        
        notification.setRead(true);
    }
    
    // 개별 알림 삭제
    @Transactional
    public void deleteNotification(
            Long notificationId,
            Long userId
    ) {
        Notification notification = getOwnNotification(notificationId, userId);
        
        notificationRepository.delete(notification);
    }
    
    // 본인 알림인지 확인
    private Notification getOwnNotification(
            Long notificationId,
            Long userId
    ) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "알림을 찾을 수 없습니다."
                        )
                );

        // 테스트용 로그
        System.out.println("=== 알림 권한 확인 ===");
        System.out.println("알림 ID: " + notificationId);
        System.out.println("알림 소유자 ID: " + notification.getReceiver().getId());
        System.out.println("로그인 사용자 ID: " + userId);

        if (!notification.getReceiver().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "다름 사용자의 알림에 접근할 수 없습니다."
            );
        }

        return notification;
    }

    // 엔티티 → DTO 변환
    private NotificationResponseDto toDto(
            Notification notification
    ) {

        NotificationResponseDto response = new NotificationResponseDto();

        response.setId(notification.getId());

        response.setSenderId(notification.getSender().getId());

        response.setSenderNickname(notification.getSender().getNickname());

        if (notification.getNote() != null) {
            response.setNoteId(notification.getNote().getId());
            response.setNoteTitle(notification.getNote().getTitle());
        }

        response.setType(notification.getType());
        response.setRead(notification.isRead());
        response.setCreatedAt(notification.getCreatedAt());

        return response;
    }
}
