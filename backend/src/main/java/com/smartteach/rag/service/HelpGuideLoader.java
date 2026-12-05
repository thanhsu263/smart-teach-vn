package com.smartteach.rag.service;

import com.smartteach.common.security.Hashing;
import com.smartteach.rag.entity.KbDocument;
import com.smartteach.rag.repository.KbDocumentRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Keeps the help bot's knowledge in step with {@code resources/help/*.md}. On startup, a page is
 * embedded again only when its text or the embeddings model changed, so a normal restart costs
 * no API calls. The page title is its first {@code # } heading.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HelpGuideLoader {

    static final String LOCATION = "classpath:help/*.md";

    private final KnowledgeService knowledge;
    private final KbDocumentRepository documents;

    record Page(String title, String text) {
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (!knowledge.enabled()) {
            return;
        }
        try {
            sync(readPages());
        } catch (RuntimeException | IOException e) {
            // The app works without the help bot; it answers "nothing found" until the next start.
            log.warn("RAG: could not load the help guide", e);
        }
    }

    void sync(List<Page> pages) {
        String model = knowledge.model();
        Map<String, KbDocument> stored = documents.findByOwnerIdIsNull().stream()
                .collect(Collectors.toMap(KbDocument::getTitle, Function.identity()));

        List<KnowledgeService.Prepared> changed = new ArrayList<>();
        for (Page page : pages) {
            KbDocument old = stored.get(page.title());
            boolean same = old != null && old.getEmbeddingModel().equals(model)
                    && old.getContentHash().equals(Hashing.sha256Hex(page.text()));
            if (!same) {
                changed.add(knowledge.prepare(page.title(), page.text()));
            }
        }
        Set<String> dropped = new HashSet<>(stored.keySet());
        pages.forEach(page -> dropped.remove(page.title()));

        if (!changed.isEmpty() || !dropped.isEmpty()) {
            knowledge.replaceGuidePages(changed, dropped);
            log.info("RAG: help guide updated, {} pages embedded, {} removed", changed.size(), dropped.size());
        }
    }

    static List<Page> readPages() throws IOException {
        List<Page> pages = new ArrayList<>();
        for (Resource resource : new PathMatchingResourcePatternResolver().getResources(LOCATION)) {
            try (InputStream in = resource.getInputStream()) {
                String text = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
                pages.add(new Page(title(text, resource.getFilename()), text));
            }
        }
        return pages;
    }

    private static String title(String text, String fileName) {
        return text.lines()
                .filter(line -> line.startsWith("# "))
                .map(line -> line.substring(2).strip())
                .findFirst()
                .orElse(fileName);
    }
}
