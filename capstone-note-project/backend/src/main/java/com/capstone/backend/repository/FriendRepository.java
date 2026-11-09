package com.capstone.backend.repository;

import com.capstone.backend.entity.Friend;
import com.capstone.backend.entity.FriendStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendRepository extends JpaRepository<Friend, Long> {

    // A가 B에게 보낸 친구 요청/친구 관계 조회
    Optional<Friend> findByRequester_IdAndReceiver_Id(
            Long requesterId,
            Long receiverId
    );

    // 내가 받은 친구 요청 목록 조회
    List<Friend> findByReceiver_IdAndStatusOrderByCreatedAtDesc(
            Long receiverId,
            FriendStatus status
    );

    // 두 사용자 사이에 친구 요청 또는 친구 관계가 있는지 확인
    @Query("""
            SELECT f
            FROM Friend f
            WHERE (f.requester.id = :userId1 AND f.receiver.id = :userId2)
               OR (f.requester.id = :userId2 AND f.receiver.id = :userId1)
            """)
    Optional<Friend> findRelationBetweenUsers(
            @Param("userId1") Long userId1,
            @Param("userId2") Long userId2
    );

    // 특정 사용자의 친구 목록 조회
    @Query("""
            SELECT f
            FROM Friend f
            WHERE f.status = :status
              AND (f.requester.id = :userId OR f.receiver.id = :userId)
            ORDER BY f.createdAt DESC
            """)
    List<Friend> findFriendsByUserIdAndStatus(
            @Param("userId") Long userId,
            @Param("status") FriendStatus status
    );

    // 친구 수 조회
    @Query("""
            SELECT COUNT(f)
            FROM Friend f
            WHERE f.status = :status
              AND (f.requester.id = :userId OR f.receiver.id = :userId)
            """)
    long countFriendsByUserIdAndStatus(
            @Param("userId") Long userId,
            @Param("status") FriendStatus status
    );
}
