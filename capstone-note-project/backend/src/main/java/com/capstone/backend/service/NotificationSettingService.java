package com.capstone.backend.service;

import com.capstone.backend.dto.NotificationSettingResponseDto;
import com.capstone.backend.entity.NotificationSetting;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.NotificationSettingRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationSettingService {

    private final NotificationSettingRepository settingRepository;
    private final UserRepository userRepository;

    // 알림 설정 조회
    @Transactional(readOnly = true)
    public NotificationSettingResponseDto getSettings(Long userId) {

        NotificationSetting setting = settingRepository
                .findByUser_Id(userId)
                .orElse(null);

        if (setting == null) {
            // 최초 조회 시 기본값은 모두 OFF
            return new NotificationSettingResponseDto();
        }

        return toDto(setting);
    }

    // 알림 설정 변경
    @Transactional
    public NotificationSettingResponseDto updateSettings(
            Long userId,
            NotificationSettingResponseDto request
    ) {

        NotificationSetting setting = settingRepository
                .findByUser_Id(userId)
                .orElseGet(() -> {

                    User user = userRepository.findById(userId)
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "사용자를 찾을 수 없습니다."
                                    )
                            );

                    NotificationSetting newSetting = new NotificationSetting();

                    newSetting.setUser(user);

                    return newSetting;
                });

        setting.setFriendRequestEnabled(
                request.isFriendRequestEnabled()
        );

        setting.setCommentEnabled(
                request.isCommentEnabled()
        );

        setting.setLikeEnabled(
                request.isLikeEnabled()
        );

        settingRepository.save(setting);

        return toDto(setting);
    }

    // 엔티티를 DTO로 변환
    private NotificationSettingResponseDto toDto(
            NotificationSetting setting
    ) {

        NotificationSettingResponseDto response = new NotificationSettingResponseDto();

        response.setFriendRequestEnabled(setting.isFriendRequestEnabled());

        response.setCommentEnabled(setting.isCommentEnabled());

        response.setLikeEnabled(setting.isLikeEnabled());

        return response;
    }
}
