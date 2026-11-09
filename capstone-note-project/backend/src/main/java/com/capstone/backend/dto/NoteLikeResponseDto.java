package com.capstone.backend.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NoteLikeResponseDto {

    private Long noteId;

    private long likeCount;

    private boolean liked;
}
