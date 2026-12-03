package com.capstone.backend.tool;

import com.capstone.backend.dto.NoteRequestDto;
import com.capstone.backend.dto.ShelfIndexRequestDto;
import com.capstone.backend.dto.ShelfIndexResponseDto;
import com.capstone.backend.entity.Note;
import com.capstone.backend.entity.ShelfIndex;
import com.capstone.backend.repository.NoteRepository;
import com.capstone.backend.repository.ShelfIndexRepository;
import com.capstone.backend.service.NoteService;
import com.capstone.backend.service.ShelfIndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class Notetools {

    private final NoteRepository noteRepository;
    private final ShelfIndexService shelfIndexService;
    private final NoteService noteService;
    private final ShelfIndexRepository shelfIndexRepository;

    // 로그인 사용자 확인
    private Long getLoginUserId(ToolContext toolContext) {

        Object userId = toolContext.getContext().get("userId");

        if (!(userId instanceof Number)) {
            throw new IllegalArgumentException("로그인이 필요합니다.");
        }

        return ((Number) userId).longValue();
    }

    // 현재 열람 중인 노트 ID 확인
    private Long getCurrentNoteId(ToolContext toolContext) {

        Object noteId = toolContext.getContext().get("noteId");

        if (!(noteId instanceof Number)) {
            throw new IllegalArgumentException("현재 열람 중인 노트가 없습니다.");
        }

        return ((Number) noteId).longValue();
    }

    // 노트 제목으로 로그인 사용자의 노트 조회
    private Note findNoteByTitle(String title, Long userId) {

        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("노트 제목이 비어있습니다.");
        }

        String trimmedTitle = title.trim();

        List<Note> notes = noteRepository
                .findByUser_IdAndDeletedFalseOrderByUpdatedAtDesc(userId)
                .stream()
                .filter(note -> trimmedTitle.equals(note.getTitle()))
                .toList();

        if (notes.isEmpty()) {
            throw new IllegalArgumentException("해당 제목의 노트를 찾을 수 없습니다.");
        }

        if (notes.size() > 1) {
            throw new IllegalArgumentException("같은 제목의 노트가 여러 개 존재합니다.");
        }

        return notes.get(0);
    }

    // 인덱스 이름으로 로그인 사용자의 인덱스 조회
    private ShelfIndex findShelfIndexByName(String name, Long userId) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("인덱스 이름이 비어있습니다.");
        }

        String trimmedName = name.trim();

        List<ShelfIndex> shelfIndexes = shelfIndexRepository
                .findByUser_Id(userId)
                .stream()
                .filter(index -> trimmedName.equals(index.getName()))
                .toList();

        if (shelfIndexes.isEmpty()) {
            throw new IllegalArgumentException("해당 인덱스를 찾을 수 없습니다.");
        }

        if (shelfIndexes.size() > 1) {
            throw new IllegalArgumentException("같은 이름의 인덱스가 여러 개 존재합니다.");
        }

        return shelfIndexes.get(0);
    }

    // 전체 노트 개수 조회
    @Tool(description = """
                현재 로그인한 사용자가 작성한 전체 노트 개수를 조회한다.
                휴지통에 있는 노트는 제외한다.
            """)
    public long getNoteCount(ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        long noteCount = noteRepository.countByUser_IdAndDeletedFalse(userId);

        System.out.println("[Tool Calling] 전체 노트 개수 조회 : " + noteCount);

        return noteCount;
    }

    // 전체 노트 목록 조회
    @Tool(description = """
            현재 로그인한 사용자가 작성한 전체 노트 제목 목록을 조회한다.
            휴지통에 있는 노트는 제외한다.
            """)
    public List<String> getNoteList(ToolContext toolContext) {
        
        Long userId = getLoginUserId(toolContext);
        
        List<Note> notes = noteRepository.findByUser_IdAndDeletedFalseOrderByUpdatedAtDesc(userId);

        System.out.println("[Tool Calling] 전체 노트 목록 조회");

        return notes.stream()
                .map(Note::getTitle)
                .toList();
    }

    // 최근 수정 노트 조회
    @Tool(description = """
            현재 로그인한 사용자가 최근에 수정한 노트 5개의 제목을 조회한다.
            가장 최근에 수정한 노트부터 반환하며,
            휴지통에 있는 노트는 제외한다.
            """)
    public List<String> getRecentNotes(ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        List<Note> notes = noteRepository.findByUser_IdAndDeletedFalseOrderByUpdatedAtDesc(userId);

        System.out.println("[Tool Calling] 최근 수정 노트 조회");

        return notes.stream()
                .limit(5)
                .map(Note::getTitle)
                .toList();
    }

    // 전체 인덱스 목록 조회
    @Tool(description = """
                현재 로그인한 사용자가 생성한 전체 인덱스 목록을 조회한다.
                인덱스는 노트를 분류하기 위한 기능이다.
            """)
    public List<ShelfIndexResponseDto> getShelfIndexList(
            ToolContext toolContext) {
        
        Long userId = getLoginUserId(toolContext);
        
        List<ShelfIndexResponseDto> shelfIndexes = shelfIndexService.getAllShelfIndexes(userId);

        System.out.println("[Tool Calling] 전체 인덱스 목록 조회");

        return shelfIndexes;
    }

    // 인덱스 생성
    @Tool(description = """
                현재 로그인한 사용자의 새로운 인덱스를 생성한다.
                사용자가 명시적으로 인덱스 생성을 요청한 경우에만 호출한다.
                인덱스 이름이 명확하지 않으면 사용자에게 다시 확인한다.
            """)
    public String createShelfIndex(
            @ToolParam(description = "생성할 인덱스 이름")
            String name,
            ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        // 인덱스 이름 확인
        if (name == null || name.isBlank()) {
            return "인덱스 이름이 비어있습니다.";
        }

        name = name.trim();

        if (name.length() > 100) {
            return "인덱스 이름은 100자 이하여야 합니다.";
        }

        // 인덱스 생성 요청 DTO
        ShelfIndexRequestDto dto = new ShelfIndexRequestDto();
        dto.setName(name);

        try {
            shelfIndexService.createShelfIndex(dto, userId);

            System.out.println(
                    "[Tool Calling] 인덱스 생성 : " + name
            );

            return name + " 인덱스를 생성했습니다.";

        } catch (IllegalArgumentException e) {
            return "인덱스 생성 실패 : " + e.getMessage();
        }
    }

    // 노트 생성
    @Tool(description = """
                현재 로그인한 사용자의 새로운 빈 노트를 생성한다.
                사용자가 명시적으로 노트 생성을 요청한 경우에만 호출한다.
                생성할 노트 제목이 명확하지 않으면 사용자에게 다시 확인한다.
                """)
    public String createNote(
            @ToolParam(description = "생성할 노트 제목")
            String title,
            ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        // 노트 제목 확인
        if (title == null || title.isBlank()) {
            return "노트 제목이 비어있습니다.";
        }

        title = title.trim();

        if (title.length() > 255) {
            return "노트 제목은 255자 이하여야 합니다.";
        }

        // 노트 생성 요청 DTO
        NoteRequestDto requestDto = new NoteRequestDto();
        requestDto.setTitle(title);
        requestDto.setContentHtml("");
        requestDto.setTemplateId("note1");

        try {
            noteService.createNote(requestDto, userId);

            System.out.println("[Tool Calling] 노트 생성 : " + title);

            return title + " 노트를 생성했습니다.";

        } catch (IllegalArgumentException e) {
            return "노트 생성 실패 : " + e.getMessage();
        }
    }
    
    // 노트 제목 변경
    @Tool(description = """
            현재 로그인한 사용자가 작성한 노트의 제목을 변경한다.
            기존 노트 제목과 변경할 제목이 모두 명확할 때만 호출한다.
            휴지통에 있는 노트는 제외한다.
            """)
    public String updateNoteTitle(
            @ToolParam(description = "기존 노트 제목")
            String oldTitle,
            @ToolParam(description = "변경할 새로운 노트 제목")
            String newTitle,
            ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        try {
            Note note = findNoteByTitle(oldTitle, userId);

            noteService.updateNoteTitle(note.getId(), userId, newTitle);

            System.out.println("[Tool Calling] 노트 제목 변경 : " + oldTitle + " → " + newTitle);

            return oldTitle + " 노트의 제목을 " + newTitle + "(으)로 변경했습니다.";

        } catch (IllegalArgumentException e) {
            return "노트 제목 변경 실패 : " + e.getMessage();
        }
    }

    // 노트 인덱스 이동
    @Tool(description = """
            현재 로그인한 사용자의 노트를 다른 인덱스로 이동한다.
            이동할 노트 제목과 대상 인덱스 이름이 명확할 때만 호출한다.
            휴지통에 있는 노트는 제외한다.
            """)
    public String updateNoteShelfIndex(
            @ToolParam(description = "이동할 노트 제목")
            String title,
            @ToolParam(description = "이동할 대상 인덱스 이름")
            String name,
            ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        try {
            Note note = findNoteByTitle(title, userId);
            ShelfIndex shelfIndex = findShelfIndexByName(name, userId);

            noteService.updateNoteShelfIndex(note.getId(), shelfIndex.getId(), userId);

            System.out.println("[Tool Calling] 노트 인덱스 이동 : " + title + " → " + name);

            return title + " 노트를 " + name + " 인덱스로 이동했습니다.";

        } catch (IllegalArgumentException e) {
            return "노트 인덱스 이동 실패 : " + e.getMessage();
        }
    }
    
    // 노트 복제
    @Tool(description = """
            현재 로그인한 사용자가 작성한 노트의 사본을 생성한다.
            복제할 노트 제목이 명확할 때만 호출한다.
            생성된 사본은 기존 노트와 동일한 인덱스에 저장한다.
            휴지통에 있는 노트는 제외한다.
            """)
    public String duplicateNote(
            @ToolParam(description = "복제할 노트 제목")
            String title,
            ToolContext toolContext) {

        Long userId = getLoginUserId(toolContext);

        try {
            Note note = findNoteByTitle(title, userId);

            Long targetShelfIndexId = note.getShelfIndex() != null
                    ? note.getShelfIndex().getId()
                    : null;

            noteService.duplicateNote(note.getId(), targetShelfIndexId, userId);

            System.out.println("[Tool Calling] 노트 복제 : " + title);

            return title + " 노트를 복제했습니다.";

        } catch (IllegalArgumentException e) {
            return "노트 복제 실패 : " + e.getMessage();
        }
    }

    // 공유 노트 제목 변경 도구 (OWNER, EDITOR)
    public class SharedNoteEditTools {

        @Tool(description = """
                현재 열람 중인 노트의 제목을 변경한다.
                본인의 노트와 공유받은 노트 모두 사용할 수 있다.
                OWNER 또는 EDITOR 권한이 필요하다.
        
                사용자가 현재 노트의 제목 변경을
                명시적으로 요청한 경우에 호출한다.
        
                현재 노트 ID는 ToolContext에 이미 전달되어 있으므로
                기존 노트 제목은 필요하지 않다.
                변경할 새로운 제목만 입력받는다.
        
                다른 노트의 제목은 변경할 수 없다.
                """)
        public String updateCurrentNoteTitle(
                @ToolParam(description = "변경할 새로운 노트 제목")
                String newTitle,
                ToolContext toolContext) {

            Long userId = getLoginUserId(toolContext);
            Long noteId = getCurrentNoteId(toolContext);

            try {
                noteService.updateNoteTitle(noteId, userId, newTitle);

                System.out.println("[Tool Calling] 공유 노트 제목 변경 : " + newTitle);

                return "현재 노트의 제목을 " + newTitle.trim() + "(으)로 변경했습니다.";
            } catch (IllegalArgumentException e) {
                return "노트 제목 변경 실패 : " + e.getMessage();
            }
        }
    }

    // 공유 노트 복제 도구 (OWNER 전용)
    public class SharedNoteOwnerTools {

        @Tool(description = """
                현재 열람 중인 노트를 복제한다.
                본인의 노트와 공유받은 노트 모두 사용할 수 있다.
                OWNER 권한이 필요하다.
        
                현재 노트 ID는 ToolContext에 이미 전달되어 있으므로
                복제할 노트의 제목을 입력받을 필요가 없다.
        
                복제한 사본은 현재 로그인한 사용자의
                개인 노트 목록에 비공개 노트로 저장한다.
        
                사용자가 현재 노트의 복제를
                명시적으로 요청한 경우에 호출한다.
                """)
        public String duplicateCurrentNote(ToolContext toolContext) {
            Long userId = getLoginUserId(toolContext);
            Long noteId = getCurrentNoteId(toolContext);

            try {
                noteService.duplicateSharedNote(noteId, userId);

                System.out.println("[Tool Calling] 공유 노트 복제 : " + noteId);

                return "현재 노트의 사본을 본인의 노트 목록에 생성했습니다.";
            } catch (IllegalArgumentException e) {

                return "공유 노트 복제 실패 : " + e.getMessage();
            }
        }
    }

    // 공유 노트 편집 도구 반환
    public SharedNoteEditTools getSharedNoteEditTools() {
        return new SharedNoteEditTools();
    }

    // 공유 노트 관리자 도구 반환
    public SharedNoteOwnerTools getSharedNoteOwnerTools() {
        return new SharedNoteOwnerTools();
    }
}
