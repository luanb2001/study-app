package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.NotionPagePreview;
import com.studyapp.backend.api.ApiModels.NotionPageSummary;
import com.studyapp.backend.api.ApiModels.NotionSource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
public class NotionService {
    private static final int MAX_NOTION_TOTAL_CHARACTERS = 12_000;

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
        String ownedConnectionId = this.normalizedId(connectionId);
        List<NotionPagePreview> previews = new ArrayList<>();
        int remainingCharacters = MAX_NOTION_TOTAL_CHARACTERS;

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
            previews.add(new NotionPagePreview(preview.pageId(), title, preview.url(), content, truncated));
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
                .map(preview -> new NotionSource(preview.title(), preview.content()))
                .toList();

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
