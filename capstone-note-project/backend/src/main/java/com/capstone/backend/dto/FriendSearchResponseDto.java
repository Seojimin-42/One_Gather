package com.capstone.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class FriendSearchResponseDto {

    private Long userId;
    private String nickname;
    private String email;
    private String status;
}
