package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.NotionPagePreview;
import com.studyapp.backend.api.ApiModels.NotionPageReference;
import com.studyapp.backend.api.ApiModels.NotionPageStatus;
import com.studyapp.backend.api.ApiModels.NotionPageSummary;
import com.studyapp.backend.api.ApiModels.NotionSource;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.Optional;
import java.util.UUID;

@Service
public class NotionService {
    private static final Pattern HEADING_MARKS =
            Pattern.compile("^" + Pattern.quote(FlashcardMaterialParts.HEADING_MARK), Pattern.MULTILINE);
    static final int MAX_NOTION_TOTAL_CHARACTERS = 12_000;

    private final NotionApiClient notionApiClient;
    private final NotionOAuthService notionOAuthService;

    public NotionService(NotionApiClient notionApiClient, NotionOAuthService notionOAuthService) {
        this.notionApiClient = notionApiClient;
        this.notionOAuthService = notionOAuthService;
    }

    public List<NotionPageSummary> searchPages(String userId, String connectionId, String query) {
        return this.notionOAuthService.withAccessToken(userId, this.normalizedId(connectionId),
                accessToken -> this.notionApiClient.search(accessToken, query));
    }

    public List<NotionPagePreview> previewPages(String userId, String connectionId, List<String> pageIds) {
        return this.previewPages(userId, connectionId, pageIds, MAX_NOTION_TOTAL_CHARACTERS);
    }

    /** The preview shown in the app, without the marks that divide a page into sections for generation. */
    public List<NotionPagePreview> previewPagesToShow(String userId, String connectionId, List<String> pageIds) {
        return this.previewPages(userId, connectionId, pageIds).stream()
                .map(preview -> new NotionPagePreview(preview.pageId(), preview.title(), preview.url(),
                        HEADING_MARKS.matcher(preview.content()).replaceAll(""), preview.truncated(),
                        preview.lastEditedTime()))
                .toList();
    }

    private List<NotionPagePreview> previewPages(
            String userId, String connectionId, List<String> pageIds, int characterLimit) {
        String ownedConnectionId = this.normalizedId(connectionId);
        List<NotionPagePreview> previews = new ArrayList<>();
        int remainingCharacters = characterLimit;

        for (String pageId : this.uniquePageIds(pageIds)) {

            if (remainingCharacters == 0) {
                break;
            }

            NotionPagePreview preview = this.notionOAuthService.withAccessToken(userId, ownedConnectionId,
                    accessToken -> this.notionApiClient.preview(accessToken, pageId));
            int titleLength = Math.min(preview.title().length(), remainingCharacters);
            String title = preview.title().substring(0, titleLength);
            int contentLength = Math.min(preview.content().length(), remainingCharacters - titleLength);
            String content = preview.content().substring(0, contentLength);
            boolean truncated = preview.truncated() || titleLength < preview.title().length()
                    || contentLength < preview.content().length();
            previews.add(new NotionPagePreview(preview.pageId(), title, preview.url(), content, truncated,
                    preview.lastEditedTime()));
            remainingCharacters -= titleLength + contentLength;
        }

        return List.copyOf(previews);
    }

    /** Loads the same text shown in the preview, without page IDs or links. */
    public List<NotionSource> loadSources(String userId, String connectionId, List<String> pageIds) {

        if (pageIds.isEmpty()) {
            return List.of();
        }

        if (connectionId == null) {
            throw new IllegalArgumentException("Escolha a conta do Notion das páginas selecionadas.");
        }

        return this.previewPages(userId, connectionId, pageIds).stream()
                .filter(preview -> !preview.content().isBlank())
                .map(this::source)
                .toList();

    }

    /**
     * Loads pages of one or more accounts under the same limit of characters as one preview. Pages of an
     * account that was disconnected or needs a new authorization are left out, so the studies still count.
     */
    public List<NotionSource> loadSources(String userId, List<NotionPageReference> pages) {
        var pageIdsByConnection = new java.util.LinkedHashMap<String, List<String>>();

        for (NotionPageReference page : pages) {
            pageIdsByConnection.computeIfAbsent(this.normalizedId(page.connectionId()), id -> new ArrayList<>())
                    .add(page.pageId());
        }

        List<NotionSource> sources = new ArrayList<>();
        int remainingCharacters = MAX_NOTION_TOTAL_CHARACTERS;

        for (var entry : pageIdsByConnection.entrySet()) {

            if (remainingCharacters == 0) {
                break;
            }

            List<NotionPagePreview> previews;
            try {
                previews = this.previewPages(userId, entry.getKey(), entry.getValue(), remainingCharacters);
            } catch (ResourceNotFoundException | NotionReconnectRequiredException exception) {
                continue;
            }

            for (NotionPagePreview preview : previews) {
                remainingCharacters -= preview.title().length() + preview.content().length();

                if (!preview.content().isBlank()) {
                    sources.add(this.source(preview));
                }

            }
        }

        return List.copyOf(sources);
    }

    /** The current text of one page, read again to bring the cards made from it up to date. */
    public NotionSource loadPage(String userId, NotionPageReference page) {
        NotionPagePreview preview = this.previewPages(userId, page.connectionId(), List.of(page.pageId())).getFirst();

        if (preview.content().isBlank()) {
            throw new IllegalArgumentException("A página do Notion está vazia.");
        }

        return this.source(preview);
    }

    /**
     * When each page was last edited. A page that was removed, is no longer shared, or whose account was
     * disconnected or needs a new authorization comes back unavailable instead of failing the others.
     */
    public List<NotionPageStatus> pageStatus(String userId, List<NotionPageReference> pages) {
        List<NotionPageStatus> statuses = new ArrayList<>();

        for (NotionPageReference page : pages) {
            String connectionId = this.normalizedId(page.connectionId());
            String pageId = this.normalizedId(page.pageId());
            Optional<Instant> lastEditedTime;

            try {
                lastEditedTime = this.notionOAuthService.withAccessToken(userId, connectionId,
                        accessToken -> this.notionApiClient.lastEditedTime(accessToken, pageId));
            } catch (ResourceNotFoundException | NotionReconnectRequiredException exception) {
                lastEditedTime = Optional.empty();
            }

            statuses.add(new NotionPageStatus(connectionId, pageId, lastEditedTime.isPresent(),
                    lastEditedTime.orElse(null)));
        }

        return List.copyOf(statuses);
    }

    private NotionSource source(NotionPagePreview preview) {
        return new NotionSource(preview.title(), preview.content(), this.normalizedId(preview.pageId()),
                preview.lastEditedTime());
    }

    private List<String> uniquePageIds(List<String> pageIds) {
        LinkedHashSet<String> uniquePageIds = new LinkedHashSet<>();

        for (String pageId : pageIds) {
            uniquePageIds.add(this.normalizedId(pageId));
        }

        return List.copyOf(uniquePageIds);
    }

    private String normalizedId(String id) {
        return UUID.fromString(id).toString();
    }
}
