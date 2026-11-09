package com.capstone.backend.service;

import com.capstone.backend.dto.ImageSearchMatch;
import com.capstone.backend.dto.ImageSearchNoteResult;
import com.capstone.backend.entity.Note;
import com.capstone.backend.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ImageSearchService {

    private final ImageEmbeddingService imageEmbeddingService;
    private final ImageVectorService imageVectorService;
    private final NoteRepository noteRepository;
    private final NoteService noteService;

    // 업로드한 이미지로 유사한 노트 검색
    public List<ImageSearchNoteResult> searchNotes(
            MultipartFile file,
            Long loginUserId
    ) throws Exception {

        if (loginUserId == null) {
            throw new IllegalArgumentException(
                    "로그인이 필요합니다."
            );
        }

        // 1. 검색용 이미지 임베딩 생성
        float[] queryEmbedding = imageEmbeddingService.embedUploadedImage(file);
        
        // 2. PostgreSQL에서 유사한 이미지 검색
        List<ImageSearchMatch> matches = imageVectorService.searchSimilarImages(queryEmbedding, 100);

        List<ImageSearchNoteResult> results = new ArrayList<>();

        // 동일한 노트 중복 반환 방지
        Set<Long> addedNoteIds = new HashSet<>();
        
        // 3. 이미지 유사도 순서대로 노트 확인
        for (ImageSearchMatch match : matches) {
            
            Long noteId = match.noteId();
            
            // 이미 결과에 추가된 노트라면 건너뛰기
            if (addedNoteIds.contains(noteId)) {
                continue;
            }

            // 4. MySQL에서 노트 조회
            Note note = noteRepository.findById(noteId).orElse(null);

            // 노트가 없거나 휴지통에 있으면 제외
            if (note == null || note.isDeleted()) {
                continue;
            }

            // 5. 기존 OneGather 노트 접근 권한 검사
            try {
                noteService.getVisibleNote(
                        loginUserId,
                        note.getUser().getId(),
                        noteId
                );
            } catch (IllegalArgumentException e) {
                // 접근 권한이 없는 노트는 검색 결과에서 제외
                continue;
            }

            // 6. 검색 결과 DTO 생성
            results.add(
                    new ImageSearchNoteResult(
                            noteId,
                            note.getUser().getId(),
                            note.getTitle(),
                            match.pageId(),
                            match.imageUrl(),
                            match.similarity()
                    )
            );
            
            addedNoteIds.add(noteId);
            
            // 최대 10개 노트 반환
            if (results.size() >= 10) {
                break;
            }
        }

        return results;
    }
}
