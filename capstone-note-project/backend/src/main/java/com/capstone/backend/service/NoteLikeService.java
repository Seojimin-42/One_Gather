package com.capstone.backend.service;

import com.capstone.backend.dto.NoteLikeResponseDto;
import com.capstone.backend.entity.Note;
import com.capstone.backend.entity.NoteLike;
import com.capstone.backend.entity.NotificationType;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.NoteLikeRepository;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NoteLikeService {

    private final NoteLikeRepository noteLikeRepository;
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;
    private final NoteService noteService;
    private final NotificationService notificationService;

    // 좋아요 등록 또는 취소
    @Transactional
    public NoteLikeResponseDto toggleLike(Long noteId, Long userId) {

        Note note = getAccessibleNote(noteId, userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("사용자를 찾을 수 없습니다.")
                );

        noteLikeRepository.findByNote_IdAndUser_Id(noteId, userId)
                .ifPresentOrElse(
                        // 좋아요가 이미 존재하면 취소
                        noteLikeRepository::delete,
                        // 좋아요가 없다면 새로 등록
                        () -> {
                            NoteLike noteLike = new NoteLike();
                            noteLike.setNote(note);
                            noteLike.setUser(user);
                            noteLikeRepository.save(noteLike);
                            
                            // 좋아요 등록 시 노트 소유자에게 알림 생성
                            notificationService.createNotification(
                                    note.getUser().getId(),
                                    userId,
                                    noteId,
                                    NotificationType.LIKE
                            );
                        }
                );

        return getLikeStatus(noteId, userId);
    }

    // 좋아요 개수 및 현재 사용자의 좋아요 여부 조회
    @Transactional(readOnly = true)
    public NoteLikeResponseDto getLikeStatus(Long noteId, Long userId) {

        getAccessibleNote(noteId, userId);

        NoteLikeResponseDto response = new NoteLikeResponseDto();

        response.setNoteId(noteId);
        response.setLikeCount(
                noteLikeRepository.countByNote_Id(noteId)
        );
        response.setLiked(
                noteLikeRepository.existsByNote_IdAndUser_Id(noteId, userId)
        );

        return response;
    }
    
    // 노트 접근 권한 확인
    private Note getAccessibleNote(Long noteId, Long userId) {

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException("노트를 찾을 수 없습니다.")
                );

        if (note.isDeleted()) {
            throw new IllegalArgumentException(
                    "휴지통에 있는 노트에는 좋아요를 사용할 수 없습니다."
            );
        }
        
        // 기존 노트 조회 권한 로직 재사용
        noteService.getVisibleNote(
                userId,
                note.getUser().getId(),
                noteId
        );

        return note;
    }
}