package com.capstone.backend.repository;

import com.capstone.backend.entity.NoteLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NoteLikeRepository extends JpaRepository<NoteLike, Long> {

    // 특정 사용자가 해당 노트에 좋아요를 눌렀는지 확인
    boolean existsByNote_IdAndUser_Id(Long noteId, Long userId);

    // 특정 사용자의 좋아요 데이터 조회
    Optional<NoteLike> findByNote_IdAndUser_Id(Long noteId, Long userId);

    // 특정 노트의 좋아요 총개수 조회
    long countByNote_Id(Long noteId);
    
    // 노트 삭제 시 연결된 좋아요 데이터 삭제
    void deleteByNote_Id(Long noteId);
}
