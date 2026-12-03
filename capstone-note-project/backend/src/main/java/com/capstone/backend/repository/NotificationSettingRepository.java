package com.capstone.backend.repository;

import com.capstone.backend.entity.NotificationSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

    // 특정 사용자의 알림 설정 조회
    Optional<NotificationSetting> findByUser_Id(Long userId);

    // 특정 사용자에게 알림 설정이 있는지 확인
    boolean existsByUser_Id(Long userId);
}
