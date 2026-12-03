package com.capstone.backend.service;

import com.capstone.backend.dto.FriendResponseDto;
import com.capstone.backend.dto.FriendSearchResponseDto;
import com.capstone.backend.entity.Friend;
import com.capstone.backend.entity.FriendStatus;
import com.capstone.backend.entity.NotificationType;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.FriendRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FriendService {

    private final FriendRepository friendRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public void sendFriendRequest(Long requesterId, Long receiverId) {

        // 자기 자신에게 친구 요청 금지
        if (requesterId.equals(receiverId)) {
            throw new IllegalArgumentException(
                    "자기 자신에게 친구 요청을 보낼 수 없습니다."
            );
        }

        // 친구 요청을 보내는 사용자 조회
        User requester = userRepository.findById(requesterId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "요청한 사용자를 찾을 수 없습니다."
                        )
                );

        // 친구 요청을 받는 사용자 조회
        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "친구 요청을 받을 사용자를 찾을 수 없습니다."
                        )
                );

        // 두 사용자 사이에 이미 관계가 있는지 확인
        friendRepository.findRelationBetweenUsers(
                requesterId,
                receiverId
        ).ifPresent(friend -> {
            throw new IllegalArgumentException(
                    "이미 친구 요청 중이거나 친구 관계입니다."
            );
        });

        // 친구 요청 생성
        Friend friend = Friend.builder()
                .requester(requester)
                .receiver(receiver)
                .build();

        // DB 저장
        friendRepository.save(friend);

        // 친구 요청을 받은 사용자에게 알림 생성
        notificationService.createNotification(
                receiverId,                         // 친구 요청 수신자
                requesterId,                        // 친구 요청 발신자
                null,                               // 친구 요청은 노트와 무관
                NotificationType.FRIEND_REQUEST     // 친구 요청 알림
        );
    }

    public List<FriendResponseDto> getReceivedFriendRequests(Long receiverId) {

        return friendRepository
                .findByReceiver_IdAndStatusOrderByCreatedAtDesc(
                        receiverId,
                        FriendStatus.PENDING
                )
                .stream()
                .map(FriendResponseDto::new)
                .toList();
    }

    // 친구 요청 수락기능
    public void acceptFriendRequest(Long requestId, Long userId) {

        Friend friend = friendRepository.findById(requestId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                               "친구 요청을 찾을 수 없습니다."
                        )
                );

        // 현재 로그인한 사용자가 실제 요청 수신자인지 확인
        if (!friend.getReceiver().getId().equals(userId)) {
            throw new IllegalArgumentException(
                    "친구 요청을 수락할 권한이 없습니다."
            );
        }

        // 이미 처리된 요청인지 확인
        if (friend.getStatus() != FriendStatus.PENDING) {
            throw new IllegalArgumentException(
                    "이미 처리된 친구 요청입니다."
            );
        }

        friend.setStatus(FriendStatus.ACCEPTED);

        // DB 저장
        friendRepository.save(friend);
    }

    // 친구 요청 거절 기능
    public void rejectFriendRequest(Long requestId, Long userId) {

        Friend friend = friendRepository.findById(requestId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "친구 요청을 찾을 수 없습니다."
                        )
                );

        // 현재 로그인한 사용자가 실제 요청 수신자인지 확인
        if (!friend.getReceiver().getId().equals(userId)) {
            throw new IllegalArgumentException(
                    "친구 요청을 거절할 권한이 없습니다."
            );
        }

        // 아직 대기 중인 요청인지 확인
        if (friend.getStatus() != FriendStatus.PENDING) {
            throw new IllegalArgumentException(
                    "이미 처리된 친구 요청입니다."
            );
        }
        
        // DB 삭제
        friendRepository.delete(friend);
    }

    // 친구 목록 조회
    public List<FriendResponseDto> getFriendList(Long userId) {

        return friendRepository
                .findFriendsByUserIdAndStatus(
                        userId,
                        FriendStatus.ACCEPTED
                )
                .stream()
                .map(friend -> {
                    User friendUser;

                    if (friend.getRequester().getId().equals(userId)) {
                        friendUser = friend.getReceiver();
                    } else {
                        friendUser = friend.getRequester();
                    }

                    return new FriendResponseDto(
                            friend.getId(),
                            friendUser.getId(),
                            friendUser.getNickname(),
                            friendUser.getEmail()
                    );
                })
                .toList();
    }

    // 친구 해제 기능
    public void removeFriend(Long userId, Long friendUserId) {

        Friend friend = friendRepository
                .findRelationBetweenUsers(
                        userId,
                        friendUserId
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "친구 관계를 찾을 수 없습니다."
                        )
                );

        if (friend.getStatus() != FriendStatus.ACCEPTED) {
            throw new IllegalArgumentException(
                    "친구 관계가 아닙니다."
            );
        }
        
        // DB 삭제
        friendRepository.delete(friend);
    }

    // 친구 수 조회
    public long getFriendCount(Long userId) {

        return friendRepository.countFriendsByUserIdAndStatus(
                userId,
                FriendStatus.ACCEPTED
        );
    }

    // 친구 검색 기능
    public List<FriendSearchResponseDto> searchUsers(Long loginUserId, String keyword) {

        // 검색어가 비어 있으면 빈 목록 반환
        if (keyword == null || keyword.trim().isEmpty()) {
            return List.of();
        }

        String searchKeyword = keyword.trim();

        // 닉네임 또는 이메일로 사용자 검색
        List<User> users =
                userRepository.findByNicknameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        searchKeyword,
                        searchKeyword
                );

        List<FriendSearchResponseDto> result = new ArrayList<>();

        for (User user : users) {

            // 자기 자신은 검색 결과에서 제외
            if (user.getId().equals(loginUserId)) {
                continue;
            }

            String status = "NONE";

            // 현재 로그인 사용자와 검색된 사용자 사이의 관계 확인
            Friend relation = friendRepository.findRelationBetweenUsers(loginUserId, user.getId())
                    .orElse(null);

            if (relation != null) {

                if (relation.getStatus() == FriendStatus.ACCEPTED) {

                    status = "ACCEPTED";

                } else if (relation.getStatus() == FriendStatus.PENDING) {

                    // 내가 친구 요청을 보낸 경우
                    if (relation.getRequester().getId().equals(loginUserId)) {
                        status = "REQUESTED";

                    // 상대방이 나에게 친구 요청을 보낸 경우
                    } else {
                        status = "RECEIVED";
                    }
                }
            }

            result.add(
                    new FriendSearchResponseDto(
                            user.getId(),
                            user.getNickname(),
                            user.getEmail(),
                            status
                    )
            );
        }

        return result;
    }

    // 친구 요청 취소
    public void cancelFriendRequest(Long requesterId, Long receiverId) {

        Friend friend = friendRepository.findByRequester_IdAndReceiver_Id(requesterId, receiverId)
                .orElseThrow(() -> new IllegalArgumentException("친구 요청을 찾을 수 없습니다."));

        // 내가 보낸 대기 중 요청인지 확인
        if (friend.getStatus() != FriendStatus.PENDING) {
             throw new IllegalArgumentException(
                     "취소할 수 있는 친구 요청이 아닙니다."
             );
        }
         
        // DB 삭제
        friendRepository.delete(friend);
    }
}
