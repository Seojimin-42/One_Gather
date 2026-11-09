package com.capstone.backend.dto;

import com.capstone.backend.entity.Friend;
import lombok.Getter;

@Getter
public class FriendResponseDto {

    private Long requestId;
    private Long userId;
    private String nickname;
    private String email;

    public FriendResponseDto(Friend friend) {
        this.requestId = friend.getId();
        this.userId = friend.getRequester().getId();
        this.nickname = friend.getRequester().getNickname();
        this.email = friend.getRequester().getEmail();
    }

    public FriendResponseDto(Long requestId, Long userId, String nickname, String email) {
        this.requestId = requestId;
        this.userId = userId;
        this.nickname = nickname;
        this.email = email;
    }
}
