package com.example.newsagent.service;

import com.example.newsagent.entity.ArticleCache;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ArticleContentService {
    public static final String CLEAN_CONTENT_SOURCE = "SCRAPED_CLEAN_V8";
    public static final String STRUCTURED_CONTENT_SOURCE = "STRUCTURED_ARTICLE_BODY_V5";
    public static final String DESCRIPTION_FALLBACK_SOURCE = "DESCRIPTION_FALLBACK";
    public static final String REMOTE_DESCRIPTION_SOURCE = "REMOTE_DESCRIPTION";

    private static final Logger log = LoggerFactory.getLogger(ArticleContentService.class);
    private static final int MIN_CONTENT_LENGTH = 120;
    private static final int MIN_CONTENT_GROUP_LENGTH = 70;
    private static final int MAX_CONTENT_LENGTH = 11_000;
    private static final int MAX_REMOTE_BODY_SIZE = 2 * 1024 * 1024;
    private static final int MIN_CANDIDATE_SCORE = 180;
    private static final int MAX_CANDIDATE_ROOTS = 240;
    private static final Pattern DATE_TIME = Pattern.compile(
            ".*(?:\\d{4}[年./-]\\d{1,2}[月./-]\\d{1,2}|\\d{1,2}:\\d{2}).*");
    private static final Pattern NEWS_TITLE_ACTION = Pattern.compile(
            ".*(?:发布|宣布|回应|启动|完成|增长|下降|上涨|落地|获批|签署|推出|发生|调查|报告|计划|政策|结果|进展|突破|收购|上市|开幕|闭幕|调整|变化).*",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ASCII_WORD = Pattern.compile("[a-z][a-z0-9+#.-]{1,}");
    private static final List<String> ARTICLE_SELECTORS = List.of(
            "[itemprop=articleBody]", "[property=articleBody]",
            ".article-content", ".article_content", ".article-body", ".article_body",
            ".post-content", ".post_content", ".entry-content", ".entry_content",
            ".news-content", ".news_content", ".detail-content", ".detail_content",
            ".main-content", ".article-main", ".story-body", ".article__body",
            "[id*=article][id*=content]", "[class*=article][class*=content]",
            "main article", "article"
    );
    private static final String BOILERPLATE_SELECTORS = String.join(",",
            "script", "style", "noscript", "nav", "footer", "aside", "form", "button",
            ".related_post", ".related-post", ".related", ".recommend", ".recommendation",
            ".advertisement", ".advert", ".ad", ".ads", ".breadcrumb", ".breadcrumbs",
            ".article-meta", ".post-meta", ".post-info", ".article-info", ".author-info",
            ".share", ".social-share", ".comment", ".comments", ".copyright", ".pagination",
            ".app-download", ".download-app", ".hot-news", ".popular-news",
            "[class*=related]", "[id*=related]", "[class*=recommend]", "[id*=recommend]",
            "[class*=breadcrumb]", "[id*=breadcrumb]", ".comment-list", ".comment-area",
            ".comment-section", ".share-tools", ".share-bar", "[class*=advert]", "[id*=advert]"
    );
    private static final List<String> NOISE_SEMANTICS = List.of(
            "related", "recommend", "comment", "share", "advert", "footer", "header", "nav",
            "sidebar", "rank", "hot", "feed", "list", "card", "copyright", "promo", "download"
    );
    private static final Set<String> RELATED_HEADINGS = Set.of(
            "相关文章", "相关阅读", "相关推荐", "延伸阅读", "热门文章", "更多阅读", "猜你喜欢", "推荐阅读"
    );
    private static final Set<String> CHINESE_DISCLAIMER_MARKERS = Set.of(
            "平台", "内容", "上传", "发布", "转载", "授权", "版权", "责任", "免责", "仅供",
            "观点", "侵权", "联系", "服务", "著作权", "承担"
    );
    private static final Set<String> ENGLISH_DISCLAIMER_MARKERS = Set.of(
            "notice", "disclaimer", "copyright", "all rights reserved", "uploaded", "posted",
            "platform", "liability", "responsibility", "information only", "storage service"
    );

    private final ObjectMapper mapper;

    public ArticleContentService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public record ContentResult(String content, String source) { }

    private enum ParagraphType {
        ARTICLE, SECTION_HEADING, NEW_ARTICLE_TITLE, METADATA, SOURCE_INFO, SOURCE_AGGREGATION,
        DISCLAIMER, COPYRIGHT, PROMOTION, RELATED_CONTENT, NAVIGATION, COMMENT, NOISE
    }

    private record StructuredBody(String body, String headline, boolean articleType) { }

    private record RawBlock(Element element, String text, boolean heading, double linkDensity,
                            String semantics, int domPosition, int depth, String domPath,
                            Element contentGroup) { }

    private record ClassifiedBlock(String text, ParagraphType type, boolean heading) { }

    public record BlockDebug(int index, String tag, int textLength, String paragraphType,
                             boolean kept, String reason, String domPath, String preview) { }

    public record CandidateDebug(String tag, String id, String className, int depth, int textLength,
                                 int paragraphCount, int h1Count, int h2Count, int h3Count,
                                 int articleChildCount, double linkDensity, int score,
                                 String rejectionReason) { }

    public record ArticleExtractionDebugResult(String url, String title, boolean cacheAccepted, boolean refetch,
                                               String titleAnchorTag, String titleAnchorText,
                                               List<CandidateDebug> candidates, String selectedRootTag,
                                               String selectedRootId, String selectedRootClass, int selectedRootScore,
                                               List<BlockDebug> blocks, int boundaryIndex,
                                               String boundaryReason, int cleanTextLength, String cleanerVersion) { }

    private record BoundaryResult(String content, int startIndex, int endIndex, int rawCount,
                                  int keptCount, int removedCount, int tailCutIndex,
                                  boolean newArticleBoundary, String boundaryReason,
                                  List<BlockDebug> blockDebug) { }

    private record Candidate(String content, int score, int textLength, int paragraphCount,
                             int punctuationCount, double linkDensity, int noiseHits,
                             String rootTag, String rootClass, int rootTextLength,
                             int articleStartIndex, int articleEndIndex, int rawParagraphCount,
                             int keptParagraphCount, int removedParagraphCount, int tailCutIndex,
                             boolean newArticleBoundary, String boundaryReason,
                             List<BlockDebug> blockDebug, String rootId, int rootDepth,
                             int h1Count, int h2Count, int h3Count, int articleChildCount) { }

    private record Extraction(Candidate candidate, String source, String strategy, String failureReason,
                              boolean titleAnchorFound, int candidateRootCount) {
        static Extraction success(Candidate candidate, String source, String strategy,
                                  boolean titleAnchorFound, int candidateRootCount) {
            return new Extraction(candidate, source, strategy, "", titleAnchorFound, candidateRootCount);
        }

        static Extraction failed(String reason, boolean titleAnchorFound, int candidateRootCount) {
            return new Extraction(null, "", "NONE", reason, titleAnchorFound, candidateRootCount);
        }

        boolean succeeded() { return candidate != null && !candidate.content().isBlank(); }
        String content() { return candidate == null ? "" : candidate.content(); }
    }

    public ContentResult resolve(ArticleCache article) {
        boolean cacheAccepted = hasReusableFullContent(article);
        log.info("CONTENT_RESOLVE url={} cacheSource={} currentCleanerVersion={} cacheAccepted={} refetch={}",
                safeUrlForLog(article == null ? null : article.getUrl()),
                article == null ? "NONE" : article.getContentSource(), CLEAN_CONTENT_SOURCE,
                cacheAccepted, !cacheAccepted && article != null && isRemoteUrl(article.getUrl()));
        if (cacheAccepted) {
            log.debug("Article content cache hit url={} contentSource={} length={} cleanVersion={}",
                    safeUrlForLog(article.getUrl()), article.getContentSource(), article.getContent().length(),
                    CLEAN_CONTENT_SOURCE);
            return new ContentResult(article.getContent(), article.getContentSource());
        }

        if (isRemoteUrl(article.getUrl())) {
            try {
                Document document = fetchDocument(article.getUrl());
                Extraction extraction = extractBestContent(document, article.getTitle(), article.getDescription());
                if (log.isDebugEnabled()) {
                    logExtractionTrace(buildDebugResult(document, article.getUrl(), article.getTitle(),
                            article.getDescription(), false, true, extraction));
                }
                if (extraction.succeeded()) {
                    Candidate selected = extraction.candidate();
                    String content = abbreviateAtBoundary(selected.content(), MAX_CONTENT_LENGTH);
                    log.info("Article extraction url={} titleAnchorFound={} candidateRootCount={} selectedRootTag={} " +
                                    "selectedRootId={} selectedRootClass={} selectedRootScore={} rootTextLength={} articleStartIndex={} " +
                                    "articleEndIndex={} newArticleBoundaryDetected={} rawParagraphCount={} keptParagraphCount={} " +
                                    "removedParagraphCount={} tailCutIndex={} boundaryReason={} cleanLength={} cleanVersion={}",
                            safeUrlForLog(article.getUrl()), extraction.titleAnchorFound(),
                            extraction.candidateRootCount(), selected.rootTag(), selected.rootId(), selected.rootClass(), selected.score(),
                            selected.rootTextLength(), selected.articleStartIndex(), selected.articleEndIndex(),
                            selected.newArticleBoundary(), selected.rawParagraphCount(), selected.keptParagraphCount(),
                            selected.removedParagraphCount(), selected.tailCutIndex(), selected.boundaryReason(),
                            content.length(), extraction.source());
                    log.info("Article content resolved url={} host={} strategy={} finalLength={} score={} contentSource={}",
                            safeUrlForLog(article.getUrl()), hostOf(article.getUrl()), extraction.strategy(),
                            content.length(), selected.score(), extraction.source());
                    return new ContentResult(content, extraction.source());
                }
                log.warn("Article content unavailable url={} host={} reason={} titleAnchorFound={} candidateRootCount={} contentSource={}",
                        safeUrlForLog(article.getUrl()), hostOf(article.getUrl()), extraction.failureReason(),
                        extraction.titleAnchorFound(), extraction.candidateRootCount(), DESCRIPTION_FALLBACK_SOURCE);
            } catch (Exception e) {
                log.warn("Article content request failed url={} host={} reason={} contentSource={}",
                        safeUrlForLog(article.getUrl()), hostOf(article.getUrl()), conciseReason(e),
                        DESCRIPTION_FALLBACK_SOURCE);
            }
        }

        String fallback = normalizeContent(article.getDescription());
        if (fallback.isBlank() || sameText(fallback, article.getTitle())) {
            fallback = "暂未获取到完整正文，请通过原文链接查看。";
        }
        return new ContentResult(fallback, DESCRIPTION_FALLBACK_SOURCE);
    }

    protected Document fetchDocument(String url) throws IOException {
        return Jsoup.connect(url)
                .timeout((int) Duration.ofSeconds(15).toMillis())
                .maxBodySize(MAX_REMOTE_BODY_SIZE)
                .followRedirects(true)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/126.0 Safari/537.36 AI-News-Agent-Web/1.0")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
                .get();
    }

    public boolean hasReusableFullContent(ArticleCache article) {
        return article != null && isReusableFullContent(article.getContent(), article.getContentSource(),
                article.getTitle(), article.getDescription());
    }

    boolean isReusableFullContent(String content, String source, String title, String description) {
        String normalized = normalizeContent(content);
        if (normalized.isBlank() || isSummaryOnlySource(source) || sameText(normalized, title)) return false;
        String upperSource = source == null ? "" : source.toUpperCase(Locale.ROOT);
        if (upperSource.startsWith("SCRAPED_CLEAN") && !CLEAN_CONTENT_SOURCE.equals(upperSource)) return false;
        if (upperSource.startsWith("STRUCTURED_ARTICLE_BODY") && !STRUCTURED_CONTENT_SOURCE.equals(upperSource)) return false;
        Candidate candidate = candidateFromText(normalized, title, description, 0, 0,
                "CACHE", "", normalized.length(), emptyBoundary(normalized));
        return isValidArticleContent(candidate, title, description) && !hasDirtyTail(normalized);
    }

    public static boolean isSummaryOnlySource(String source) {
        if (source == null || source.isBlank()) return true;
        String normalized = source.toUpperCase(Locale.ROOT);
        return normalized.equals(DESCRIPTION_FALLBACK_SOURCE)
                || normalized.equals(REMOTE_DESCRIPTION_SOURCE)
                || normalized.contains("DESCRIPTION_FALLBACK")
                || normalized.endsWith("_DESCRIPTION");
    }

    String extractContent(Document document, String url, String title) {
        return extractContent(document, url, title, "");
    }

    String extractContent(Document document, String url, String title, String description) {
        return extractBestContent(document, title, description).content();
    }

    /**
     * Creates a local-only extraction trace for tests and development diagnostics. The returned previews are
     * deliberately abbreviated; this method never logs or returns the complete source HTML.
     */
    public ArticleExtractionDebugResult debugExtraction(Document document, String url,
                                                          String title, String description) {
        Extraction extraction = extractBestContent(document, title, description);
        return buildDebugResult(document, url, title, description, false, true, extraction);
    }

    private ArticleExtractionDebugResult buildDebugResult(Document document, String url, String title,
                                                            String description, boolean cacheAccepted,
                                                            boolean refetch, Extraction extraction) {
        Document cleaned = document.clone();
        cleaned.select(BOILERPLATE_SELECTORS).remove();
        Element titleAnchor = findTitleAnchor(cleaned, title);
        List<CandidateDebug> candidates = new ArrayList<>();
        Set<String> fingerprints = new HashSet<>();

        if (titleAnchor != null) {
            Element current = titleAnchor.parent();
            int levels = 0;
            while (current != null && !"body".equals(current.tagName()) && !"html".equals(current.tagName())
                    && levels++ < 7) {
                if (isContainerTag(current)) addCandidateDebug(candidates, fingerprints,
                        candidateFromElement(current, titleAnchor, title, description), title, description);
                current = current.parent();
            }
            addCandidateDebug(candidates, fingerprints,
                    candidateFromSiblingStream(titleAnchor, title, description), title, description);
        }
        for (Element root : findCandidateRoots(cleaned, null)) {
            addCandidateDebug(candidates, fingerprints,
                    candidateFromElement(root, null, title, description), title, description);
        }
        addCandidateDebug(candidates, fingerprints,
                bestStructuredCandidate(document, title, description), title, description);

        Candidate selected = extraction.candidate();
        return new ArticleExtractionDebugResult(safeUrlForLog(url), preview(title), cacheAccepted, refetch,
                titleAnchor == null ? "" : titleAnchor.tagName(),
                titleAnchor == null ? "" : preview(normalizeLine(titleAnchor.text())),
                List.copyOf(candidates), selected == null ? "" : selected.rootTag(),
                selected == null ? "" : selected.rootId(), selected == null ? "" : selected.rootClass(),
                selected == null ? Integer.MIN_VALUE : selected.score(),
                selected == null ? List.of() : selected.blockDebug(),
                selected == null ? -1 : selected.articleEndIndex(),
                selected == null ? extraction.failureReason() : selected.boundaryReason(),
                selected == null ? 0 : selected.textLength(), CLEAN_CONTENT_SOURCE);
    }

    private void addCandidateDebug(List<CandidateDebug> result, Set<String> fingerprints, Candidate candidate,
                                   String title, String description) {
        if (candidate == null) return;
        String fingerprint = candidate.rootTag() + '|' + candidate.rootId() + '|' + candidate.rootClass()
                + '|' + candidate.rootDepth() + '|' + candidate.rootTextLength() + '|' + candidate.articleStartIndex();
        if (!fingerprints.add(fingerprint)) return;
        result.add(new CandidateDebug(candidate.rootTag(), candidate.rootId(), candidate.rootClass(),
                candidate.rootDepth(), candidate.rootTextLength(), candidate.rawParagraphCount(),
                candidate.h1Count(), candidate.h2Count(), candidate.h3Count(), candidate.articleChildCount(),
                candidate.linkDensity(), candidate.score(), candidateRejectionReason(candidate, title, description)));
    }

    private String candidateRejectionReason(Candidate candidate, String title, String description) {
        if (candidate.content().isBlank()) return "EMPTY_CONTENT";
        if (candidate.textLength() < MIN_CONTENT_LENGTH) return "TOO_SHORT";
        if (candidate.score() < MIN_CANDIDATE_SCORE) return "LOW_SCORE";
        if (candidate.paragraphCount() < 2
                && !(candidate.textLength() >= 180 && candidate.punctuationCount() >= 3)) return "TOO_FEW_PARAGRAPHS";
        if (candidate.punctuationCount() < 2 && candidate.paragraphCount() < 3) return "TOO_LITTLE_SENTENCE_STRUCTURE";
        if (candidate.linkDensity() > 0.45) return "HIGH_LINK_DENSITY";
        if (candidate.noiseHits() > Math.max(1, candidate.paragraphCount() / 3)) return "TOO_MUCH_NOISE";
        if (candidate.newArticleBoundary() && candidate.keptParagraphCount() < 2) return "BOUNDARY_BEFORE_BODY";
        if (hasDirtyTail(candidate.content())) return "DIRTY_TAIL";
        if (!hasSingleArticleConsistency(candidate.content(), title)) return "MULTI_ARTICLE_SUSPECTED";
        if (sameText(candidate.content(), title)) return "TITLE_ONLY";
        if (isDescriptionDuplicate(candidate.content(), description)) return "DESCRIPTION_ONLY";
        return "ACCEPTED";
    }

    private void logExtractionTrace(ArticleExtractionDebugResult trace) {
        log.debug("ARTICLE_EXTRACTION_TRACE url={} title={} cacheAccepted={} refetch={} cleanerVersion={} " +
                        "titleAnchorTag={} titleAnchorText={} candidateCount={} selectedRootTag={} selectedRootId={} " +
                        "selectedRootClass={} selectedRootScore={} boundaryIndex={} boundaryReason={} cleanTextLength={}",
                trace.url(), trace.title(), trace.cacheAccepted(), trace.refetch(), trace.cleanerVersion(),
                trace.titleAnchorTag(), trace.titleAnchorText(), trace.candidates().size(), trace.selectedRootTag(),
                trace.selectedRootId(), trace.selectedRootClass(), trace.selectedRootScore(), trace.boundaryIndex(),
                trace.boundaryReason(), trace.cleanTextLength());
        for (int index = 0; index < trace.candidates().size(); index++) {
            CandidateDebug candidate = trace.candidates().get(index);
            log.debug("ARTICLE_CANDIDATE index={} tag={} id={} class={} depth={} textLength={} paragraphCount={} " +
                            "h1Count={} h2Count={} h3Count={} articleChildCount={} linkDensity={} score={} rejectionReason={}",
                    index, candidate.tag(), candidate.id(), candidate.className(), candidate.depth(),
                    candidate.textLength(), candidate.paragraphCount(), candidate.h1Count(), candidate.h2Count(),
                    candidate.h3Count(), candidate.articleChildCount(),
                    String.format(Locale.ROOT, "%.3f", candidate.linkDensity()), candidate.score(),
                    candidate.rejectionReason());
        }
        for (BlockDebug block : trace.blocks()) {
            log.debug("ARTICLE_BLOCK index={} tag={} textLength={} paragraphType={} kept={} reason={} domPath={} preview={}",
                    block.index(), block.tag(), block.textLength(), block.paragraphType(), block.kept(),
                    block.reason(), block.domPath(), block.preview());
        }
    }

    private Extraction extractBestContent(Document document, String title, String description) {
        Document cleaned = document.clone();
        cleaned.select(BOILERPLATE_SELECTORS).remove();
        Element titleAnchor = findTitleAnchor(cleaned, title);
        if (titleAnchor != null) {
            Candidate titleCentered = selectTitleCenteredRoot(titleAnchor, title, description);
            if (isValidArticleContent(titleCentered, title, description)) {
                return Extraction.success(titleCentered, CLEAN_CONTENT_SOURCE, "TITLE_CENTERED",
                        true, countTitleAncestors(titleAnchor));
            }
        }

        Candidate structured = bestStructuredCandidate(document, title, description);
        if (isValidArticleContent(structured, title, description)) {
            return Extraction.success(structured, STRUCTURED_CONTENT_SOURCE, "MATCHED_JSON_LD",
                    titleAnchor != null, 0);
        }

        LinkedHashSet<Element> roots = findCandidateRoots(cleaned, null);
        Candidate selected = selectMinimalSufficientRoot(roots, null, title, description);
        if (isValidArticleContent(selected, title, description)) {
            return Extraction.success(selected, CLEAN_CONTENT_SOURCE, "GENERIC_SINGLE_ARTICLE_FALLBACK",
                    titleAnchor != null, roots.size());
        }

        int bestLength = Math.max(structured == null ? 0 : structured.textLength(),
                selected == null ? 0 : selected.textLength());
        return Extraction.failed("no valid candidate; bestLength=" + bestLength,
                titleAnchor != null, roots.size());
    }

    private Candidate selectTitleCenteredRoot(Element titleAnchor, String title, String description) {
        Element branch = titleAnchor;
        int levels = 0;
        while (branch != null && !"body".equals(branch.tagName()) && !"html".equals(branch.tagName())
                && levels++ < 7) {
            if (branch != titleAnchor && isContainerTag(branch)) {
                Candidate candidate = candidateFromElement(branch, titleAnchor, title, description);
                boolean multipleUnits = hasMultipleIndependentUnits(branch, titleAnchor);
                if (isValidArticleContent(candidate, title, description)
                        && (!multipleUnits || candidate.newArticleBoundary())) {
                    return candidate;
                }
                if (multipleUnits) break;
            }
            Candidate followingSibling = firstValidFollowingSibling(branch, title, description);
            if (followingSibling != null) return followingSibling;
            branch = branch.parent();
        }

        Candidate siblingCandidate = candidateFromSiblingStream(titleAnchor, title, description);
        return isValidArticleContent(siblingCandidate, title, description) ? siblingCandidate : null;
    }

    private Candidate firstValidFollowingSibling(Element branch, String title, String description) {
        Element sibling = branch.nextElementSibling();
        int scanned = 0;
        while (sibling != null && scanned++ < 12) {
            if (isContainerTag(sibling)) {
                Candidate candidate = candidateFromElement(sibling, null, title, description);
                if (isValidArticleContent(candidate, title, description)) return candidate;
            }
            sibling = sibling.nextElementSibling();
        }
        return null;
    }

    private Candidate candidateFromSiblingStream(Element titleAnchor, String title, String description) {
        Element wrapper = new Element("section").addClass("title-sibling-stream article-content");
        Element sibling = titleAnchor.nextElementSibling();
        int consumed = 0;
        while (sibling != null && consumed++ < 80) {
            wrapper.appendChild(sibling.clone());
            sibling = sibling.nextElementSibling();
        }
        if (normalizeLine(wrapper.text()).length() < MIN_CONTENT_LENGTH) return null;
        return candidateFromElement(wrapper, null, title, description);
    }

    private boolean hasMultipleIndependentUnits(Element root, Element titleAnchor) {
        int articleUnits = root.select("article").size();
        if ("article".equals(root.tagName()) && !root.select("article").contains(root)) articleUnits++;
        if (articleUnits > 1) return true;
        int contentGroups = 0;
        for (Element child : root.children()) {
            if (titleAnchor != null && (child == titleAnchor || child.select("*").contains(titleAnchor))) continue;
            String semantics = elementSemantics(child);
            int paragraphCount = child.select("p,blockquote").size();
            if (paragraphCount >= 2 && normalizeLine(child.text()).length() >= MIN_CONTENT_LENGTH
                    && (isContainerTag(child) || semantics.matches(".*(story|news|article|card|item|entry).*"))) {
                contentGroups++;
            }
        }
        return contentGroups > 1;
    }

    private int countTitleAncestors(Element titleAnchor) {
        int count = 0;
        Element current = titleAnchor == null ? null : titleAnchor.parent();
        while (current != null && !"body".equals(current.tagName()) && !"html".equals(current.tagName())
                && count < 7) {
            count++;
            current = current.parent();
        }
        return count;
    }

    private Candidate bestStructuredCandidate(Document document, String title, String description) {
        List<StructuredBody> bodies = new ArrayList<>();
        for (Element script : document.select("script[type=application/ld+json]")) {
            String json = script.data().isBlank() ? script.html() : script.data();
            if (json.isBlank()) continue;
            try {
                collectStructuredBodies(mapper.readTree(json), bodies);
            } catch (Exception e) {
                log.debug("Ignored invalid JSON-LD block reason={}", conciseReason(e));
            }
        }

        Candidate best = null;
        for (StructuredBody body : bodies) {
            if (body.headline() != null && !body.headline().isBlank()
                    && titleSimilarity(body.headline(), title) < 0.45) continue;
            BoundaryResult boundary = cleanStructuredBody(body.body(), title);
            String text = boundary.content();
            int headlineBonus = titleSimilarity(body.headline(), title) >= 0.65 ? 140 : 0;
            Candidate candidate = candidateFromText(text, title, description, 0,
                    (body.articleType() ? 220 : 80) + headlineBonus,
                    "script", "json-ld", normalizeLine(Jsoup.parse(body.body()).text()).length(), boundary);
            if (best == null || candidate.score() > best.score()) best = candidate;
        }
        return best;
    }

    private void collectStructuredBodies(JsonNode node, List<StructuredBody> bodies) {
        if (node == null || node.isNull()) return;
        if (node.isArray()) {
            node.forEach(child -> collectStructuredBodies(child, bodies));
            return;
        }
        if (!node.isObject()) return;
        JsonNode articleBody = node.get("articleBody");
        if (articleBody != null && articleBody.isTextual() && !articleBody.asText().isBlank()) {
            bodies.add(new StructuredBody(articleBody.asText(), node.path("headline").asText(""),
                    isArticleSchemaType(node.get("@type"))));
        }
        node.elements().forEachRemaining(child -> collectStructuredBodies(child, bodies));
    }

    private boolean isArticleSchemaType(JsonNode type) {
        if (type == null) return false;
        if (type.isArray()) {
            for (JsonNode value : type) if (isArticleSchemaType(value)) return true;
            return false;
        }
        String value = type.asText("").toLowerCase(Locale.ROOT);
        return value.equals("article") || value.equals("newsarticle") || value.endsWith("article");
    }

    private BoundaryResult cleanStructuredBody(String raw, String title) {
        if (raw == null || raw.isBlank()) return emptyBoundary("");
        if (raw.contains("<p") || raw.contains("<br") || raw.contains("</div>")) {
            Document fragment = Jsoup.parseBodyFragment(raw);
            fragment.select(BOILERPLATE_SELECTORS).remove();
            Element titleAnchor = findTitleAnchor(fragment, title);
            return extractCurrentArticleBlock(fragment.body(), titleAnchor, title);
        }
        return cleanPlainTextBoundary(raw, title);
    }

    private Element findTitleAnchor(Document document, String title) {
        if (title == null || title.isBlank()) return null;
        Element best = null;
        double bestScore = 0;
        for (Element candidate : document.select(
                "h1,h2,h3,[itemprop=headline],[property=headline],.article-title,.article_title," +
                        ".post-title,.post_title,.news-title,.news_title,.detail-title,.title")) {
            String text = normalizeLine(candidate.text());
            if (text.length() < 4 || text.length() > Math.max(180, title.length() * 3)) continue;
            double score = titleSimilarity(text, title);
            if ("h1".equals(candidate.tagName())) score += 0.08;
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return bestScore >= 0.62 ? best : null;
    }

    private double titleSimilarity(String candidate, String title) {
        String left = comparable(candidate);
        String right = comparable(title);
        if (left.isBlank() || right.isBlank()) return 0;
        if (left.equals(right)) return 1;
        double containment = 0;
        if (left.contains(right) || right.contains(left)) {
            containment = (double) Math.min(left.length(), right.length()) / Math.max(left.length(), right.length());
        }
        return Math.max(containment, diceSimilarity(left, right));
    }

    private LinkedHashSet<Element> findCandidateRoots(Document document, Element titleAnchor) {
        LinkedHashSet<Element> roots = new LinkedHashSet<>();
        if (titleAnchor != null) {
            Element current = titleAnchor.parent();
            int levels = 0;
            while (current != null && !"body".equals(current.tagName()) && !"html".equals(current.tagName())
                    && levels++ < 7) {
                if (isContainerTag(current)) roots.add(current);
                current = current.parent();
            }
            Element sibling = titleAnchor.nextElementSibling();
            if (sibling != null && isContainerTag(sibling)) roots.add(sibling);
        }
        for (String selector : ARTICLE_SELECTORS) {
            for (Element root : document.select(selector)) {
                if (roots.size() >= MAX_CANDIDATE_ROOTS) break;
                roots.add(root);
            }
        }
        for (Element root : document.select("article,main,section,div")) {
            if (roots.size() >= MAX_CANDIDATE_ROOTS) break;
            if (normalizeLine(root.text()).length() < MIN_CONTENT_LENGTH) continue;
            if (root.select("p,blockquote").size() < 2 && root.select("[itemprop=articleBody]").isEmpty()) continue;
            roots.add(root);
        }
        return roots;
    }

    private boolean isContainerTag(Element element) {
        return Set.of("article", "main", "section", "div").contains(element.tagName());
    }

    private Candidate selectMinimalSufficientRoot(Iterable<Element> roots, Element titleAnchor,
                                                   String title, String description) {
        List<Candidate> candidates = new ArrayList<>();
        for (Element root : roots) {
            if ("body".equals(root.tagName()) || "html".equals(root.tagName())) continue;
            int rootLength = normalizeLine(root.text()).length();
            if (rootLength < MIN_CONTENT_LENGTH) continue;
            Candidate candidate = candidateFromElement(root, titleAnchor, title, description);
            if (candidate.content().isBlank()) continue;
            candidates.add(candidate);
        }
        return candidates.stream().max(Comparator.comparingInt(Candidate::score)).orElse(null);
    }

    private Candidate candidateFromElement(Element root, Element titleAnchor, String title, String description) {
        int rootLength = normalizeLine(root.text()).length();
        int linkLength = normalizeLine(root.select("a").text()).length();
        double linkDensity = rootLength == 0 ? 0 : Math.min(1.0, (double) linkLength / rootLength);
        BoundaryResult boundary = extractCurrentArticleBlock(root, titleAnchor, title);
        String semantics = elementSemantics(root);

        int extraScore = semanticScore(semantics);
        int anchorDistance = titleAnchor == null ? -1 : ancestorDistance(titleAnchor, root);
        if (anchorDistance >= 0) extraScore += Math.max(180, 650 - anchorDistance * 70);
        else if (isNearTitleAnchor(titleAnchor, root)) extraScore += 480;
        else if (titleAnchor != null) extraScore -= 120;

        int articleCount = distinctDescendantCount(root, "article");
        int h1Count = root.select("h1").size();
        int headingCount = root.select("h2,h3").size();
        int metadataCount = countMetadataBlocks(root);
        int directChildren = root.childrenSize();
        int contamination = Math.max(0, rootLength - boundary.content().replace("\n", "").length());

        extraScore -= Math.max(0, articleCount - 1) * 900;
        extraScore -= Math.max(0, h1Count - 1) * 550;
        extraScore -= Math.max(0, headingCount - 5) * 100;
        extraScore -= Math.max(0, metadataCount - 1) * 240;
        extraScore -= Math.max(0, directChildren - 60) * 8;
        extraScore -= Math.min(1_200, contamination / 2);
        if ("main".equals(root.tagName())) extraScore -= 220;
        if (looksLikeFeed(root, linkDensity, articleCount, headingCount)) extraScore -= 1_100;
        if (boundary.newArticleBoundary()) extraScore -= 120;

        Candidate candidate = candidateFromText(boundary.content(), title, description, linkDensity, extraScore,
                root.tagName(), compactClass(root.className()), rootLength, boundary);
        return withRootDiagnostics(candidate, root);
    }

    private BoundaryResult extractCurrentArticleBlock(Element root, Element titleAnchor, String title) {
        List<RawBlock> blocks = extractBlocks(root, titleAnchor);
        if (blocks.isEmpty()) {
            String plain = cleanPlainText(root.wholeText(), title);
            return new BoundaryResult(plain, 0, splitParagraphs(plain).size(),
                    splitParagraphs(plain).size(), splitParagraphs(plain).size(), 0, -1, false,
                    "NO_BOUNDARY", List.of());
        }

        List<ClassifiedBlock> classified = new ArrayList<>();
        List<String> articleContext = new ArrayList<>();
        int articleParagraphs = 0;
        int boundaryIndex = blocks.size();
        boolean newArticle = false;
        String boundaryReason = "END_OF_ROOT";
        Element activeGroup = null;
        for (int index = 0; index < blocks.size(); index++) {
            RawBlock block = blocks.get(index);
            ParagraphType type;
            boolean shareControlSequence = isShareControlSequence(blocks, index);
            if (shareControlSequence && articleParagraphs >= 2) {
                boundaryIndex = index;
                boundaryReason = "SHARE_CONTROL_SEQUENCE_BOUNDARY";
                log.debug("Stopped article at share controls index={} length={}", index, block.text().length());
                break;
            } else if (shareControlSequence) {
                type = ParagraphType.NAVIGATION;
            } else if (!block.heading()
                    && isStructureReset(blocks, index, articleContext, articleParagraphs, activeGroup, root)) {
                type = ParagraphType.NEW_ARTICLE_TITLE;
                boundaryReason = "STRUCTURE_RESET_SIGNAL+TOPIC_RESET_SIGNAL";
            } else if (!block.heading()
                    && isTextualTitleBoundary(blocks, index, title, articleContext, articleParagraphs)) {
                type = ParagraphType.NEW_ARTICLE_TITLE;
                boundaryReason = "TEXTUAL_TITLE_SIGNAL+TOPIC_RESET_SIGNAL";
            } else if (block.heading()) {
                type = classifyHeading(blocks, index, title, articleContext, articleParagraphs, root, titleAnchor);
            } else {
                type = classifyParagraph(block, index, blocks.size());
            }
            if (type == ParagraphType.NEW_ARTICLE_TITLE) {
                boundaryIndex = index;
                newArticle = true;
                if ("END_OF_ROOT".equals(boundaryReason)) {
                    boundaryReason = "NEW_TITLE_SIGNAL+NEW_CONTENT_BLOCK_SIGNAL";
                }
                log.debug("Removed article block type={} length={}", type, block.text().length());
                break;
            }
            classified.add(new ClassifiedBlock(block.text(), type, block.heading()));
            if (type == ParagraphType.ARTICLE) {
                articleParagraphs++;
                articleContext.add(block.text());
                if (activeGroup == null) activeGroup = block.contentGroup();
            } else if (type == ParagraphType.SECTION_HEADING) {
                articleContext.add(block.text());
            }
        }

        int tailCut = detectTailBoundary(classified);
        int effectiveEnd = Math.min(boundaryIndex, tailCut >= 0 ? tailCut : classified.size());
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        int firstKept = -1;
        for (int index = 0; index < effectiveEnd; index++) {
            ClassifiedBlock block = classified.get(index);
            if (block.type() == ParagraphType.ARTICLE || block.type() == ParagraphType.SECTION_HEADING) {
                if (firstKept < 0) firstKept = index;
                unique.add(block.text());
            } else {
                log.debug("Removed article block type={} length={}", block.type(), block.text().length());
            }
        }
        for (int index = effectiveEnd; index < classified.size(); index++) {
            ClassifiedBlock block = classified.get(index);
            log.debug("Removed article block type={} length={}", block.type(), block.text().length());
        }
        String content = String.join("\n\n", unique).trim();
        int removed = blocks.size() - unique.size();
        if (!newArticle && tailCut >= 0) boundaryReason = "TAIL_NOISE_SEQUENCE";
        List<BlockDebug> blockDebug = buildBlockDebug(blocks, classified, effectiveEnd, boundaryIndex,
                tailCut, boundaryReason);
        return new BoundaryResult(content, Math.max(0, firstKept), effectiveEnd, blocks.size(),
                unique.size(), Math.max(0, removed), tailCut, newArticle,
                boundaryReason, blockDebug);
    }

    private boolean isStructureReset(List<RawBlock> blocks, int index, List<String> context,
                                     int articleParagraphs, Element activeGroup, Element root) {
        if (articleParagraphs < 2 || activeGroup == null) return false;
        RawBlock current = blocks.get(index);
        Element newGroup = current.contentGroup();
        if (newGroup == null || newGroup == activeGroup || isAncestorOf(activeGroup, newGroup)
                || isAncestorOf(newGroup, activeGroup)) return false;
        int followingInGroup = 0;
        List<String> newContext = new ArrayList<>();
        for (int i = index; i < blocks.size() && newContext.size() < 4; i++) {
            RawBlock next = blocks.get(i);
            if (next.contentGroup() != newGroup) continue;
            if (!next.heading()) {
                followingInGroup++;
                newContext.add(next.text());
            }
        }
        boolean directSiblingGroups = activeGroup.parent() == root && newGroup.parent() == root;
        String semantics = elementSemantics(newGroup);
        boolean independentStructure = directSiblingGroups || hasParallelContentGroups(newGroup)
                || "article".equals(newGroup.tagName())
                || semantics.matches(".*(story|news|article|card|item|entry|content-block).*" );
        if (!independentStructure || followingInGroup < 2) return false;
        String currentContext = String.join(" ", context.stream().limit(4).toList());
        return topicOverlap(String.join(" ", newContext), currentContext) < 0.08;
    }

    private boolean isShareControlSequence(List<RawBlock> blocks, int index) {
        if (index < 0 || index >= blocks.size()) return false;
        RawBlock current = blocks.get(index);
        if (current.text().length() > 48) return false;
        if (hasNoiseSemantic(current.semantics(), "share", "social")) return true;
        boolean qr = looksLikeQrControl(current.text());
        boolean share = looksLikeShareAudienceControl(current.text());
        for (int i = Math.max(0, index - 2); i < Math.min(blocks.size(), index + 3); i++) {
            if (i == index) continue;
            String nearby = blocks.get(i).text();
            if ((qr && looksLikeShareAudienceControl(nearby)) || (share && looksLikeQrControl(nearby))) return true;
        }
        return false;
    }

    private boolean looksLikeQrControl(String text) {
        String normalized = normalizeLine(text);
        return normalized.length() <= 32
                && (normalized.contains("扫码") || normalized.contains("二维码"))
                && (normalized.contains("微信") || normalized.contains("扫码"));
    }

    private boolean looksLikeShareAudienceControl(String text) {
        String normalized = normalizeLine(text);
        return normalized.length() <= 32 && normalized.contains("分享")
                && (normalized.contains("好友") || normalized.contains("朋友圈") || normalized.contains("微信"));
    }

    private boolean isTextualTitleBoundary(List<RawBlock> blocks, int index, String currentTitle,
                                             List<String> context, int articleParagraphs) {
        if (articleParagraphs < 2 || index < 2 || index >= blocks.size()) return false;
        String text = blocks.get(index).text();
        if (text.length() < 12 || text.length() > 80 || endsLikeSentence(text)) return false;
        if (titleSimilarity(text, currentTitle) >= 0.48 || isMetadata(text) || isRelatedHeading(text)) return false;

        List<String> following = new ArrayList<>();
        for (int i = index + 1; i < Math.min(blocks.size(), index + 6) && following.size() < 3; i++) {
            RawBlock next = blocks.get(i);
            if (next.heading() || isMetadata(next.text())) continue;
            if (classifyParagraph(next, i, blocks.size()) == ParagraphType.ARTICLE) following.add(next.text());
        }
        if (following.size() < 2) return false;

        String currentContext = String.join(" ", context.stream().limit(4).toList());
        String followingContext = String.join(" ", following);
        boolean topicReset = topicOverlap(followingContext, currentContext) < 0.06
                && topicOverlap(text, currentContext) < 0.08;
        boolean titleLeadsFollowing = topicIntersectionCount(text, followingContext) >= 2;
        return topicReset && (looksLikeNewsTitle(text) || titleLeadsFollowing);
    }

    private boolean endsLikeSentence(String text) {
        String normalized = normalizeLine(text);
        return normalized.endsWith("。") || normalized.endsWith("；") || normalized.endsWith("！")
                || normalized.endsWith("？") || normalized.endsWith(".") || normalized.endsWith("!")
                || normalized.endsWith("?");
    }

    private int topicIntersectionCount(String left, String right) {
        Set<String> intersection = new HashSet<>(topicTokens(left));
        intersection.retainAll(topicTokens(right));
        return intersection.size();
    }

    private boolean isAncestorOf(Element ancestor, Element element) {
        if (ancestor == null || element == null) return false;
        Element current = element.parent();
        while (current != null) {
            if (current == ancestor) return true;
            current = current.parent();
        }
        return false;
    }

    private List<BlockDebug> buildBlockDebug(List<RawBlock> blocks, List<ClassifiedBlock> classified,
                                             int effectiveEnd, int boundaryIndex, int tailCut,
                                             String boundaryReason) {
        List<BlockDebug> result = new ArrayList<>();
        for (int index = 0; index < blocks.size(); index++) {
            RawBlock raw = blocks.get(index);
            String type;
            boolean kept = false;
            String reason;
            if (index >= boundaryIndex) {
                type = index == boundaryIndex
                        ? (boundaryReason.startsWith("SHARE_CONTROL")
                        ? ParagraphType.NAVIGATION.name() : ParagraphType.NEW_ARTICLE_TITLE.name())
                        : "SKIPPED_AFTER_BOUNDARY";
                reason = index == boundaryIndex ? boundaryReason : "SKIPPED_AFTER_BOUNDARY";
            } else if (index < classified.size()) {
                ParagraphType classifiedType = classified.get(index).type();
                type = classifiedType.name();
                kept = index < effectiveEnd && (classifiedType == ParagraphType.ARTICLE
                        || classifiedType == ParagraphType.SECTION_HEADING);
                if (kept) reason = classifiedType == ParagraphType.ARTICLE ? "KEEP_ARTICLE" : "KEEP_SECTION_HEADING";
                else if (tailCut >= 0 && index >= tailCut) reason = "TAIL_AFTER_BOUNDARY";
                else reason = "FILTER_" + classifiedType.name();
            } else {
                type = "SKIPPED";
                reason = "SKIPPED_AFTER_BOUNDARY";
            }
            result.add(new BlockDebug(index, raw.element().tagName(), raw.text().length(), type,
                    kept, reason, raw.domPath(), preview(raw.text())));
        }
        return List.copyOf(result);
    }

    private List<RawBlock> extractBlocks(Element root, Element titleAnchor) {
        List<Element> order = root.getAllElements();
        Map<Element, Integer> positions = new IdentityHashMap<>();
        for (int i = 0; i < order.size(); i++) positions.put(order.get(i), i);
        int anchorPosition = titleAnchor != null && root != titleAnchor && root.select("*" ).contains(titleAnchor)
                ? positions.getOrDefault(titleAnchor, -1) : -1;
        LinkedHashSet<Element> selected = new LinkedHashSet<>(root.select("p,h1,h2,h3,h4,blockquote,header"));
        for (Element element : root.select("div,section,span,strong,a")) {
            if (isTitleLikeElement(element)) selected.add(element);
        }
        List<Element> ordered = selected.stream()
                .sorted(Comparator.comparingInt(element -> positions.getOrDefault(element, Integer.MAX_VALUE)))
                .toList();
        List<RawBlock> result = new ArrayList<>();
        for (Element block : ordered) {
            int position = positions.getOrDefault(block, Integer.MAX_VALUE);
            if (anchorPosition >= 0 && position <= anchorPosition) continue;
            if (hasSelectedBlockAncestor(block, root)) continue;
            String text = normalizeLine(block.text());
            if (text.isBlank()) continue;
            int linkLength = normalizeLine(block.select("a").text()).length();
            double linkDensity = text.isBlank() ? 0 : Math.min(1.0, (double) linkLength / text.length());
            boolean heading = Set.of("h1", "h2", "h3", "h4", "header").contains(block.tagName())
                    || isTitleLikeElement(block);
            result.add(new RawBlock(block, text, heading, linkDensity, elementSemantics(block), position,
                    domDepth(block, root), domPath(block, root), nearestContentGroup(block, root)));
        }
        return result;
    }

    private boolean isTitleLikeElement(Element element) {
        String text = normalizeLine(element.ownText());
        if (text.length() < 7 || text.length() > 100 || countSentencePunctuation(text) > 1) return false;
        String semantics = elementSemantics(element);
        boolean semanticTitle = semantics.matches(".*(title|headline|subject|story-name|news-name).*" );
        boolean emphasized = Set.of("strong", "header").contains(element.tagName())
                && element.select("p,div,section").isEmpty();
        return semanticTitle || emphasized;
    }

    private boolean hasSelectedBlockAncestor(Element block, Element root) {
        Element parent = block.parent();
        while (parent != null && parent != root) {
            if (Set.of("p", "h1", "h2", "h3", "h4", "header", "blockquote").contains(parent.tagName())) return true;
            parent = parent.parent();
        }
        return false;
    }

    private int domDepth(Element element, Element root) {
        int depth = 0;
        Element current = element;
        while (current != null && current != root) {
            current = current.parent();
            depth++;
        }
        return depth;
    }

    private String domPath(Element element, Element root) {
        List<String> parts = new ArrayList<>();
        Element current = element;
        while (current != null) {
            String part = current.tagName();
            if (!current.id().isBlank()) part += "#" + current.id();
            else if (!current.className().isBlank()) part += "." + current.className().replace(' ', '.');
            parts.add(0, part);
            if (current == root || parts.size() >= 7) break;
            current = current.parent();
        }
        return String.join(">", parts);
    }

    private Element nearestContentGroup(Element block, Element root) {
        Element current = block.parent();
        while (current != null && current != root) {
            String semantics = elementSemantics(current);
            boolean directStructuredSibling = current.parent() == root && isContainerTag(current);
            boolean parallelContentGroup = hasParallelContentGroups(current);
            if ((directStructuredSibling || parallelContentGroup || Set.of("article", "section").contains(current.tagName())
                    || semantics.matches(".*(story|news|article|card|item|entry|content-block).*"))
                    && current.select("p,blockquote").size() >= 2
                    && normalizeLine(current.text()).length() >= MIN_CONTENT_GROUP_LENGTH) {
                return current;
            }
            current = current.parent();
        }
        return root;
    }

    private boolean hasParallelContentGroups(Element candidate) {
        Element parent = candidate == null ? null : candidate.parent();
        if (parent == null) return false;
        int groups = 0;
        for (Element sibling : parent.children()) {
            if (!isContainerTag(sibling)) continue;
            if (sibling.select("p,blockquote").size() < 2) continue;
            if (normalizeLine(sibling.text()).length() < MIN_CONTENT_GROUP_LENGTH) continue;
            if (++groups >= 2) return true;
        }
        return false;
    }

    private ParagraphType classifyHeading(List<RawBlock> blocks, int index, String title,
                                           List<String> context, int articleParagraphs,
                                           Element root, Element titleAnchor) {
        RawBlock block = blocks.get(index);
        String text = block.text();
        if (sameText(text, title)) return ParagraphType.METADATA;
        if (isRelatedHeading(text) || hasNoiseSemantic(block.semantics(), "related", "recommend")) {
            return ParagraphType.RELATED_CONTENT;
        }
        if (isNewArticleTitle(blocks, index, title, context, articleParagraphs, root, titleAnchor)) {
            return ParagraphType.NEW_ARTICLE_TITLE;
        }
        if (isMetadata(text)) return ParagraphType.METADATA;
        if (isStrongBoilerplate(text, index, blocks.size())) return classifyBoilerplate(text);
        return ParagraphType.SECTION_HEADING;
    }

    private ParagraphType classifyParagraph(RawBlock block, int index, int total) {
        String text = block.text();
        boolean tail = index >= Math.max(2, total / 2);
        if (hasNoiseSemantic(block.semantics(), "comment")) return ParagraphType.COMMENT;
        if (hasNoiseSemantic(block.semantics(), "nav", "breadcrumb", "pagination", "share")) {
            return ParagraphType.NAVIGATION;
        }
        if (hasNoiseSemantic(block.semantics(), "related", "recommend", "feed", "card")) {
            return ParagraphType.RELATED_CONTENT;
        }
        if (hasNoiseSemantic(block.semantics(), "advert", "promo", "download")) return ParagraphType.PROMOTION;
        if (block.linkDensity() > 0.7 && text.length() < 260) return ParagraphType.NAVIGATION;
        if (isMetadata(text)) return isLabeledSourceInfo(text)
                ? ParagraphType.SOURCE_INFO : ParagraphType.METADATA;
        if (isSourceAggregationParagraph(text, tail)) return ParagraphType.SOURCE_AGGREGATION;
        if (isStrongBoilerplate(text, index, total)) return classifyBoilerplate(text);
        if (isPromotion(text, tail)) return ParagraphType.PROMOTION;
        if (isRelatedHeading(text)) return ParagraphType.RELATED_CONTENT;
        return ParagraphType.ARTICLE;
    }

    private ParagraphType classifyBoilerplate(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("copyright") || lower.contains("all rights reserved")
                || text.contains("版权") || text.contains("著作权")) return ParagraphType.COPYRIGHT;
        return ParagraphType.DISCLAIMER;
    }

    private boolean isNewArticleTitle(List<RawBlock> blocks, int index, String currentTitle,
                                      List<String> context, int articleParagraphs,
                                      Element root, Element titleAnchor) {
        if (articleParagraphs < 2 || index < 2) return false;
        RawBlock candidate = blocks.get(index);
        String text = candidate.text();
        if (text.length() < 7 || text.length() > 80 || countSentencePunctuation(text) > 1) return false;
        if (titleSimilarity(text, currentTitle) >= 0.48) return false;

        int followingParagraphs = 0;
        boolean followingMetadata = false;
        for (int i = index + 1; i < Math.min(blocks.size(), index + 5); i++) {
            RawBlock following = blocks.get(i);
            if (isMetadata(following.text())) followingMetadata = true;
            if (!following.heading() && classifyParagraph(following, i, blocks.size()) == ParagraphType.ARTICLE) {
                followingParagraphs++;
            }
        }
        boolean distinctArticle = belongsToDifferentArticle(candidate.element(), titleAnchor, root);
        boolean titleShape = looksLikeNewsTitle(text);
        double continuity = topicOverlap(text, String.join(" ", context));
        int signals = 0;
        if ("h1".equals(candidate.element().tagName())) signals += 2; else signals++;
        if (titleShape) signals++;
        if (followingMetadata) signals += 2;
        if (followingParagraphs >= 2) signals++;
        if (distinctArticle) signals += 2;
        if (continuity < 0.10) signals++;
        return signals >= 4 && (followingMetadata || distinctArticle || (titleShape && followingParagraphs >= 2));
    }

    private boolean belongsToDifferentArticle(Element candidate, Element titleAnchor, Element root) {
        Element candidateArticle = closestAncestor(candidate, "article");
        Element titleArticle = closestAncestor(titleAnchor, "article");
        if (candidateArticle == null) return false;
        if (titleArticle != null) return candidateArticle != titleArticle;
        return candidateArticle != root && root.select("article").size() > 1;
    }

    private Element closestAncestor(Element element, String tag) {
        Element current = element;
        while (current != null) {
            if (tag.equals(current.tagName())) return current;
            current = current.parent();
        }
        return null;
    }

    private int detectTailBoundary(List<ClassifiedBlock> blocks) {
        int articleCount = 0;
        for (int index = 0; index < blocks.size(); index++) {
            ParagraphType type = blocks.get(index).type();
            if (type == ParagraphType.ARTICLE) articleCount++;
            if (articleCount < 2 || !isTailType(type)) continue;
            int remainingArticle = 0;
            int tailSignals = 0;
            for (int i = index; i < blocks.size(); i++) {
                ParagraphType next = blocks.get(i).type();
                if (next == ParagraphType.ARTICLE || next == ParagraphType.SECTION_HEADING) remainingArticle++;
                if (isTailType(next)) tailSignals++;
            }
            int lookAheadNoise = 0;
            for (int i = index; i < Math.min(blocks.size(), index + 3); i++) {
                if (isTailType(blocks.get(i).type())) lookAheadNoise++;
            }
            if (remainingArticle == 0 || (tailSignals >= 2 && lookAheadNoise >= 2 && remainingArticle <= 1)) {
                return index;
            }
        }
        return -1;
    }

    private boolean isTailType(ParagraphType type) {
        return switch (type) {
            case SOURCE_AGGREGATION, DISCLAIMER, COPYRIGHT, PROMOTION, RELATED_CONTENT,
                    NAVIGATION, COMMENT, NEW_ARTICLE_TITLE -> true;
            default -> false;
        };
    }

    private boolean isMetadata(String text) {
        String normalized = normalizeLine(text);
        if (normalized.length() > 180) return false;
        boolean labeled = normalized.matches("^(?i)(?:(?:本文|文章)\\s*)?"
                + "(?:来源|作者|责编|编辑|责任编辑|记者|source|author)\\s*[:：].*");
        boolean dateWithLabel = DATE_TIME.matcher(normalized).matches()
                && normalized.matches(".*(?:来源|作者|责编|编辑|记者|source|author).*" );
        return labeled || dateWithLabel;
    }

    private boolean isLabeledSourceInfo(String text) {
        String normalized = normalizeLine(text);
        return normalized.length() <= 180 && normalized.matches(
                "^(?i)(?:(?:本文|文章)\\s*)?(?:来源|source)\\s*[:：].*");
    }

    private boolean isSourceAggregationParagraph(String text, boolean tail) {
        if (!tail || text.length() > 220) return false;
        String normalized = normalizeLine(text);
        boolean sourceLead = normalized.matches("^(?:来源|综合|稿源|据|消息汇总|信息来源)\\s*[:：]?.*");
        int separators = countMatches(normalized, "[、,，;；/｜|]");
        int institutionHints = countMatches(normalized,
                "(?:网|报|台|社|媒体|新闻中心|信息中心|研究院|协会|机构|公司|集团)(?=[、,，;；/｜|）)\\s]|$)");
        boolean wrapped = (normalized.startsWith("（") && normalized.endsWith("）"))
                || (normalized.startsWith("(") && normalized.endsWith(")"));
        boolean aggregationCue = normalized.matches(".*(?:综合自?|来源|稿源|等)[）)]?$");
        boolean sourceListShape = countSentencePunctuation(normalized) <= 1;
        if (sourceLead) return separators >= 2 && institutionHints >= 2 && sourceListShape;
        return wrapped && aggregationCue && separators >= 2 && institutionHints >= 3 && sourceListShape;
    }

    private boolean isStrongBoilerplate(String text, int index, int total) {
        String lower = text.toLowerCase(Locale.ROOT);
        boolean tail = index >= Math.max(2, total / 2);
        int chinese = markerCount(text, CHINESE_DISCLAIMER_MARKERS);
        int english = markerCount(lower, ENGLISH_DISCLAIMER_MARKERS);
        boolean rightsCombination = (text.contains("版权") || text.contains("著作权") || text.contains("侵权"))
                && (text.contains("转载") || text.contains("授权") || text.contains("联系") || text.contains("责任"));
        boolean platformCombination = text.contains("平台") && chinese >= 4;
        boolean labeledNotice = lower.matches("^(?:notice|disclaimer|copyright|版权声明|免责声明)\\s*[:：]?.*");
        return (tail && (chinese >= 4 || english >= 3 || rightsCombination || platformCombination))
                || (labeledNotice && (chinese >= 3 || english >= 2));
    }

    private boolean isPromotion(String text, boolean tail) {
        if (!tail || text.length() > 180) return false;
        int markers = markerCount(text, Set.of("APP", "客户端", "扫码", "下载", "关注", "公众号", "打开", "阅读原文"));
        return markers >= 2;
    }

    private boolean isRelatedHeading(String text) {
        String compact = normalizeLine(text).replaceAll("[:：]$", "");
        return RELATED_HEADINGS.contains(compact);
    }

    private boolean looksLikeNewsTitle(String text) {
        String normalized = normalizeLine(text);
        if (normalized.length() < 10 || normalized.length() > 60) return false;
        if (normalized.endsWith("。") || normalized.endsWith("；")) return false;
        return NEWS_TITLE_ACTION.matcher(normalized).matches() || normalized.contains("：") || normalized.contains("！");
    }

    private double topicOverlap(String left, String right) {
        Set<String> first = topicTokens(left);
        Set<String> second = topicTokens(right);
        if (first.isEmpty() || second.isEmpty()) return 0;
        Set<String> intersection = new HashSet<>(first);
        intersection.retainAll(second);
        Set<String> union = new HashSet<>(first);
        union.addAll(second);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }

    private Set<String> topicTokens(String value) {
        String normalized = Normalizer.normalize(normalizeLine(value), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        Set<String> tokens = new HashSet<>();
        Matcher ascii = ASCII_WORD.matcher(normalized);
        while (ascii.find()) tokens.add(ascii.group());
        String han = normalized.replaceAll("[^\\p{IsHan}]", "");
        for (int i = 0; i + 1 < han.length(); i++) {
            String pair = han.substring(i, i + 2);
            if (!Set.of("的是", "一个", "进行", "以及", "相关", "表示", "目前", "已经", "可以").contains(pair)) {
                tokens.add(pair);
            }
        }
        return tokens;
    }

    private String cleanPlainText(String raw, String title) {
        return cleanPlainTextBoundary(raw, title).content();
    }

    private BoundaryResult cleanPlainTextBoundary(String raw, String title) {
        String normalized = normalizeContent(raw);
        if (normalized.isBlank()) return emptyBoundary("");
        Element wrapper = new Element("section").addClass("plain-text-content-stream");
        for (String value : normalized.split("(?:\\r?\\n){1,}")) {
            String line = normalizeLine(value);
            if (!line.isBlank() && !sameText(line, title)) wrapper.appendElement("p").text(line);
        }
        if (wrapper.children().isEmpty()) return emptyBoundary("");
        return extractCurrentArticleBlock(wrapper, null, title);
    }

    private Candidate candidateFromText(String content, String title, String description,
                                        double linkDensity, int extraScore, String rootTag,
                                        String rootClass, int rootTextLength, BoundaryResult boundary) {
        String normalized = normalizeContent(content);
        List<String> paragraphs = splitParagraphs(normalized);
        int length = normalized.replace("\n", "").length();
        int punctuation = countSentencePunctuation(normalized);
        int noiseHits = countNoiseHits(normalized);
        int score = Math.min(length, 1_800) / 3
                + Math.min(paragraphs.size(), 12) * 90
                + Math.min(punctuation, 35) * 9
                + extraScore
                - (int) (Math.min(length, 3_000) * linkDensity)
                - noiseHits * 180;
        if (sameText(normalized, title)) score -= 1_000;
        if (isDescriptionDuplicate(normalized, description)) score -= 1_000;
        return new Candidate(normalized, score, length, paragraphs.size(), punctuation, linkDensity, noiseHits,
                rootTag, rootClass, rootTextLength, boundary.startIndex(), boundary.endIndex(),
                boundary.rawCount(), boundary.keptCount(), boundary.removedCount(), boundary.tailCutIndex(),
                boundary.newArticleBoundary(), boundary.boundaryReason(), boundary.blockDebug(),
                "", 0, 0, 0, 0, 0);
    }

    private Candidate withRootDiagnostics(Candidate candidate, Element root) {
        int depth = 0;
        Element current = root;
        while (current.parent() != null) {
            depth++;
            current = current.parent();
        }
        return new Candidate(candidate.content(), candidate.score(), candidate.textLength(),
                candidate.paragraphCount(), candidate.punctuationCount(), candidate.linkDensity(),
                candidate.noiseHits(), candidate.rootTag(), candidate.rootClass(), candidate.rootTextLength(),
                candidate.articleStartIndex(), candidate.articleEndIndex(), candidate.rawParagraphCount(),
                candidate.keptParagraphCount(), candidate.removedParagraphCount(), candidate.tailCutIndex(),
                candidate.newArticleBoundary(), candidate.boundaryReason(), candidate.blockDebug(),
                root.id(), depth, root.select("h1").size(), root.select("h2").size(),
                root.select("h3").size(), distinctDescendantCount(root, "article"));
    }

    boolean isValidArticleContent(String content, String title, String description) {
        Candidate candidate = candidateFromText(content, title, description, 0, 0,
                "TEXT", "", content == null ? 0 : content.length(), emptyBoundary(content));
        return isValidArticleContent(candidate, title, description);
    }

    private boolean isValidArticleContent(Candidate candidate, String title, String description) {
        if (candidate == null || candidate.content().isBlank()) return false;
        if (candidate.textLength() < MIN_CONTENT_LENGTH || candidate.score() < MIN_CANDIDATE_SCORE) return false;
        if (candidate.paragraphCount() < 2
                && !(candidate.textLength() >= 180 && candidate.punctuationCount() >= 3)) return false;
        if (candidate.punctuationCount() < 2 && candidate.paragraphCount() < 3) return false;
        if (candidate.linkDensity() > 0.45) return false;
        if (candidate.noiseHits() > Math.max(1, candidate.paragraphCount() / 3)) return false;
        if (candidate.newArticleBoundary() && candidate.keptParagraphCount() < 2) return false;
        if (hasDirtyTail(candidate.content())) return false;
        if (!hasSingleArticleConsistency(candidate.content(), title)) return false;
        return !sameText(candidate.content(), title) && !isDescriptionDuplicate(candidate.content(), description);
    }

    private boolean hasSingleArticleConsistency(String content, String title) {
        String normalized = normalizeContent(content);
        if (!normalized.equals(cleanPlainText(normalized, title))) return false;
        List<String> paragraphs = splitParagraphs(content);
        int metadataBlocks = (int) paragraphs.stream().filter(this::isMetadata).count();
        if (metadataBlocks > 1) return false;
        String openingContext = String.join(" ", paragraphs.stream().limit(3).toList());
        for (int index = 2; index < paragraphs.size(); index++) {
            String line = paragraphs.get(index);
            if (!looksLikeNewsTitle(line) || titleSimilarity(line, title) >= 0.48) continue;
            boolean nextMetadata = index + 1 < paragraphs.size() && isMetadata(paragraphs.get(index + 1));
            int following = Math.max(0, paragraphs.size() - index - 1);
            boolean lowContinuityLateTitle = index >= paragraphs.size() / 2 && line.length() >= 14
                    && countSentencePunctuation(line) == 0 && following >= 2
                    && topicOverlap(line, openingContext) < 0.05;
            if (nextMetadata || lowContinuityLateTitle) return false;
        }
        return true;
    }

    private boolean hasDirtyTail(String content) {
        List<String> paragraphs = splitParagraphs(content);
        int start = Math.max(0, paragraphs.size() - 3);
        for (int index = start; index < paragraphs.size(); index++) {
            String line = paragraphs.get(index);
            if (isSourceAggregationParagraph(line, true)
                    || isStrongBoilerplate(line, index, paragraphs.size())
                    || isPromotion(line, true) || isRelatedHeading(line)) return true;
        }
        return false;
    }

    private BoundaryResult emptyBoundary(String content) {
        int count = splitParagraphs(normalizeContent(content)).size();
        return new BoundaryResult(normalizeContent(content), 0, count, count, count, 0, -1, false,
                "NO_BOUNDARY", List.of());
    }

    private List<String> splitParagraphs(String value) {
        if (value == null || value.isBlank()) return List.of();
        List<String> paragraphs = new ArrayList<>();
        for (String paragraph : value.split("(?:\\r?\\n){2,}")) {
            String normalized = normalizeLine(paragraph);
            if (!normalized.isBlank()) paragraphs.add(normalized);
        }
        return paragraphs;
    }

    private int semanticScore(String semantics) {
        int score = 0;
        if (semantics.matches(".*(article|content|正文|news|detail|post|story|entry).*")) score += 360;
        if (semantics.startsWith("article ") || semantics.equals("article")) score += 220;
        for (String noise : NOISE_SEMANTICS) if (semantics.contains(noise)) score -= 180;
        return score;
    }

    private boolean looksLikeFeed(Element root, double linkDensity, int articleCount, int headingCount) {
        int shortLinkedBlocks = 0;
        for (Element item : root.select("a")) {
            int length = normalizeLine(item.text()).length();
            if (length >= 8 && length <= 80) shortLinkedBlocks++;
        }
        return articleCount >= 3 || (headingCount >= 5 && linkDensity > 0.25)
                || (shortLinkedBlocks >= 6 && linkDensity > 0.30);
    }

    private int distinctDescendantCount(Element root, String tag) {
        int count = root.select(tag).size();
        return tag.equals(root.tagName()) ? Math.max(1, count) : count;
    }

    private int countMetadataBlocks(Element root) {
        int count = 0;
        for (Element block : root.select("p,div,span,time")) {
            if (isMetadata(normalizeLine(block.ownText()))) count++;
        }
        return count;
    }

    private int ancestorDistance(Element child, Element ancestor) {
        int distance = 0;
        Element current = child;
        while (current != null) {
            if (current == ancestor) return distance;
            current = current.parent();
            distance++;
        }
        return -1;
    }

    private boolean isNearTitleAnchor(Element titleAnchor, Element root) {
        if (titleAnchor == null || root == null) return false;
        if (titleAnchor.nextElementSibling() == root) return true;
        return titleAnchor.parent() != null && titleAnchor.parent() == root.parent()
                && root.elementSiblingIndex() > titleAnchor.elementSiblingIndex()
                && root.elementSiblingIndex() - titleAnchor.elementSiblingIndex() <= 2;
    }

    private String elementSemantics(Element element) {
        if (element == null) return "";
        return (element.tagName() + " " + element.id() + " " + element.className() + " "
                + element.attr("itemprop") + " " + element.attr("property") + " " + element.attr("role"))
                .toLowerCase(Locale.ROOT);
    }

    private boolean hasNoiseSemantic(String semantics, String... terms) {
        for (String term : terms) if (semantics.contains(term)) return true;
        return false;
    }

    private String compactClass(String value) {
        String compact = normalizeLine(value);
        return compact.length() <= 120 ? compact : compact.substring(0, 120);
    }

    private String preview(String value) {
        String normalized = normalizeLine(value);
        return normalized.length() <= 48 ? normalized : normalized.substring(0, 48) + "…";
    }

    private int countNoiseHits(String text) {
        if (text == null || text.isBlank()) return 0;
        int count = 0;
        for (String line : splitParagraphs(text)) {
            if (isRelatedHeading(line) || isStrongBoilerplate(line, 1, 2)
                    || isSourceAggregationParagraph(line, true) || isPromotion(line, true)) count++;
        }
        return count;
    }

    private int markerCount(String text, Set<String> markers) {
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        int count = 0;
        for (String marker : markers) if (normalized.contains(marker.toLowerCase(Locale.ROOT))) count++;
        return count;
    }

    private int countMatches(String value, String regex) {
        int count = 0;
        Matcher matcher = Pattern.compile(regex).matcher(value);
        while (matcher.find()) count++;
        return count;
    }

    private int countSentencePunctuation(String value) {
        if (value == null) return 0;
        int count = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '；' || c == '.' || c == '!' || c == '?') count++;
        }
        return count;
    }

    private boolean isDescriptionDuplicate(String content, String description) {
        String full = comparable(content);
        String summary = comparable(description);
        if (full.isBlank() || summary.isBlank()) return false;
        if (full.equals(summary)) return true;
        double ratio = (double) Math.max(full.length(), summary.length())
                / Math.max(1, Math.min(full.length(), summary.length()));
        if (ratio > 1.35) return false;
        if (full.contains(summary) || summary.contains(full)) return true;
        return diceSimilarity(full, summary) >= 0.88;
    }

    private double diceSimilarity(String left, String right) {
        if (left.length() < 2 || right.length() < 2) return left.equals(right) ? 1 : 0;
        List<String> leftPairs = new ArrayList<>();
        for (int i = 0; i < left.length() - 1; i++) leftPairs.add(left.substring(i, i + 2));
        List<String> rightPairs = new ArrayList<>();
        for (int i = 0; i < right.length() - 1; i++) rightPairs.add(right.substring(i, i + 2));
        int matches = 0;
        for (String pair : leftPairs) {
            int index = rightPairs.indexOf(pair);
            if (index >= 0) {
                matches++;
                rightPairs.remove(index);
            }
        }
        return (2.0 * matches) / (leftPairs.size() + Math.max(1, right.length() - 1));
    }

    private boolean sameText(String left, String right) {
        String first = comparable(left);
        return !first.isBlank() && first.equals(comparable(right));
    }

    private String comparable(String value) {
        String normalized = Normalizer.normalize(normalizeLine(value), Normalizer.Form.NFKC);
        return normalized.replaceAll("[\\p{P}\\p{S}\\s]", "").toLowerCase(Locale.ROOT);
    }

    private boolean isRemoteUrl(String url) {
        return url != null && (url.startsWith("http://") || url.startsWith("https://"));
    }

    private String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? "unknown" : host.toLowerCase(Locale.ROOT);
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private String safeUrlForLog(String url) {
        try {
            URI uri = URI.create(url);
            return new URI(uri.getScheme(), uri.getAuthority(), uri.getPath(), null, null).toString();
        } catch (Exception ignored) {
            return "invalid-url";
        }
    }

    private String conciseReason(Exception exception) {
        String message = exception.getMessage();
        String reason = exception.getClass().getSimpleName() + (message == null ? "" : ": " + message);
        return reason.length() <= 240 ? reason : reason.substring(0, 240);
    }

    private String normalizeLine(String value) {
        return value == null ? "" : value.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
    }

    private String normalizeContent(String value) {
        if (value == null) return "";
        return value.replace('\u00a0', ' ')
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[\\t\\x0B\\f ]+", " ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private String abbreviateAtBoundary(String value, int max) {
        if (value.length() <= max) return value;
        int boundary = -1;
        for (int i = max - 1; i >= Math.max(0, max - 300); i--) {
            char c = value.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '\n') {
                boundary = i + 1;
                break;
            }
        }
        return value.substring(0, boundary > 0 ? boundary : max).trim() + "…";
    }
}
