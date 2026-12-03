package com.capstone.backend.service;

import com.capstone.backend.dto.NoteCommentRequestDto;
import com.capstone.backend.dto.NoteCommentResponseDto;
import com.capstone.backend.entity.Note;
import com.capstone.backend.entity.NoteComment;
import com.capstone.backend.entity.NotificationType;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.NoteCommentRepository;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NoteCommentService {

    private final NoteCommentRepository noteCommentRepository;
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;
    private final NoteService noteService;
    private final NotificationService notificationService;

    // 댓글 작성
    @Transactional
    public NoteCommentResponseDto createComment(
            Long noteId,
            Long loginUserId,
            NoteCommentRequestDto requestDto
    ) {
        Note note = getAccessibleNote(noteId, loginUserId);

        String content = validateContent(requestDto);

        User user = userRepository.findById(loginUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException("사용자를 찾을 수 없습니다.")
                );

        NoteComment comment = new NoteComment();

        comment.setNote(note);
        comment.setUser(user);
        comment.setContent(content);

        NoteComment savedComment = noteCommentRepository.save(comment);

        // 댓글 작성 시 노트 소유자에게 알림 생성
        notificationService.createNotification(
                note.getUser().getId(),     // 알림 수신자
                loginUserId,                // 댓글 작성자
                noteId,                     // 댓글이 작성된 노트
                NotificationType.COMMENT    // 댓글 알림 유형
        );

        return new NoteCommentResponseDto(savedComment, loginUserId);
    }
    
    // 댓글 목록 조회
    @Transactional(readOnly = true)
    public List<NoteCommentResponseDto> getComments(
            Long noteId,
            Long loginUserId
    ) {
        getAccessibleNote(noteId, loginUserId);

        return noteCommentRepository
                .findByNote_IdOrderByCreatedAtAsc(noteId)
                .stream()
                .map(comment ->
                        new NoteCommentResponseDto(comment, loginUserId)
                )
                .toList();
    }

    // 댓글 수정
    @Transactional
    public NoteCommentResponseDto updateComment(
            Long noteId,
            Long commentId,
            Long loginUserId,
            NoteCommentRequestDto requestDto
    ) {
        getAccessibleNote(noteId, loginUserId);

        NoteComment comment = findComment(noteId, commentId);

        checkCommentOwner(comment, loginUserId);

        // 댓글 내용 수정
        comment.setContent(validateContent(requestDto));
        
        // DB에 변경 사항 즉시 반영
        NoteComment updatedComment = noteCommentRepository.saveAndFlush(comment);

        // @Transactional에 의해 변경 사항이 자동 저장됨 (수정된 댓글 정보 반환)
        return new NoteCommentResponseDto(comment, loginUserId);
    }

    // 댓글 삭제
    @Transactional
    public void deleteComment(
            Long noteId,
            Long commentId,
            Long loginUserId
    ) {
        getAccessibleNote(noteId, loginUserId);

        NoteComment comment = findComment(noteId, commentId);

        checkCommentOwner(comment, loginUserId);

        noteCommentRepository.delete(comment);
    }
    
    // 노트 접근 권한 확인
    private Note getAccessibleNote(Long noteId, Long loginUserId) {

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException("노트를 찾을 수 없습니다.")
                );

        if (note.isDeleted()) {
            throw new IllegalArgumentException(
                    "휴지통에 있는 노트에는 댓글을 사용할 수 없습니다."
            );
        }
        
        // 기존 노트 조회 권한 로직 재사용
        noteService.getVisibleNote(
                loginUserId,
                note.getUser().getId(),
                noteId
        );
        
        return note;
    }
    
    // 댓글 조회 및 노트 일치 여부 확인
    private NoteComment findComment(Long noteId, Long commentId) {

        NoteComment comment = noteCommentRepository
                .findById(commentId)
                .orElseThrow(() ->
                        new IllegalArgumentException("댓글을 찾을 수 없습니다.")
                );

        if (!comment.getNote().getId().equals(noteId)) {
            throw new IllegalArgumentException(
                    "해당 노트의 댓글이 아닙니다."
            );
        }

        return comment;
    }

    // 댓글 작성자 확인
    private void checkCommentOwner(NoteComment comment, Long loginUserId) {

        if (!comment.getUser().getId().equals(loginUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "본인이 작성한 댓글만 수정하거나 삭제할 수 있습니다."
            );
        }
    }

    // 댓글 내용 검증
    private String validateContent(NoteCommentRequestDto requestDto) {

        if (requestDto == null
                || requestDto.getContent() == null
                || requestDto.getContent().isBlank()) {

            throw new IllegalArgumentException(
                    "댓글 내용을 입력해주세요."
            );
        }

        String content = requestDto.getContent().trim();

        if (content.length() > 1000) {
            throw new IllegalArgumentException(
                    "댓글은 1000자 이하로 작성해주세요."
            );
        }

        return content;
    }
}
