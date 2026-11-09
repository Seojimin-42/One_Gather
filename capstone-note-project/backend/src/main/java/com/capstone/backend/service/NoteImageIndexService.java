package com.capstone.backend.service;

import com.capstone.backend.dto.NoteImageInfo;
import com.capstone.backend.entity.Note;
import com.capstone.backend.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NoteImageIndexService {

    private final NoteRepository noteRepository;
    private final NoteImageSyncService noteImageSyncService;
    private final ImageEmbeddingService imageEmbeddingService;
    private final ImageVectorService imageVectorService;

    // 노트 이미지 벡터 동기화
    public void indexImages(Long noteId) {

        // 1. MySQL에서 현재 노트 조회
        Note note = noteRepository.findById(noteId)
                .orElse(null);

        // 삭제되었거나 존재하지 않는 노트는 인덱싱하지 않음
        if (note == null || note.isDeleted()) {
            return;
        }

        // 2. 현재 노트에 포함된 이미지 추출
        List<NoteImageInfo> currentImages =
                noteImageSyncService.extractImages(note.getPagesJson());

        // 3. PostgreSQL에 기존 저장된 이미지 조회
        List<NoteImageInfo> savedImages = imageVectorService.findImagesByNoteId(noteId);

        Set<NoteImageInfo> currentImageSet = new HashSet<>(currentImages);

        Set<NoteImageInfo> savedImageSet = new HashSet<>(savedImages);
        
        // 4. 노트에서 삭제된 이미지의 벡터 제거
        for (NoteImageInfo savedImage : savedImages) {

            if (!currentImageSet.contains(savedImage)) {

                imageVectorService.deleteImageVector(
                        noteId,
                        savedImage.pageId(),
                        savedImage.imageUrl()
                );

                System.out.println(
                        "삭제된 이미지 벡터 제거 완료: " + savedImage.imageUrl()
                );
            }
        }
        
        // 5. 새로 추가된 이미지 임베딩 생성
        for (NoteImageInfo image : currentImages) {

            if (savedImageSet.contains(image)) {
                continue;
            }

            try {
                float[] embedding = imageEmbeddingService.embedImage(image.imageUrl());

                imageVectorService.saveImageVector(
                        noteId,
                        image.pageId(),
                        image.imageUrl(),
                        embedding
                );

                System.out.println(
                        "새 이미지 임베딩 저장 완료: " + image.imageUrl()
                );
            } catch (Exception e) {
                System.out.println(
                        "이미지 임베딩 실패: " + e.getMessage()
                );
            }
        }
    }
}
