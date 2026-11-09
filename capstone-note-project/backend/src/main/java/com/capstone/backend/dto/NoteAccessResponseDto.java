package com.capstone.backend.dto;

import com.capstone.backend.entity.NoteAccess;
import com.capstone.backend.entity.NotePermission;
import lombok.Getter;

@Getter
public class NoteAccessResponseDto {

    private Long userId;
    private String nickname;
    private String email;
    private NotePermission permission;

    public NoteAccessResponseDto(NoteAccess noteAccess) {
        this.userId = noteAccess.getUser().getId();
        this.nickname = noteAccess.getUser().getNickname();
        this.email = noteAccess.getUser().getEmail();
        this.permission = noteAccess.getPermission();
    }
}
