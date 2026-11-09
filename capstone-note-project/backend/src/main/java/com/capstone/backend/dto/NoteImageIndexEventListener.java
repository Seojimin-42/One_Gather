package com.capstone.backend.dto;

import com.capstone.backend.service.NoteImageIndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class NoteImageIndexEventListener {

    private final NoteImageIndexService noteImageIndexService;

    @Async("imageIndexExecutor")
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true
    )
    public void handle(NoteImageIndexEvent event) {

        try {
            noteImageIndexService.indexImages(
                    event.noteId()
            );
        } catch (Exception e) {
            System.out.println(
                    "노트 이미지 인덱싱 실패: " + e.getMessage()
            );
        }
    }
}
