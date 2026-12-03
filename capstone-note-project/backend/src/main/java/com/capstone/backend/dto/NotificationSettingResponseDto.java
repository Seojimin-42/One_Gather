package com.capstone.backend.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NotificationSettingResponseDto {

    private boolean friendRequestEnabled;
    private boolean commentEnabled;
    private boolean likeEnabled;
}
