package com.capstone.backend.repository;

import com.capstone.backend.entity.NoteAccess;
import com.capstone.backend.entity.NotePermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NoteAccessRepository extends JpaRepository<NoteAccess, Long> {

    Optional<NoteAccess> findByNote_IdAndUser_Id(
            Long noteId,
            Long userId
    );

    List<NoteAccess> findByNote_Id(Long noteId);

    boolean existsByNote_IdAndUser_IdAndPermission(
            Long noteId,
            Long userId,
            NotePermission permission
    );

    void deleteByNote_IdAndUser_Id(
            Long noteId,
            Long userId
    );
}
