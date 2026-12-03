package com.capstone.backend.repository;

import com.capstone.backend.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // 로그인한 사용자의 알림을 최신순으로 조회
    List<Notification> findByReceiver_IdOrderByCreatedAtDesc(Long receiverId);

    // 읽지 않은 알림 개수 조회
    long countByReceiver_IdAndIsReadFalse(Long receiverId);

    // 특정 사용자의 알림인지 확인
    boolean existsByIdAndReceiver_Id(Long notificationId, Long receiverId);

    // 노트 영구 삭제 시 관련 알림 정리
    void deleteByNote_Id(Long noteId);
}
