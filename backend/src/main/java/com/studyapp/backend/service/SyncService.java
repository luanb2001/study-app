package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.SaveFlashcardRequest;
import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.repository.FlashcardRepository;
import org.springframework.dao.DuplicateKeyException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.ReviewScheduleResponse;
import com.studyapp.backend.api.ApiModels.ScheduledStudyRequest;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.api.ApiModels.SubjectNotionSourceRequest;
import com.studyapp.backend.repository.SyncDataRepository;
import com.studyapp.backend.security.AccountPrincipal;
import jakarta.validation.Validator;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.studyapp.backend.api.ApiModels.MAX_NOTION_PAGES;
import static com.studyapp.backend.api.ApiModels.MAX_SUBJECT_LENGTH;

@Service
public class SyncService {
    private static final int MAX_UPLOAD_CHANGES = 100;
    private static final int MAX_DOWNLOAD_CHANGES = 500;
    private final SyncDataRepository syncDataRepository;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final FlashcardRepository flashcardRepository;

    public SyncService(SyncDataRepository syncDataRepository, ObjectMapper objectMapper, Validator validator,
            FlashcardRepository flashcardRepository) {
        this.syncDataRepository = syncDataRepository;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.flashcardRepository = flashcardRepository;
    }

    // All REST and sync writers acquire this row before reading mutable state or assigning a sequence.
    @Transactional(propagation = Propagation.MANDATORY)
    String lockAccountForWrite() {
        return this.syncDataRepository.lockAccountForWrite(this.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada."));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void publishDirectChange(
            String userId, SyncEntityType entityType, String entityId,
            SyncOperation operation, Object payload) {
        long nextVersion = this.syncDataRepository.entityState(userId, entityType.name(), entityId).version() + 1;
        this.syncDataRepository.saveVersion(
                userId, entityType.name(), entityId, nextVersion, operation == SyncOperation.DELETE);
        this.syncDataRepository.appendChange(userId, UUID.randomUUID().toString(), entityType.name(), entityId,
                operation.name(), nextVersion,
                this.serialize(payload == null ? null : this.objectMapper.valueToTree(payload)));
    }

    @Transactional
    public SyncResponse synchronize(SyncRequest request) {

        if (request.cursor() < 0 || request.changes().size() > MAX_UPLOAD_CHANGES) {
            throw new IllegalArgumentException("Pedido de sincronização inválido ou com alterações demais.");
        }

        String userId = request.changes().isEmpty() ? this.accountId() : this.lockAccountForWrite();
        var accepted = new java.util.ArrayList<AcceptedChange>();

        for (SyncChange change : request.changes()) {
            this.validateQueuedChange(change);

            var applied = this.syncDataRepository.loggedChange(userId, change.changeId());

            if (applied.isPresent()) {
                accepted.add(this.acknowledgeReplay(change, applied.get()));
                continue;
            }

            var currentState = this.syncDataRepository.entityState(userId, change.entityType().name(), change.entityId());
            long currentVersion = currentState.version();

            if (change.baseVersion() != currentVersion || (change.entityType() == SyncEntityType.FLASHCARD
                    && currentState.deleted() && change.operation() == SyncOperation.UPSERT)) {
                throw new SyncConflictException(change.entityType(), change.entityId(),
                        change.baseVersion(), currentVersion,
                        currentState.deleted() ? SyncOperation.DELETE : SyncOperation.UPSERT,
                        currentState.deleted() ? null : this.currentPayload(userId, change));
            }

            long nextVersion = currentVersion + 1;
            try {
                this.applyChange(userId, change);
            } catch (IllegalArgumentException exception) {
                throw new InvalidSyncChangeException(change, exception);
            }
            this.syncDataRepository.saveVersion(userId, change.entityType().name(), change.entityId(), nextVersion,
                    change.operation() == SyncOperation.DELETE);
            this.syncDataRepository.appendChange(userId, change.changeId(), change.entityType().name(),
                    change.entityId(), change.operation().name(), nextVersion,
                    this.serialize(change.payload()));
            this.syncDataRepository.markApplied(userId, change.changeId());
            accepted.add(new AcceptedChange(change.changeId(), nextVersion));
        }

        var rows = this.syncDataRepository.changesAfter(userId, request.cursor(), MAX_DOWNLOAD_CHANGES + 1);
        boolean hasMore = rows.size() > MAX_DOWNLOAD_CHANGES;

        List<SyncChangeResponse> changes = rows.stream()
                .limit(MAX_DOWNLOAD_CHANGES)
                .map(change -> new SyncChangeResponse(
                        change.sequence(), change.changeId(),
                        SyncEntityType.valueOf(change.entityType()), change.entityId(),
                        SyncOperation.valueOf(change.operation()), change.version(), change.payload()))
                .toList();

        long nextCursor = changes.isEmpty()
                ? request.cursor() : changes.get(changes.size() - 1).sequence();
        return new SyncResponse(nextCursor, hasMore, accepted, changes);
    }

    private AcceptedChange acknowledgeReplay(SyncChange change, SyncDataRepository.ChangeRow applied) {

        if (!applied.entityId().equals(change.entityId()) || !applied.entityType().equals(change.entityType().name())
                || !applied.operation().equals(change.operation().name()) || applied.version() - 1 != change.baseVersion()
                || !Objects.equals(applied.payload(), change.payload())) {
            throw new InvalidSyncChangeException(change,
                    SyncRejection.CHANGE_ALREADY_SENT.because("Esta alteração já foi enviada com outro conteúdo."));
        }

        return new AcceptedChange(change.changeId(), applied.version());
    }

    private void validateQueuedChange(SyncChange change) {
        try {
            this.validateChange(change);
        } catch (IllegalArgumentException exception) {

            if (change != null && change.changeId() != null) {
                throw new InvalidSyncChangeException(change, exception);
            }

            throw exception;
        }
    }

    private void validateChange(SyncChange change) {

        if (change == null || change.entityType() == null || change.operation() == null
                || change.changeId() == null || change.entityId() == null || change.baseVersion() < 0) {
            throw new IllegalArgumentException("A alteração está sem identificação ou versão.");
        }

        try {
            UUID.fromString(change.changeId());
            UUID.fromString(change.entityId());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("A identificação da alteração é inválida.");
        }

        if ((change.entityType() == SyncEntityType.FLASHCARD
                || change.entityType() == SyncEntityType.SUBJECT_NOTION_SOURCE)
                && !UUID.fromString(change.entityId()).toString().equals(change.entityId())) {
            throw new IllegalArgumentException("A identificação do flashcard ou da página do Notion é inválida.");
        }

        if (change.operation() == SyncOperation.UPSERT && change.payload() == null) {
            throw new IllegalArgumentException("A alteração está sem conteúdo.");
        }

        if (change.operation() == SyncOperation.DELETE && change.payload() != null) {
            throw new IllegalArgumentException("Uma exclusão não pode ter conteúdo.");
        }

    }

    private void applyChange(String userId, SyncChange change) {

        if (change.operation() == SyncOperation.DELETE) {
            this.deleteEntity(userId, change);
            return;
        }

        switch (change.entityType()) {
            case FLASHCARD -> this.upsertFlashcard(userId, change);
            case STUDY -> this.upsertStudy(userId, change);
            case SCHEDULED_STUDY -> this.upsertScheduledStudy(userId, change);
            case REVIEW -> this.upsertReview(userId, change);
            case SUBJECT_NOTION_SOURCE -> this.upsertSubjectNotionSource(userId, change);
        }

    }

    private JsonNode currentPayload(String userId, SyncChange change) {

        if (change.entityType() == SyncEntityType.FLASHCARD) {
            return this.flashcardRepository.find(userId, UUID.fromString(change.entityId()))
                    .<JsonNode>map(card -> this.objectMapper.valueToTree(
                            new SaveFlashcardRequest(card.subject(), card.question(), card.answer(),
                                    card.wrongOptions(), card.shortAnswer(), card.sourcePageId(),
                                    card.sourceEditedAt(), card.explanations())))
                    .orElse(null);
        }

        return this.syncDataRepository.currentPayload(userId, change.entityType().name(), change.entityId());
    }

    private void deleteEntity(String userId, SyncChange change) {

        if (change.entityType() == SyncEntityType.FLASHCARD) {
            this.flashcardRepository.delete(userId, UUID.fromString(change.entityId()));
        } else {
            this.syncDataRepository.deleteEntity(userId, change.entityType().name(), change.entityId());
        }

    }

    private void upsertFlashcard(String userId, SyncChange change) {
        JsonNode payload = change.payload();

        // Wrong options, the short answer, the source page and the explanations are optional, so payloads of older cards stay valid.
        int fields = 3 + (payload.has("wrongOptions") ? 1 : 0) + (payload.has("shortAnswer") ? 1 : 0)
                + (payload.has("sourcePageId") ? 1 : 0) + (payload.has("sourceEditedAt") ? 1 : 0)
                + (payload.has("explanations") ? 1 : 0);

        if (!payload.isObject() || payload.size() != fields || !payload.path("subject").isTextual()
                || !payload.path("question").isTextual() || !payload.path("answer").isTextual()
                || (payload.has("wrongOptions") && !payload.path("wrongOptions").isArray())
                || (payload.has("shortAnswer") && !payload.path("shortAnswer").isTextual())
                || (payload.has("sourcePageId") && !payload.path("sourcePageId").isTextual())
                || (payload.has("sourceEditedAt") && !payload.path("sourceEditedAt").isTextual())
                || (payload.has("explanations") && !payload.path("explanations").isArray())) {
            throw new IllegalArgumentException("Informe assunto, pergunta e resposta em texto.");
        }

        SaveFlashcardRequest request = this.readPayload(payload, SaveFlashcardRequest.class);
        this.validatePayload(request);
        var card = new StoredFlashcard(UUID.fromString(change.entityId()), request.subject(),
                request.question(), request.answer(), request.wrongOptions(), request.shortAnswer(),
                request.sourcePageId(), request.sourceEditedAt(), request.explanations());

        if (!this.flashcardRepository.update(userId, card)) {
            try {
                this.flashcardRepository.insert(userId, card);
            } catch (DuplicateKeyException exception) {
                throw new IllegalArgumentException("Identificador de flashcard indisponível.");
            }
        }

    }

    private void upsertStudy(String userId, SyncChange change) {
        StudyRequest study = this.readPayload(change.payload(), StudyRequest.class);
        this.validatePayload(study);

        if (study.date().isAfter(LocalDate.now())) {
            throw SyncRejection.STUDY_DATE_IN_FUTURE.because("date: A data do estudo deve ser hoje ou anterior.");
        }

        this.syncDataRepository.upsertStudy(userId, change.entityId(), study);
    }

    private void upsertScheduledStudy(String userId, SyncChange change) {
        ScheduledStudyRequest study = this.readPayload(change.payload(), ScheduledStudyRequest.class);

        // A date in the past is valid for an offline change.
        this.validatePayload(study);
        this.syncDataRepository.upsertScheduledStudy(userId, change.entityId(), study);
    }

    private void upsertReview(String userId, SyncChange change) {
        ReviewScheduleResponse review = this.readPayload(change.payload(), ReviewScheduleResponse.class);

        if (review.id() == null || !review.id().equals(change.entityId())
                || review.subject() == null || review.subject().isBlank()
                || review.subject().length() > MAX_SUBJECT_LENGTH
                || review.dueDate() == null || review.intervalIndex() < 0 || review.intervalIndex() > 3) {
            throw new IllegalArgumentException("Os dados da revisão são inválidos.");
        }

        this.syncDataRepository.upsertReview(userId, change.entityId(), review);
    }

    private void upsertSubjectNotionSource(String userId, SyncChange change) {
        JsonNode payload = change.payload();

        if (!payload.isObject() || payload.size() != 4 || !payload.path("subject").isTextual()
                || !payload.path("connectionId").isTextual() || !payload.path("pageId").isTextual()
                || !payload.path("pageTitle").isTextual()) {
            throw new IllegalArgumentException("Informe assunto, conta, página e título do Notion em texto.");
        }

        SubjectNotionSourceRequest source = this.readPayload(payload, SubjectNotionSourceRequest.class);
        this.validatePayload(source);

        if (this.syncDataRepository.countSubjectNotionSources(userId, source.subject(), change.entityId())
                >= MAX_NOTION_PAGES) {
            throw SyncRejection.NOTION_PAGE_LIMIT.because("Cada assunto aceita no máximo " + MAX_NOTION_PAGES
                    + " páginas do Notion.");
        }

        this.syncDataRepository.upsertSubjectNotionSource(userId, change.entityId(), source);
    }

    private void validatePayload(Object payload) {
        String detail = this.validator.validate(payload).stream()
                .map(error -> error.getPropertyPath() + ": " + error.getMessage())
                .sorted()
                .collect(Collectors.joining(", "));

        if (!detail.isEmpty()) {
            throw new IllegalArgumentException(detail);
        }

    }

    private <T> T readPayload(JsonNode payload, Class<T> type) {
        try {
            return this.objectMapper.treeToValue(payload, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("O conteúdo da alteração é inválido.");
        }
    }

    private String serialize(JsonNode payload) {

        if (payload == null) {
            return null;
        }

        try {
            return this.objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize sync payload.", exception);
        }
    }

    private String accountId() {
        AccountPrincipal principal = (AccountPrincipal) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        return principal.id();
    }

    public enum SyncEntityType {
        STUDY, SCHEDULED_STUDY, REVIEW, FLASHCARD, SUBJECT_NOTION_SOURCE
    }

    public enum SyncOperation {
        UPSERT, DELETE
    }

    public record SyncRequest(long cursor, List<SyncChange> changes) {
        public SyncRequest {
            changes = changes == null ? List.of() : List.copyOf(changes);
        }
    }

    public record SyncChange(
            String changeId,
            SyncEntityType entityType,
            String entityId,
            SyncOperation operation,
            long baseVersion,
            JsonNode payload) {
        public SyncChange {

            if (payload != null && payload.isNull()) {
                payload = null;
            }

        }
    }

    public record AcceptedChange(String changeId, long version) {
    }

    public record SyncChangeResponse(
            long sequence,
            String changeId,
            SyncEntityType entityType,
            String entityId,
            SyncOperation operation,
            long version,
            JsonNode payload) {
    }

    public record SyncResponse(
            long cursor, boolean hasMore, List<AcceptedChange> accepted,
            List<SyncChangeResponse> changes) {
    }

    public static class InvalidSyncChangeException extends RuntimeException {
        private final String changeId;
        private final SyncRejection syncRejection;

        public InvalidSyncChangeException(SyncChange change, IllegalArgumentException cause) {
            super(cause.getMessage(), cause);
            this.changeId = change.changeId();
            this.syncRejection = SyncRejection.of(cause);
        }

        public String changeId() { return this.changeId; }
        public SyncRejection syncRejection() { return this.syncRejection; }
    }

    public static class SyncConflictException extends RuntimeException {
        private final String entityType;
        private final String entityId;
        private final long submittedVersion;
        private final long currentVersion;
        private final SyncOperation serverOperation;
        private final JsonNode serverPayload;

        public SyncConflictException(
                SyncEntityType entityType, String entityId, long submittedVersion,
                long currentVersion, SyncOperation serverOperation, JsonNode serverPayload) {
            super("Já existe uma versão mais nova deste registro.");
            this.entityType = entityType.name();
            this.entityId = entityId;
            this.submittedVersion = submittedVersion;
            this.currentVersion = currentVersion;
            this.serverOperation = serverOperation;
            this.serverPayload = serverPayload;
        }

        public String entityType() { return this.entityType; }
        public String entityId() { return this.entityId; }
        public long submittedVersion() { return this.submittedVersion; }
        public long currentVersion() { return this.currentVersion; }
        public SyncOperation serverOperation() { return this.serverOperation; }
        public JsonNode serverPayload() { return this.serverPayload; }
    }
}
