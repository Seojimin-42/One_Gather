package com.capstone.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "notification_settings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_notification_settings_user",
                        columnNames = {"user_id"}
                )
        }
)
@Getter
@Setter
public class NotificationSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 알림 설정을 소유한 사용자
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 친구 요청 알림 ON/OFF
    @Column(name = "friend_request_enabled", nullable = false)
    private boolean friendRequestEnabled = false;

    // 댓글 알림 ON/OFF
    @Column(name = "comment_enabled", nullable = false)
    private boolean commentEnabled = false;

    // 좋아요 알림 ON/OFF
    @Column(name = "like_enabled", nullable = false)
    private boolean likeEnabled = false;
}
