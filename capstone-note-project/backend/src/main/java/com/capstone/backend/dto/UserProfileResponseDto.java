package com.capstone.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class UserProfileResponseDto {

    private Long userId;
    private String nickname;
    private String email;
    private long friendCount;
    private long noteCount;
}
