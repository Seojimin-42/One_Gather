package com.capstone.backend.controller;

import com.capstone.backend.dto.FriendResponseDto;
import com.capstone.backend.dto.FriendSearchResponseDto;
import com.capstone.backend.service.FriendService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/friends")
@RequiredArgsConstructor
public class FriendController {

    private final FriendService friendService;

    // 친구 요청 보내기
    @PostMapping("/requests/{receiverId}")
    public ResponseEntity<String> sendFriendRequest(
            @PathVariable Long receiverId,
            HttpSession httpsession
    ) {

        Long requesterId =
                (Long) httpsession.getAttribute("loginUserId");

        if (requesterId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        friendService.sendFriendRequest(
                requesterId,
                receiverId
        );

        return ResponseEntity.ok(
                "친구 요청을 보냈습니다."
        );
    }

    // 받은 친구 요청 목록 조회
    @GetMapping("/requests")
    public ResponseEntity<List<FriendResponseDto>> getReceivedFriendRequests(
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        return ResponseEntity.ok(
                friendService.getReceivedFriendRequests(userId)
        );
    }

    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<String> acceptFriendRequest(
            @PathVariable Long requestId,
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        friendService.acceptFriendRequest(
                requestId,
                userId
        );

        return ResponseEntity.ok(
                "친구 요청을 수락했습니다."
        );
    }

    @DeleteMapping("/requests/{requestId}/reject")
    public ResponseEntity<String> rejectFriendRequest(
            @PathVariable Long requestId,
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        friendService.rejectFriendRequest(
                requestId,
                userId
        );

        return ResponseEntity.ok(
                "친구 요청을 거절했습니다."
        );
    }

    @GetMapping
    public ResponseEntity<List<FriendResponseDto>> getFriendList(
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        return ResponseEntity.ok(
                friendService.getFriendList(userId)
        );
    }

    @DeleteMapping("/{friendUserId}")
    public ResponseEntity<String> removeFriend(
            @PathVariable Long friendUserId,
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        friendService.removeFriend(
                userId,
                friendUserId
        );

        return ResponseEntity.ok(
                "친구를 해제했습니다."
        );
    }

    @GetMapping("/count")
    public ResponseEntity<Long> getFriendCount(
            HttpSession httpSession
    ) {

        Long userId =
                (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        return ResponseEntity.ok(
                friendService.getFriendCount(userId)
        );
    }

    @GetMapping("/search")
    public ResponseEntity<List<FriendSearchResponseDto>> searchUsers(
            @RequestParam String keyword,
            HttpSession httpSession
    ) {

        Long userId = (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        return ResponseEntity.ok(
                friendService.searchUsers(
                        userId,
                        keyword
                )
        );
    }

    @DeleteMapping("/requests/{receiverId}")
    public ResponseEntity<String> cancelFriendRequest(
            @PathVariable Long receiverId,
            HttpSession httpSession
    ) {

        Long userId = (Long) httpSession.getAttribute("loginUserId");

        if (userId == null) {
            throw new IllegalArgumentException("로그인이 필요합니다.");
        }

        friendService.cancelFriendRequest(userId, receiverId);

        return ResponseEntity.ok(
                "친구 요청을 취소했습니다."
        );
    }
}
