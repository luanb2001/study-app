package com.studyapp.backend.api;

import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationQuotaResponse;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardMaterialSizeResponse;
import com.studyapp.backend.api.ApiModels.FlashcardPartGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardPartResponse;
import com.studyapp.backend.api.ApiModels.NotionSource;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshResponse;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardWrongOptionsRequest;
import com.studyapp.backend.api.ApiModels.SaveFlashcardRequest;
import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.service.FlashcardService;
import com.studyapp.backend.service.NotionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import static com.studyapp.backend.api.ApiModels.MAX_SUBJECT_LENGTH;

@RestController
@RequestMapping("/api/flashcards")
public class FlashcardController {
    private final FlashcardService flashcardService;
    private final NotionService notionService;

    public FlashcardController(FlashcardService flashcardService, NotionService notionService) {
        this.flashcardService = flashcardService;
        this.notionService = notionService;
    }

    @PostMapping
    public ResponseEntity<StoredFlashcard> create(@Valid @RequestBody SaveFlashcardRequest request) {
        StoredFlashcard flashcard = this.flashcardService.create(request);
        return ResponseEntity.created(URI.create("/api/flashcards/" + flashcard.id())).body(flashcard);
    }

    @GetMapping
    public List<StoredFlashcard> list(@AuthenticationPrincipal AccountPrincipal principal,
            @RequestParam(required = false) @Size(max = MAX_SUBJECT_LENGTH)
            @Pattern(regexp = "[^\\x00]*") String subject) {
        return this.flashcardService.list(principal.id(), subject);
    }

    @GetMapping("/{id}")
    public StoredFlashcard get(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID id) {
        return this.flashcardService.get(principal.id(), id);
    }

    @PutMapping("/{id}")
    public StoredFlashcard update(@PathVariable UUID id,
            @Valid @RequestBody SaveFlashcardRequest request) {
        return this.flashcardService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        this.flashcardService.delete(id);
    }

    @PostMapping("/generate")
    public List<Flashcard> generate(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardGenerationRequest request) {
        return this.flashcardService.generate(principal.id(), request);
    }

    /** Turns saved cards without wrong options into multiple-choice questions. Nothing is saved here. */
    @PostMapping("/wrong-options")
    public List<Flashcard> completeWrongOptions(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardWrongOptionsRequest request) {
        var notionSources = this.notionService.loadSources(principal.id(), request.notionPages());
        return this.flashcardService.completeWrongOptions(principal.id(), request, notionSources);
    }

    /** Checks cards made from a page that changed; the app shows the result and saves only what is confirmed. */
    @PostMapping("/refresh")
    public FlashcardRefreshResponse refresh(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardRefreshRequest request) {
        var page = this.notionService.loadPage(principal.id(), request.page());
        return this.flashcardService.refresh(principal.id(), request, page);
    }

    @PostMapping("/generate-from-studies")
    public List<Flashcard> generateFromStudies(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardStudiesGenerationRequest request) {
        return this.flashcardService.generateFromStudies(principal.id(), request,
                this.notionSources(principal, request));
    }

    /** One call of a larger generation: 30 questions in two calls, or all the content part by part. */
    @PostMapping("/generate-part")
    public FlashcardPartResponse generatePart(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardPartGenerationRequest request) {
        return this.flashcardService.generatePart(principal.id(), request,
                this.notionSources(principal, request.request()));
    }

    /** How much the material holds, read without Gemini, so the app offers only counts that fit it. */
    @PostMapping("/material-size")
    public FlashcardMaterialSizeResponse materialSize(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody FlashcardStudiesGenerationRequest request) {
        return this.flashcardService.materialSize(request, this.notionSources(principal, request));
    }

    @GetMapping("/generation-quota")
    public FlashcardGenerationQuotaResponse generationQuota() {
        return this.flashcardService.generationQuota();
    }

    // Pages of one account keep the old checks; linked pages of several accounts skip a disconnected one.
    private List<NotionSource> notionSources(AccountPrincipal principal, FlashcardStudiesGenerationRequest request) {
        return request.notionPages().isEmpty()
                ? this.notionService.loadSources(principal.id(), request.notionConnectionId(), request.notionPageIds())
                : this.notionService.loadSources(principal.id(), request.allNotionPages());
    }
}
