package com.capstone.backend.service;

import com.capstone.backend.dto.NoteAccessResponseDto;
import com.capstone.backend.dto.NoteImageIndexEvent;
import com.capstone.backend.dto.NoteRequestDto;
import com.capstone.backend.dto.NoteResponseDto;
import com.capstone.backend.entity.*;
import com.capstone.backend.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.*;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class NoteService {

    private final NoteRepository noteRepository;
    private final ShelfIndexRepository shelfIndexRepository;
    private final UserRepository userRepository;
    private final FriendRepository friendRepository;
    private final NoteAccessRepository noteAccessRepository;
    private final NoteCommentRepository noteCommentRepository;

    private final CloudinaryService cloudinaryService;
    private final ImageVectorService imageVectorService;

    private final VectorStore vectorStore;

    private final ApplicationEventPublisher eventPublisher;

    // DB에서 노트 전체 조회
    public List<NoteResponseDto> getAllNotes(Long userId) {
        return noteRepository
                .findByUser_IdAndDeletedFalseOrderByUpdatedAtDesc(userId)
                .stream()
                .map(NoteResponseDto::new)
                .toList();
    }

    // 다른 사용자의 공개 가능한 노트 조회
    public List<NoteResponseDto> getVisibleNotes(
            Long loginUserId,
            Long targetUserId
    ) {

        // 조회 대상 사용자가 실제로 존재하는지 확인
        userRepository.findById(targetUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."
                        )
                );

        List<NoteVisibility> visibilities;

        // 자기 자신의 메인페이지를 조회하는 경우
        if (loginUserId.equals(targetUserId)) {

            visibilities = List.of(
                    NoteVisibility.PRIVATE,
                    NoteVisibility.FRIENDS,
                    NoteVisibility.PUBLIC
            );
        } else {

            boolean isFriend = friendRepository
                    .findRelationBetweenUsers(
                            loginUserId,
                            targetUserId
                    )
                    .map(friend ->
                            friend.getStatus() == FriendStatus.ACCEPTED
                    )
                    .orElse(false);

            if (isFriend) {

                visibilities = List.of(
                        NoteVisibility.FRIENDS,
                        NoteVisibility.PUBLIC
                );

            } else {
                visibilities = List.of(
                        NoteVisibility.PUBLIC
                );
            }
        }

        return noteRepository
                .findByUser_IdAndDeletedFalseAndVisibilityInOrderByUpdatedAtDesc(
                        targetUserId,
                        visibilities
                )
                .stream()
                .map(NoteResponseDto::new)
                .toList();
    }

    // 특정 id의 노트 1개 조회, 없으면 예외 발생
    public NoteResponseDto getNoteById(Long id, Long userId) {
        Note note = noteRepository
                .findByIdAndUser_Id(id, userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "해당 노트가 없거나 접근 권한이 없습니다."
                        )
                );

        if(note.isDeleted()) {
            throw new IllegalArgumentException(
                    "휴지통에 있는 노트입니다."
            );
        }

        return new NoteResponseDto(note, NotePermission.OWNER);
    }

    // 프론트에서 받은 제목, 내용을 새 엔티티에 넣고 DB 저장 후 결과 반환
    public NoteResponseDto createNote(NoteRequestDto requestDto, Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."
                        )
                );

        Note note = new Note();

        note.setUser(user);

        note.setTitle(requestDto.getTitle());
        note.setContent(requestDto.getContentHtml());
        note.setTemplateId(requestDto.getTemplateId());
        note.setPagesJson(serializePages(requestDto));

        note.setCoverImageUrl(requestDto.getCoverImageUrl());
        note.setCoverStoragePath(requestDto.getCoverStoragePath());

        note.setCoverColor(
                requestDto.getCoverColor() != null ? requestDto.getCoverColor() : "#3E4A3E"
        );

        note.setCoverOpacity(
                requestDto.getCoverOpacity() != null ? requestDto.getCoverOpacity() : 100
        );

        note.setCoverImagePublicId(requestDto.getCoverImagePublicId());

        note.setTitleHidden(
                requestDto.getTitleHidden() != null ? requestDto.getTitleHidden() : false
        );

        Note savedNote = noteRepository.save(note);

        saveNoteVector(savedNote);
        
        // 노트 저장 후 이미지 인덱싱 이벤트 발행
        eventPublisher.publishEvent(
                new NoteImageIndexEvent(
                        savedNote.getId(),
                        savedNote.getPagesJson()
                )
        );

        return new NoteResponseDto(savedNote, NotePermission.OWNER);
    }

    // id로 기존 노트 찾고 제목, 내용 변경 후 다시 저장
    public NoteResponseDto updateNote(Long id, Long userId, NoteRequestDto requestDto) {
        Note note = noteRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        NotePermission permission = getNotePermission(userId, note);

        if (permission != NotePermission.OWNER && permission != NotePermission.EDITOR) {
            throw new IllegalArgumentException("이 노트를 수정할 권한이 없습니다.");
        }

        String oldTitle = note.getTitle();
        String oldContent = note.getContent();

        String oldPublicId = note.getCoverImagePublicId();
        String newPublicId = requestDto.getCoverImagePublicId();

        boolean removeCoverImage =
                Boolean.TRUE.equals(requestDto.getRemoveCoverImage());

        boolean hasNewCoverImage =
                requestDto.getCoverImageUrl() != null ||
                        requestDto.getCoverImagePublicId() != null;

        // 사용자가 표지 이미지를 명시적으로 제거한 경우
        if (removeCoverImage) {
            deleteCoverImageSafely(oldPublicId);

            note.setCoverImageUrl(null);
            note.setCoverImagePublicId(null);
            note.setCoverStoragePath(null);

        // 새로운 표지 이미지를 등록하거나 변경한 경우
        } else if (hasNewCoverImage) {
            if (oldPublicId != null && !oldPublicId.equals(newPublicId)) {
                deleteCoverImageSafely(oldPublicId);
            }

            note.setCoverImageUrl(requestDto.getCoverImageUrl());
            note.setCoverImagePublicId(newPublicId);

            if (requestDto.getCoverStoragePath() != null) {
                note.setCoverStoragePath(requestDto.getCoverStoragePath());
            }
        }

        if (requestDto.getTitle() != null) {
            note.setTitle(requestDto.getTitle());
        }

        if (requestDto.getContentHtml() != null) {
            note.setContent(requestDto.getContentHtml());
        }

        if (requestDto.getTemplateId() != null) {
            note.setTemplateId(requestDto.getTemplateId());
        }

        if (requestDto.getPages() != null) {
            note.setPagesJson(serializePages(requestDto));
        }

        if (requestDto.getCoverStoragePath() != null) {
            note.setCoverStoragePath(requestDto.getCoverStoragePath());
        }

        if (requestDto.getCoverColor() != null) {
            note.setCoverColor(requestDto.getCoverColor());
        }

        if (requestDto.getCoverOpacity() != null) {
            note.setCoverOpacity(requestDto.getCoverOpacity());
        }

        if (requestDto.getTitleHidden() != null) {
            note.setTitleHidden(requestDto.getTitleHidden());
        }

        if (requestDto.getLastEditedPage() != null) {
            note.setLastEditedPage(requestDto.getLastEditedPage());
        }

        if (requestDto.getShelfIndexId() != null) {
            ShelfIndex shelfIndex = shelfIndexRepository.findById(requestDto.getShelfIndexId())
                    .orElseThrow(() -> new IllegalArgumentException("인덱스가 없습니다."));
            note.setShelfIndex(shelfIndex);
        }

        Note updatedNote = noteRepository.save(note);

        boolean vectorNeedsUpdate =
                !Objects.equals(oldTitle, updatedNote.getTitle())
                || !Objects.equals(oldContent, updatedNote.getContent());

        if (vectorNeedsUpdate) {
            deleteNoteVector(updatedNote.getId(), updatedNote.getUser().getId());
            saveNoteVector(updatedNote);
        }
        
        // 페이지 정보가 전달되었을 때 이미지 인덱싱
        if (requestDto.getPages() != null) {

            eventPublisher.publishEvent(
                    new NoteImageIndexEvent(
                            updatedNote.getId(),
                            updatedNote.getPagesJson()
                    )
            );
        }

        return new NoteResponseDto(updatedNote);
    }

    // 노트 제목 변경
    @Transactional
    public NoteResponseDto updateNoteTitle(Long id, Long userId, String title) {

        Note note = noteRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("노트를 찾을 수 없습니다."));

        // 노트 접근 권한 확인
        NotePermission permission = getNotePermission(userId, note);

        if (permission != NotePermission.OWNER && permission != NotePermission.EDITOR) {
            throw new IllegalArgumentException("노트 제목을 변경할 권한이 없습니다.");
        }

        if (note.isDeleted()) {
            throw new IllegalArgumentException("휴지통에 있는 노트입니다.");
        }

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("노트 제목이 비어있습니다.");
        }

        title = title.trim();

        if (title.length() > 255) {
            throw new IllegalArgumentException("노트 제목은 255자 이하여야 합니다.");
        }

        String oldTitle = note.getTitle();

        note.setTitle(title);

        Note updatedNote = noteRepository.save(note);

        // 노트 제목이 변경된 경우 벡터 저장소 갱신
        if (!Objects.equals(oldTitle, updatedNote.getTitle())) {
            deleteNoteVector(updatedNote.getId(), updatedNote.getUser().getId());
            saveNoteVector(updatedNote);
        }

        return new NoteResponseDto(updatedNote, permission);
    }

    // id로 노트 찾고 삭제
    public void deleteNote(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        note.setDeleted(true);
        note.setDeletedAt(LocalDateTime.now());
        noteRepository.save(note);

        deleteNoteVector(id, userId);
    }

    // 휴지통에 있는 노트 목록 조회
    public List<NoteResponseDto> getDeletedNotes(Long userId) {
        return noteRepository
                .findByUser_IdAndDeletedTrue(userId)
                .stream()
                .map(NoteResponseDto::new)
                .toList();
    }

    // 휴지통에 았는 노트 복구
    public NoteResponseDto restoreNote(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        if (note.getDeletedAt() != null) {
            LocalDateTime expireAt = note.getDeletedAt().plusDays(30);

            if (!expireAt.isAfter(LocalDateTime.now())) {
                throw new IllegalStateException("만료된 노트는 복구할 수 없습니다.");
            }
        }

        note.setDeleted(false);
        note.setDeletedAt(null);

        Note restoredNote = noteRepository.save(note);

        saveNoteVector(restoredNote);

        return new NoteResponseDto(restoredNote);
    }

    // 휴지통에서 완전 삭제
    @Transactional
    public void permanentlyDeleteNote(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        deleteCoverImageSafely(note.getCoverImagePublicId());

        deleteNoteVector(id, userId);

        // 이미지 벡터 전체 삭제
        imageVectorService.deleteAllImageVectors(id);

        // 노트에 연결된 댓글 삭제
        noteCommentRepository.deleteByNote_Id(id);

        noteRepository.delete(note);
    }

    // 휴지통 전체 비우기
    @Transactional
    public void permanentlyDeleteAllTrashNotes(Long userId) {
        List<Note> deletedNotes = noteRepository.findByUser_IdAndDeletedTrue(userId);

        if (deletedNotes.isEmpty()) {
            return;
        }

        for (Note note : deletedNotes) {
            deleteCoverImageSafely(note.getCoverImagePublicId());
            deleteNoteVector(note.getId(), userId);

            // 이미지 벡터 전체 삭제
            imageVectorService.deleteAllImageVectors(note.getId());

            // 댓글 전체 삭제
            noteCommentRepository.deleteByNote_Id(note.getId());
        }

        noteRepository.deleteAll(deletedNotes);
    }

    // Cloudinary 이미지 삭제 (null 안전 + 다른 노트가 같은 이미지를 쓰고 있으면 보존 + 외부 API 에러로 인한 트랜잭션 롤백 방지)
    private void deleteCoverImageSafely(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }

        // 다른 노트가 같은 이미지를 쓰고 있는지 체크
        // 이 메서드는 노트가 DB에서 삭제되기 "전"에 호출되므로,
        // count가 1보다 크면 = 자기 자신 + 다른 노트가 1개 이상 같이 쓰는 중
        long usageCount = noteRepository.countByCoverImagePublicId(publicId);
        if (usageCount > 1) {
            System.out.println("Cloudinary 이미지 보존: " + publicId + " (사용 중인 노트 " + usageCount + "개)");
            return;
        }

        try {
            cloudinaryService.deleteImage(publicId);
        } catch (Exception e) {
            // Cloudinary 실패해도 DB 삭제는 진행
            System.err.println("Cloudinary 이미지 삭제 실패: " + publicId + " - " + e.getMessage());
        }
    }

    public String createShareLink(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        if (note.getShareId() == null || note.getShareId().isBlank()) {
            note.setShareId(UUID.randomUUID().toString().replace("-", ""));
        }

        note.setShared(true);
        noteRepository.save(note);

        return note.getShareId();
    }

    public NoteResponseDto getSharedNote(String shareId) {
        Note note = noteRepository.findByShareIdAndSharedTrueAndDeletedFalse(shareId)
                .orElseThrow(() -> new IllegalArgumentException("공유된 노트를 찾을 수 없습니다."));

        return new NoteResponseDto(note);
    }

    public void disableShare(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        note.setShared(false);
        noteRepository.save(note);
    }

    public void updateLastViewedAt(Long id, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        note.setLastViewedAt(LocalDateTime.now());
        noteRepository.save(note);
    }

    public void updateViewInfo(Long id, Integer page, Long userId) {
        Note note = noteRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 노트가 없습니다. id=" + id));

        note.setLastViewedAt(LocalDateTime.now());
        note.setLastViewedPage(page != null ? page : 1);

        noteRepository.save(note);
    }

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void autoDeleteExpiredTrashNotes() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(30);

        List<Note> deletedNotes = noteRepository.findByDeletedTrue();
        List<Note> expiredNotes = new ArrayList<>();

        for (Note note : deletedNotes) {
            if (note.getDeletedAt() != null && note.getDeletedAt().isBefore(cutoff)) {

                deleteCoverImageSafely(note.getCoverImagePublicId());

                deleteNoteVector(note.getId(), note.getUser().getId());

                // 이미지 벡터 전체 삭제
                imageVectorService.deleteAllImageVectors(note.getId());

                // 댓글 전체 삭제
                noteCommentRepository.deleteByNote_Id(note.getId());

                expiredNotes.add(note);
            }
        }

        if (!expiredNotes.isEmpty()) {
            noteRepository.deleteAll(expiredNotes);
        }
    }

    private String serializePages(NoteRequestDto requestDto) {
        try {
            if (requestDto.getPages() == null) {
                return null;
            }

            ObjectMapper objectMapper = new ObjectMapper();
            return objectMapper.writeValueAsString(requestDto.getPages());
        } catch (Exception e) {
            throw new IllegalArgumentException("페이지 데이터를 JSON으로 변환하지 못했습니다.", e);
        }
    }

    public NoteResponseDto updateNoteShelfIndex(Long noteId, Long shelfIndexId, Long userId) {
        Note note = noteRepository
                .findByIdAndUser_Id(noteId, userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("노트가 없습니다.")
                );

        // 휴지통에 있는 노트 확인
        if (note.isDeleted()) {
            throw new IllegalArgumentException("휴지통에 있는 노트입니다.");
        }

        if (shelfIndexId == null) {
            note.setShelfIndex(null);
        } else {
            ShelfIndex shelfIndex =
                    shelfIndexRepository.findByIdAndUser_Id(shelfIndexId, userId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "인덱스가 없거나 접근 권한이 없습니다."
                                )
                        );
            note.setShelfIndex(shelfIndex);
        }

        return new NoteResponseDto(noteRepository.save(note));
    }

    // 노트 복제 (사본 만들기)
    @Transactional
    public NoteResponseDto duplicateNote(Long noteId, Long targetShelfIndexId, Long userId) {

        Note original = noteRepository
                .findByIdAndUser_Id(noteId, userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "원본 노트가 없거나 접근 권한이 없습니다."
                        )
                );

        return copyNote(original, targetShelfIndexId, userId);
    }

    // 공유 노트 복제 (공동 OWNER)
    @Transactional
    public NoteResponseDto duplicateSharedNote(Long noteId, Long userId) {

        Note original = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("원본 노트를 찾을 수 없습니다."));


        NotePermission permission = getNotePermission(userId, original);

        if (permission != NotePermission.OWNER) {
            throw new IllegalArgumentException("노트를 복제할 권한이 없습니다.");
        }

        // 공유 노트의 사본은 본인 계정에 분류 없이 저장
        return copyNote(original, null, userId);
    }

    // 노트 복제 공통 처리
    private NoteResponseDto copyNote(Note original, Long targetShelfIndexId, Long userId) {

        if (original.isDeleted()) {
            throw new IllegalArgumentException("휴지통에 있는 노트는 복제할 수 없습니다.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        Note copy = new Note();

        // 복제를 요청한 사용자에게 사본 저장
        copy.setUser(user);

        // 제목: 원본 + " (사본)"
        copy.setTitle((original.getTitle() != null ? original.getTitle() : "제목 없음") + " (사본)");

        // 본문/페이지/템플릿 복사
        copy.setContent(original.getContent());
        copy.setPagesJson(original.getPagesJson());
        copy.setTemplateId(original.getTemplateId());

        // 표지 정보 복사 (색/이미지/투명도/제목숨김)
        copy.setCoverColor(original.getCoverColor());
        copy.setCoverOpacity(original.getCoverOpacity());
        copy.setCoverImageUrl(original.getCoverImageUrl());
        copy.setCoverImagePublicId(original.getCoverImagePublicId());
        copy.setCoverStoragePath(original.getCoverStoragePath());
        copy.setTitleHidden(original.getTitleHidden());

        // 분류(shelfIndex): 요청에서 받은 값 사용
        if (targetShelfIndexId != null) {
            ShelfIndex shelfIndex = shelfIndexRepository
                    .findByIdAndUser_Id(targetShelfIndexId, userId)
                    .orElseThrow(() -> new IllegalArgumentException("인덱스가 없거나 접근 권한이 없습니다."));
            copy.setShelfIndex(shelfIndex);
        } else {
            copy.setShelfIndex(null);
        }

        // 공유/삭제 상태는 초기화 (사본은 새 노트로 시작)
        copy.setVisibility(NoteVisibility.PRIVATE);
        copy.setShared(false);
        copy.setShareId(null);
        copy.setDeleted(false);
        copy.setDeletedAt(null);
        copy.setLastViewedAt(null);

        Note saved = noteRepository.save(copy);

        saveNoteVector(saved);

        // 복제된 노트 이미지 인덱싱
        eventPublisher.publishEvent(
                new NoteImageIndexEvent(
                        saved.getId(),
                        saved.getPagesJson()
                )
        );

        return new NoteResponseDto(saved, NotePermission.OWNER);
    }

    private void saveNoteVector(Note note) {

        if (note.getContent() == null || note.getContent().isBlank()) {
            return;
        }

        Document document = new Document(
                note.getContent(),
                Map.of(
                        "userId", note.getUser().getId(),
                        "noteId", note.getId(),
                        "title", note.getTitle() != null ? note.getTitle() : ""
                )
        );

        vectorStore.add(List.of(document));
    }

    private void deleteNoteVector(Long noteId, Long userId) {
        vectorStore.delete(
                "noteId == " + noteId + " && userId == " + userId
        );
    }

    public void indexExistingNotes(Long userId) {

        List<Note> notes =
                noteRepository.findByUser_IdAndDeletedFalseOrderByUpdatedAtDesc(userId);

        for (Note note : notes) {
            deleteNoteVector(note.getId(), userId);
            saveNoteVector(note);
        }
    }

    // 다른 사용자의 노트 1개 조회
    public NoteResponseDto getVisibleNote(
            Long loginUserId,
            Long targetUserId,
            Long noteId
    ) {

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "노트를 찾을 수 없습니다."
                        )
                );

        // URL의 사용자와 실제 노트 작성자가 같은지 확인
        if (!note.getUser().getId().equals(targetUserId)) {
            throw new IllegalArgumentException(
                    "조회할 수 없는 노트입니다."
            );
        }

        // 1. 최초 작성자 본인
        if (loginUserId.equals(targetUserId)) {
            return new NoteResponseDto(note, NotePermission.OWNER);
        }
        
        // 2. 직접 부여된 권한 확인
        NotePermission permission = getNotePermission(loginUserId, note);

        if (permission != null) {
            return new NoteResponseDto(note, permission);
        }

        // 3. 전체 공개
        if (note.getVisibility() == NoteVisibility.PUBLIC) {
            return new NoteResponseDto(note, NotePermission.VIEWER);
        }

        // 4. 친구 공개
        if (note.getVisibility() == NoteVisibility.FRIENDS) {

            boolean isFriend = friendRepository
                    .findRelationBetweenUsers(
                            loginUserId,
                            targetUserId
                    )
                    .map(friend ->
                            friend.getStatus() == FriendStatus.ACCEPTED
                    )
                    .orElse(false);

            if (isFriend) {
                return new NoteResponseDto(note, NotePermission.VIEWER);
            }
        }

        // 5. 그 외에는 접근 불가
        throw new IllegalArgumentException(
                "이 노트를 조회할 권한이 없습니다."
        );
    }

    // 공개 범위 변경 API
    public NoteResponseDto updateVisibility(
            Long noteId,
            Long userId,
            NoteVisibility visibility
    ) {

        Note note = noteRepository
                .findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "노트를 찾을 수 없습니다."
                        )
                );

        NotePermission notePermission = getNotePermission(userId, note);

        if (notePermission != NotePermission.OWNER) {
            throw new IllegalArgumentException("공개 범위를 변경할 권한이 없습니다.");
        }

        note.setVisibility(visibility);

        Note savedNote = noteRepository.save(note);

        return new NoteResponseDto(savedNote, NotePermission.OWNER);
    }

    // 권한 조회
    public NotePermission getNotePermission(
            Long loginUserId,
            Note note
    ) {
        
        // 최초 작성자는 항상 OWNER로 처리
        if (note.getUser().getId().equals(loginUserId)) {
            return NotePermission.OWNER;
        }

        // 별도로 부여받은 권한 확인
        // null은 접근 불가가 아닌, 직접 부여된 권한이 없으니 이제 공개 범위를 확인해야 한다는 뜻임.
        return noteAccessRepository
                .findByNote_IdAndUser_Id(
                        note.getId(),
                        loginUserId
                )
                .map(NoteAccess::getPermission)
                .orElse(null);
    }

    // Tool Calling - 현재 노트 권한 확인
    public NotePermission getToolNotePermission(Long noteId, Long userId) {
        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalArgumentException("노트를 찾을 수 없습니다."));

        if (note.isDeleted()) {
            throw new IllegalArgumentException("휴지통에 있는 노트입니다.");
        }

        NotePermission permission = getNotePermission(userId, note);

        // 직접 부여된 권한이 없으면 도구 호출 제한
        return permission != null
                ? permission
                : NotePermission.VIEWER;
    }

    // Tool Calling - 노트 최초 작성자 확인
    public boolean isOriginalOwner(Long noteId, Long userId) {

        return noteRepository
                .findByIdAndUser_Id(noteId, userId)
                .filter(note -> !note.isDeleted())
                .isPresent();
    }

    @Transactional
    public void updateNoteAccess(
            Long noteId,
            Long ownerUserId,
            Long targetUserId,
            NotePermission notePermission
    ) {

        Note note = noteRepository
                .findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "노트를 찾을 수 없습니다."
                        )
                );

        NotePermission permission = getNotePermission(ownerUserId, note);

        if (permission != NotePermission.OWNER) {
            throw new IllegalArgumentException(
                    "권한을 변경할 수 없습니다."
            );
        }

        if (note.getUser().getId().equals(targetUserId)) {
            throw new IllegalArgumentException(
                    "최초 작성자의 권한은 변경할 수 없습니다."
            );
        }

        User targetUser = userRepository
                .findById(targetUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "대상 사용자를 찾을 수 없습니다."
                        )
                );

        NoteAccess noteAccess = noteAccessRepository
                .findByNote_IdAndUser_Id(noteId, targetUserId)
                .orElseGet(NoteAccess::new);

        noteAccess.setNote(note);
        noteAccess.setUser(targetUser);
        noteAccess.setPermission(notePermission);

        noteAccessRepository.save(noteAccess);
    }

    // 권한 목록 조회 메서드
    public List<NoteAccessResponseDto> getNoteAccessList(Long noteId, Long loginUserId) {

        Note note = noteRepository
                .findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "노트를 찾을 수 없습니다."
                        )
                );

        NotePermission permission = getNotePermission(loginUserId, note);

        if (permission != NotePermission.OWNER) {
            throw new IllegalArgumentException(
                    "권한 목록을 조회할 권한이 없습니다."
            );
        }

        return noteAccessRepository
                .findByNote_Id(noteId)
                .stream()
                .map(NoteAccessResponseDto::new)
                .toList();
    }

    // 권한 회수 DELETE API
    @Transactional
    public void removeNoteAccess(
            Long noteId,
            Long loginUserId,
            Long targetUserId
    ) {

        Note note = noteRepository
                .findById(noteId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "노트를 찾을 수 없습니다."
                        )
                );

        NotePermission permission = getNotePermission(loginUserId, note);

        if (permission != NotePermission.OWNER) {
            throw new IllegalArgumentException(
                    "권한을 회수할 수 없습니다."
            );
        }

        if (note.getUser().getId().equals(targetUserId)) {
            throw new IllegalArgumentException(
                    "최초 작성자의 권한은 회수할 수 없습니다."
            );
        }

        noteAccessRepository
                .deleteByNote_IdAndUser_Id(
                        noteId,
                        targetUserId
                );
    }
}
