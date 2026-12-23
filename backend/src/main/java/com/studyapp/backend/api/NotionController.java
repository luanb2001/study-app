package com.studyapp.backend.api;

import com.studyapp.backend.api.ApiModels.NotionAuthorizationResponse;
import com.studyapp.backend.api.ApiModels.NotionAuthorizationStatusResponse;
import com.studyapp.backend.api.ApiModels.NotionConnectionResponse;
import com.studyapp.backend.api.ApiModels.NotionPagePreview;
import com.studyapp.backend.api.ApiModels.NotionPageSearchRequest;
import com.studyapp.backend.api.ApiModels.NotionPageSummary;
import com.studyapp.backend.api.ApiModels.NotionPageStatus;
import com.studyapp.backend.api.ApiModels.NotionPagesStatusRequest;
import com.studyapp.backend.api.ApiModels.NotionPagesPreviewRequest;
import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.service.NotionOAuthService;
import com.studyapp.backend.service.NotionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notion")
public class NotionController {
    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final NotionService notionService;
    private final NotionOAuthService notionOAuthService;

    public NotionController(NotionService notionService, NotionOAuthService notionOAuthService) {
        this.notionService = notionService;
        this.notionOAuthService = notionOAuthService;
    }

    @GetMapping("/connections")
    public List<NotionConnectionResponse> connections(@AuthenticationPrincipal AccountPrincipal principal) {
        return this.notionOAuthService.listConnections(principal.id());
    }

    @DeleteMapping("/connections/{connectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable UUID connectionId) {
        this.notionOAuthService.disconnect(principal.id(), connectionId.toString());
    }

    @PostMapping("/oauth/authorize")
    public NotionAuthorizationResponse startAuthorization(@AuthenticationPrincipal AccountPrincipal principal) {
        return this.notionOAuthService.startAuthorization(principal.id());
    }

    /** Public browser redirect. The single-use state identifies the account that started the authorization. */
    @GetMapping("/oauth/callback")
    public ResponseEntity<String> callback(@RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        return ResponseEntity.ok().contentType(HTML)
                .body(this.notionOAuthService.completeAuthorization(code, state, error));
    }

    @GetMapping("/oauth/status")
    public NotionAuthorizationStatusResponse authorizationStatus(
            @AuthenticationPrincipal AccountPrincipal principal, @RequestParam String state) {
        return this.notionOAuthService.authorizationStatus(principal.id(), state);
    }

    @PostMapping("/pages/search")
    public List<NotionPageSummary> search(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody NotionPageSearchRequest request) {
        return this.notionService.searchPages(principal.id(), request.connectionId(), request.query());
    }

    /** When each page was last edited; this reads no page text and does not use Gemini. */
    @PostMapping("/pages/status")
    public List<NotionPageStatus> status(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody NotionPagesStatusRequest request) {
        return this.notionService.pageStatus(principal.id(), request.pages());
    }

    @PostMapping("/pages/preview")
    public List<NotionPagePreview> preview(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody NotionPagesPreviewRequest request) {
        return this.notionService.previewPagesToShow(principal.id(), request.connectionId(), request.pageIds());
    }
}
