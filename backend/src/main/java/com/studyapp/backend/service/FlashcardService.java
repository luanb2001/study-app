package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationQuotaResponse;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardMaterialSizeResponse;
import com.studyapp.backend.api.ApiModels.FlashcardPartGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardPartResponse;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshResponse;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardWrongOptionsRequest;
import com.studyapp.backend.api.ApiModels.NotionSource;
import com.studyapp.backend.api.ApiModels.SaveFlashcardRequest;
import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.repository.FlashcardRepository;
import com.studyapp.backend.service.SyncService.SyncEntityType;
import com.studyapp.backend.service.SyncService.SyncOperation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class FlashcardService {
    private final FlashcardRepository flashcardRepository;
    private final SyncService syncService;
    private final GeminiFlashcardGenerator geminiFlashcardGenerator;

    public FlashcardService(FlashcardRepository flashcardRepository, SyncService syncService,
                            GeminiFlashcardGenerator geminiFlashcardGenerator) {
        this.flashcardRepository = flashcardRepository;
        this.syncService = syncService;
        this.geminiFlashcardGenerator = geminiFlashcardGenerator;
    }

    public List<Flashcard> generate(String userId, FlashcardGenerationRequest request) {
        return this.geminiFlashcardGenerator.generate(userId, request);
    }

    public List<Flashcard> completeWrongOptions(String userId, FlashcardWrongOptionsRequest request) {
        return this.geminiFlashcardGenerator.completeWrongOptions(userId, request);
    }

    public List<Flashcard> completeWrongOptions(String userId, FlashcardWrongOptionsRequest request,
            List<NotionSource> notionSources) {
        return this.geminiFlashcardGenerator.completeWrongOptions(userId, request, notionSources);
    }

    public List<Flashcard> generateFromStudies(String userId, FlashcardStudiesGenerationRequest request) {
        return this.geminiFlashcardGenerator.generate(userId, request, List.of());
    }

    public List<Flashcard> generateFromStudies(String userId, FlashcardStudiesGenerationRequest request,
            List<NotionSource> notionSources) {
        return this.geminiFlashcardGenerator.generate(userId, request, notionSources);
    }

    public FlashcardPartResponse generatePart(String userId, FlashcardPartGenerationRequest request,
            List<NotionSource> notionSources) {
        return this.geminiFlashcardGenerator.generatePart(userId, request, notionSources);
    }

    public FlashcardMaterialSizeResponse materialSize(FlashcardStudiesGenerationRequest request,
            List<NotionSource> notionSources) {
        return this.geminiFlashcardGenerator.materialSize(request, notionSources);
    }

    public FlashcardGenerationQuotaResponse generationQuota() {
        return new FlashcardGenerationQuotaResponse(this.geminiFlashcardGenerator.remainingGenerations(),
                FlashcardGenerationQuota.DAILY_LIMIT);
    }

    public FlashcardRefreshResponse refresh(String userId, FlashcardRefreshRequest request, NotionSource page) {
        return this.geminiFlashcardGenerator.refresh(userId, request, page);
    }

    @Transactional
    public StoredFlashcard create(SaveFlashcardRequest request) {
        // Use the existing account lock to serialize creation with account deletion.
        String userId = this.syncService.lockAccountForWrite();
        StoredFlashcard flashcard = this.flashcard(UUID.randomUUID(), request);
        this.flashcardRepository.insert(userId, flashcard);
        this.publishFlashcard(userId, flashcard);
        return flashcard;
    }

    public List<StoredFlashcard> list(String userId, String subject) {

        if (subject == null) {
            return this.flashcardRepository.list(userId);
        }

        if (subject.isBlank()) {
            throw new IllegalArgumentException("Informe o assunto para filtrar os flashcards.");
        }

        return this.flashcardRepository.listBySubject(userId, subject.strip());
    }

    public StoredFlashcard get(String userId, UUID id) {
        return this.flashcardRepository.find(userId, id)
                .orElseThrow(this::notFound);
    }

    @Transactional
    public StoredFlashcard update(UUID id, SaveFlashcardRequest request) {
        String userId = this.syncService.lockAccountForWrite();
        StoredFlashcard flashcard = this.flashcard(id, request);

        if (!this.flashcardRepository.update(userId, flashcard)) {
            throw this.notFound();
        }

        this.publishFlashcard(userId, flashcard);
        return flashcard;
    }

    @Transactional
    public void delete(UUID id) {
        String userId = this.syncService.lockAccountForWrite();

        if (!this.flashcardRepository.delete(userId, id)) {
            throw this.notFound();
        }

        this.syncService.publishDirectChange(userId, SyncEntityType.FLASHCARD, id.toString(), SyncOperation.DELETE, null);
    }

    private void publishFlashcard(String userId, StoredFlashcard flashcard) {
        var payload = new SaveFlashcardRequest(flashcard.subject(), flashcard.question(), flashcard.answer(),
                flashcard.wrongOptions(), flashcard.shortAnswer(), flashcard.sourcePageId(),
                flashcard.sourceEditedAt(), flashcard.explanations());
        this.syncService.publishDirectChange(userId, SyncEntityType.FLASHCARD, flashcard.id().toString(),
                SyncOperation.UPSERT, payload);
    }

    private StoredFlashcard flashcard(UUID id, SaveFlashcardRequest request) {
        return new StoredFlashcard(id, request.subject(), request.question(), request.answer(),
                request.wrongOptions(), request.shortAnswer(), request.sourcePageId(), request.sourceEditedAt(),
                request.explanations());
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Flashcard não encontrado.");
    }
}
