package com.kyawhsan.notiva.ai.service;

import com.kyawhsan.notiva.ai.dto.EmbeddingBatchResult;
import com.kyawhsan.notiva.ai.dto.NoteChunkData;
import com.kyawhsan.notiva.note.entity.Note;
import com.kyawhsan.notiva.ai.repository.NoteChunkJdbcRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NoteEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(NoteEmbeddingService.class);

    private final NoteChunker noteChunker;

    private final EmbeddingClient embeddingClient;

    private final NoteChunkJdbcRepository noteChunkJdbcRepository;

    public void synchronizeNoteSafely(
            Note note) {
        try {
            synchronizeNote(note);

        } catch (RuntimeException exception) {
            log.warn("Unable to synchronize embeddings for note {}: {}", note.getId(),
                    exception.getMessage());
        }
    }

    @Async
    public void synchronizeNoteAsync(
            Long noteId,
            Long userId,
            String title,
            String plainText) {
        try {
            synchronizeNoteData(noteId, userId, title, plainText);
        } catch (RuntimeException exception) {
            log.warn("Unable to asynchronously synchronize embeddings for note {}: {}", noteId,
                    exception.getMessage());
        }
    }

    @Transactional
    public void synchronizeNote(
            Note note) {
        synchronizeNoteData(note.getId(), note.getUser().getId(), note.getTitle(),
                note.getPlainText());
    }

    private void synchronizeNoteData(
            Long noteId,
            Long userId,
            String title,
            String plainText) {
        List<NoteChunkData> chunks = noteChunker.chunk(plainText);

        if (chunks.isEmpty()) {
            noteChunkJdbcRepository.deleteAllByNoteId(noteId);

            return;
        }

        List<String> embeddingTexts = chunks.stream()
                .map(chunk -> buildEmbeddingText(title, chunk)).toList();

        EmbeddingBatchResult result = embeddingClient.embedDocuments(embeddingTexts);

        noteChunkJdbcRepository.deleteAllByNoteId(noteId);

        noteChunkJdbcRepository.saveAll(noteId, userId, chunks, result.vectors());
    }

    @Transactional
    public void deleteByNoteId(
            Long noteId) {
        noteChunkJdbcRepository.deleteAllByNoteId(noteId);
    }

    @Transactional
    public void deleteByUserId(
            Long userId) {
        noteChunkJdbcRepository.deleteAllByUserId(userId);
    }

    public long countByNoteId(
            Long noteId) {
        return noteChunkJdbcRepository.countByNoteId(noteId);
    }

    public boolean hasEmbeddableContent(
            Note note) {
        return note.getPlainText() != null && !note.getPlainText().isBlank();
    }

    private String buildEmbeddingText(
            String title,
            NoteChunkData chunk) {
        return """
                Note title: %s

                Note content:
                %s
                """.formatted(resolveNoteTitle(title), chunk.content());
    }

    private String resolveNoteTitle(
            String title) {
        if (title == null || title.isBlank()) {
            return "Untitled Note";
        }

        return title.trim();
    }
}
