package com.capstone.backend.dto;

import com.capstone.backend.entity.NoteComment;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class NoteCommentResponseDto {

    private final Long id;
    private final Long noteId;
    private final Long userId;
    private final String nickname;
    private final String content;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
    private final boolean editable;

    public NoteCommentResponseDto(
            NoteComment comment,
            Long loginUserId
    ) {
        this.id = comment.getId();
        this.noteId = comment.getNote().getId();
        this.userId = comment.getUser().getId();
        this.nickname = comment.getUser().getNickname();
        this.content = comment.getContent();
        this.createdAt = comment.getCreatedAt();
        this.updatedAt = comment.getUpdatedAt();

        // 로그인 사용자가 댓글 작성자인지 확인
        this.editable = this.userId.equals(loginUserId);
    }

}
