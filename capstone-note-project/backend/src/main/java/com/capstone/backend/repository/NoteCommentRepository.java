package com.capstone.backend.repository;

import com.capstone.backend.entity.NoteComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NoteCommentRepository extends JpaRepository<NoteComment, Long> {

    // 특정 노트의 댓글을 작성 순서대로 조회
    List<NoteComment> findByNote_IdOrderByCreatedAtAsc(
            Long noteId
    );

    // 특정 노트의 댓글 개수
    long countByNote_Id(Long noteId);

    // 특정 노트에 작성된 댓글을 모두 삭제
    void deleteByNote_Id(Long noteId);
}
