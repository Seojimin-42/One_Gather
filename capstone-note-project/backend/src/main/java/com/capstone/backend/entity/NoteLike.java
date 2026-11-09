package com.capstone.backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "note_likes",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_note_likes_note_user",
                        columnNames = {"note_id", "user_id"}
                )
        }
)
@Getter
@Setter
public class NoteLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // N:1 관계 (좋아요 N개 : 노트 1개)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "note_id", nullable = false)
    private Note note;

    // N:1 관계 (좋아요 N개 : 사용자 1명)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist // DB에 처음 저장되기 직전 실행
    public void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
