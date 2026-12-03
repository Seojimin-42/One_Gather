package com.capstone.backend.service;

import com.capstone.backend.dto.ShelfIndexRequestDto;
import com.capstone.backend.dto.ShelfIndexResponseDto;
import com.capstone.backend.entity.Note;
import com.capstone.backend.entity.ShelfIndex;
import com.capstone.backend.entity.User;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.ShelfIndexRepository;
import com.capstone.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ShelfIndexService {

    private final ShelfIndexRepository shelfIndexRepository;
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;

    // 사용자별 인덱스 조회
    @Transactional(readOnly = true)
    public List<ShelfIndexResponseDto> getAllShelfIndexes(Long userId) {
        return shelfIndexRepository
                .findByUser_Id(userId)
                .stream()
                .map(ShelfIndexResponseDto::new)
                .toList();
    }

    @Transactional
    public ShelfIndexResponseDto createShelfIndex(
            ShelfIndexRequestDto dto,
            Long userId) {

        String name = dto.getName().trim();

        if (name.isEmpty()) {
            throw new IllegalArgumentException("인덱스 이름이 비어있습니다.");
        }

        // 로그인한 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("사용자를 찾을 수 없습니다.")
                );
        
        // 같은 사용자의 인덱스 이름 중복 확인
        if (shelfIndexRepository.existsByUser_IdAndName(userId, name)) {
            throw new IllegalArgumentException("이미 존재하는 인덱스 이름입니다.");
        }

        ShelfIndex shelfIndex = new ShelfIndex();
        shelfIndex.setName(name);
        
        // 인덱스에 로그인 사용자 연결
        shelfIndex.setUser(user);

        ShelfIndex saved = shelfIndexRepository.save(shelfIndex);

        return new ShelfIndexResponseDto(saved);
    }

    @Transactional
    public void deleteShelfIndex(Long id, Long userId) {
        ShelfIndex shelfIndex = shelfIndexRepository
                .findByIdAndUser_Id(id, userId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "해당 인덱스가 없습니다. id=" + id
                        )
                );

        // 이 인덱스를 사용하던 노트들의 shelf_index를 null로 변경
        List<Note> affectedNotes = noteRepository.findByShelfIndex(shelfIndex);
        for (Note note : affectedNotes) {
            note.setShelfIndex(null);
        }

        shelfIndexRepository.delete(shelfIndex);
    }
}