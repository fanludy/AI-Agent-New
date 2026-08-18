package com.example.newsagent.service;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.entity.*;
import com.example.newsagent.recommendation.*;
import com.example.newsagent.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecommendationTraceService {
    private static final Logger log = LoggerFactory.getLogger(RecommendationTraceService.class);
    private static final int PERSONALIZED_HEAD = 6;

    private final RecallRunTraceRepository runRepository;
    private final RecallChannelTraceRepository channelRepository;
    private final RecallCandidateTraceRepository candidateRepository;
    private final RecommendationExposureRepository exposureRepository;
    private final NotificationService notificationService;
    private final ObjectMapper mapper;
    private final AppProperties properties;

    public RecommendationTraceService(RecallRunTraceRepository runRepository,
                                      RecallChannelTraceRepository channelRepository,
                                      RecallCandidateTraceRepository candidateRepository,
                                      RecommendationExposureRepository exposureRepository,
                                      NotificationService notificationService,
                                      ObjectMapper mapper, AppProperties properties) {
        this.runRepository = runRepository;
        this.channelRepository = channelRepository;
        this.candidateRepository = candidateRepository;
        this.exposureRepository = exposureRepository;
        this.notificationService = notificationService;
        this.mapper = mapper;
        this.properties = properties;
    }

    public void recordPageSafely(Long userId, String category, MultiRecallResult recall,
                                 List<FeedItem> feed, int naturalPoolSize, long totalLatencyMs) {
        recordSafely(userId, category, recall, feed, naturalPoolSize, totalLatencyMs, true);
    }

    public void recordAgentSafely(Long userId, String category, MultiRecallResult recall) {
        List<FeedItem> selected = new ArrayList<>();
        for (int i = 0; i < recall.candidates().size(); i++) {
            CandidateNews candidate = recall.candidates().get(i);
            selected.add(new FeedItem(i + 1, candidate.candidateId(), candidate.news(), true,
                    candidate.recallSources(), candidate.matchedInterests(), candidate.finalScore(),
                    java.time.Instant.now()));
        }
        recordSafely(userId, category, recall, selected, recall.traceData().currentPoolSize(),
                recall.totalLatencyMs(), false);
    }

    private void recordSafely(Long userId, String category, MultiRecallResult recall,
                              List<FeedItem> feed, int naturalPoolSize, long totalLatencyMs,
                              boolean persistExposures) {
        if (!properties.getRecommendation().getRecall().isTraceEnabled()
                || recall == null || recall.traceId().isBlank()) return;
        try {
            List<FeedItem> safeFeed = feed == null ? List.of() : List.copyOf(feed);
            LocalDateTime createdAt = LocalDateTime.now();
            InterestChange change = interestChange(userId, category, recall.traceData().interests());
            int headCount = Math.min(PERSONALIZED_HEAD, safeFeed.size());
            int personalizedCount = (int) safeFeed.stream().limit(headCount).filter(FeedItem::personalized).count();
            int naturalFillCount = headCount - personalizedCount;
            RecallRunTrace run = new RecallRunTrace(recall.traceId(), userId, blankToNull(recall.parentRunId()),
                    recall.trigger().name(), category, createdAt, naturalPoolSize,
                    count(recall, RecallSource.RECENT_INTEREST), count(recall, RecallSource.SEMANTIC),
                    count(recall, RecallSource.EXPLORATION), count(recall, RecallSource.HOT_FRESH),
                    recall.traceData().mergedCount(), recall.traceData().blockedFilteredCount(),
                    recall.traceData().recentReadFilteredCount(), personalizedCount, naturalFillCount,
                    safeFeed.size(), recall.traceData().recentlyReadUrlCount(), totalLatencyMs,
                    recall.status().wireValue(), json(recall.traceData().interests()),
                    json(recall.traceData().blockedKeywords()), json(change),
                    contextJson(recall.traceData()));
            runRepository.save(run);
            channelRepository.saveAll(channelEntities(userId, recall));
            candidateRepository.saveAll(candidateEntities(userId, recall, safeFeed));
            if (persistExposures) exposureRepository.saveAll(exposureEntities(
                    userId, category, recall.traceId(), safeFeed, createdAt));
            log.debug("RECALL_TRACE_SAVED traceId={} userId={} trigger={} channels={} candidates={}",
                    recall.traceId(), userId, recall.trigger(), recall.channelResults().size(),
                    recall.traceData().candidates().size());
        } catch (RuntimeException failure) {
            log.warn("RECALL_TRACE_WRITE_SKIPPED traceId={} userId={} reason={}",
                    recall.traceId(), userId, safeMessage(failure), failure);
        }
    }

    public DashboardView dashboard(Long userId, String scope) {
        List<RecallRunTrace> runs = switch (scope == null ? "ALL" : scope.toUpperCase(Locale.ROOT)) {
            case "PAGE" -> runRepository.findTop50ByUserIdAndTriggerInOrderByCreatedAtDescIdDesc(userId,
                    List.of(RecallTrigger.PAGE_REFRESH.name(), RecallTrigger.CATEGORY_SWITCH.name(),
                            RecallTrigger.HOME_PAGE.name()));
            case "AGENT" -> runRepository.findTop50ByUserIdAndTriggerInOrderByCreatedAtDescIdDesc(userId,
                    List.of(RecallTrigger.AGENT_MANUAL.name(), RecallTrigger.AGENT_SCHEDULED.name()));
            default -> runRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId);
        };
        List<InterestProfileEntry> current = runs.isEmpty() ? List.of()
                : readInterests(runs.get(0).getInterestSnapshotJson());
        long pageRuns = runs.stream().filter(run -> run.getTrigger().startsWith("PAGE")
                || RecallTrigger.HOME_PAGE.name().equals(run.getTrigger())
                || RecallTrigger.CATEGORY_SWITCH.name().equals(run.getTrigger())).count();
        return new DashboardView(current, runs, pageRuns, notificationService.todayCount(userId),
                properties.getPolicy().getMaxDailyNotifications(), properties.getPolicy().getQuietStart().toString(),
                properties.getPolicy().getQuietEnd().toString(), scope == null ? "ALL" : scope.toUpperCase(Locale.ROOT));
    }

    public Optional<DetailView> detail(Long userId, String traceId) {
        return runRepository.findByTraceIdAndUserId(traceId, userId).map(run -> {
            List<ChannelView> channels = channelRepository
                    .findByTraceIdAndUserIdOrderByIdAsc(traceId, userId).stream()
                    .map(entity -> new ChannelView(entity, readChannelInput(entity.getInputSummaryJson()))).toList();
            List<CandidateView> candidates = candidateRepository
                    .findByTraceIdAndUserIdOrderByFinalPositionAscIdAsc(traceId, userId).stream()
                    .map(entity -> new CandidateView(entity, readStrings(entity.getRecallSourcesJson()),
                            readStrings(entity.getMatchedInterestTagsJson()),
                            readStrings(entity.getSignalReasonsJson()))).toList();
            return new DetailView(run, readInterests(run.getInterestSnapshotJson()),
                    readStrings(run.getBlockedSnapshotJson()), readChange(run.getInterestChangeJson()),
                    channels, candidates, prettyRaw(run, channels, candidates));
        });
    }

    @Scheduled(cron = "${app.recommendation.recall.trace-cleanup-cron:0 40 3 * * *}")
    @Transactional
    public void cleanupExpired() {
        int days = Math.max(1, properties.getRecommendation().getRecall().getTraceRetentionDays());
        List<RecallRunTrace> expired = runRepository.findByCreatedAtBefore(LocalDateTime.now().minusDays(days));
        if (expired.isEmpty()) return;
        List<String> traceIds = expired.stream().map(RecallRunTrace::getTraceId).toList();
        candidateRepository.deleteByTraceIdIn(traceIds);
        channelRepository.deleteByTraceIdIn(traceIds);
        runRepository.deleteAllInBatch(expired);
        exposureRepository.deleteByShownAtBefore(LocalDateTime.now().minusDays(days));
        log.info("RECALL_TRACE_CLEANUP retentionDays={} deletedRuns={}", days, expired.size());
    }

    private List<RecallChannelTrace> channelEntities(Long userId, MultiRecallResult recall) {
        List<RecallChannelTrace> result = new ArrayList<>();
        for (RecallSource source : RecallSource.values()) {
            ChannelResult channel = recall.channelResults().get(source);
            ChannelTraceInput input = recall.traceData().channelInputs().get(source);
            result.add(new RecallChannelTrace(recall.traceId(), userId, source.name(),
                    channel == null ? "NOT_RUN" : channel.status().name(),
                    channel == null ? 0 : channel.latencyMs(),
                    channel == null ? 0 : channel.candidates().size(), json(input),
                    channel == null ? "" : channel.failureType(),
                    channel == null ? "" : channel.failureMessage()));
        }
        return result;
    }

    private List<RecallCandidateTrace> candidateEntities(Long userId, MultiRecallResult recall,
                                                         List<FeedItem> feed) {
        Map<String, FeedItem> feedByKey = feed.stream().collect(Collectors.toMap(
                item -> key(item.news().url(), item.news().title()), Function.identity(), (a, b) -> a));
        Map<String, CandidateTraceSnapshot> snapshots = recall.traceData().candidates().stream()
                .collect(Collectors.toMap(item -> key(item.url(), item.title()), Function.identity(), (a, b) -> a));
        List<RecallCandidateTrace> result = new ArrayList<>();
        for (CandidateTraceSnapshot item : recall.traceData().candidates()) {
            FeedItem finalItem = feedByKey.get(key(item.url(), item.title()));
            Integer position = finalItem == null || finalItem.position() > PERSONALIZED_HEAD
                    ? null : finalItem.position();
            result.add(toEntity(userId, recall.traceId(), item, position,
                    finalItem != null && finalItem.personalized()));
        }
        feed.stream().limit(PERSONALIZED_HEAD).filter(item -> !snapshots.containsKey(
                key(item.news().url(), item.news().title()))).forEach(item -> result.add(
                new RecallCandidateTrace(recall.traceId(), userId, item.candidateId(), safeTitle(item.news().title()),
                        item.news().url(), sha256(item.news().url()), item.news().broadCategory(),
                        item.news().semanticTag(), item.news().publishTime(), 0, "[]", 0, 0, 0, 0, 0, 0, 0, 0,
                        "[]", json(List.of("普通资讯补位")), false, "",
                        item.position(), false)));
        return result;
    }

    private RecallCandidateTrace toEntity(Long userId, String traceId, CandidateTraceSnapshot item,
                                          Integer position, boolean personalized) {
        return new RecallCandidateTrace(traceId, userId, item.candidateId(), safeTitle(item.title()), item.url(),
                sha256(item.url()), item.broadCategory(), item.semanticTag(), item.publishTime(),
                item.providerRankScore(), json(item.recallSources()),
                item.recentScore(), item.semanticScore(), item.explorationScore(), item.hotFreshScore(),
                item.freshnessScore(), item.multiHitBonus(), item.exposurePenalty(), item.finalScore(),
                json(item.matchedInterestTags()), json(item.signalReasons()), item.filtered(),
                item.filterReason(), position, personalized);
    }

    private List<RecommendationExposure> exposureEntities(Long userId, String category, String traceId,
                                                            List<FeedItem> feed, LocalDateTime shownAt) {
        return feed.stream().limit(PERSONALIZED_HEAD)
                .map(item -> new RecommendationExposure(userId, item.news().url(), category,
                        item.position(), shownAt, traceId)).toList();
    }

    private InterestChange interestChange(Long userId, String category, List<InterestProfileEntry> current) {
        List<InterestProfileEntry> previous = runRepository
                .findTopByUserIdAndSelectedCategoryOrderByCreatedAtDescIdDesc(userId, category)
                .map(run -> readInterests(run.getInterestSnapshotJson())).orElse(List.of());
        Map<String, InterestProfileEntry> before = previous.stream()
                .collect(Collectors.toMap(InterestProfileEntry::tag, Function.identity(), (a, b) -> a));
        Map<String, InterestProfileEntry> after = current.stream()
                .collect(Collectors.toMap(InterestProfileEntry::tag, Function.identity(), (a, b) -> a));
        List<String> added = after.keySet().stream().filter(tag -> !before.containsKey(tag)).toList();
        List<String> removed = before.keySet().stream().filter(tag -> !after.containsKey(tag)).toList();
        List<String> increased = new ArrayList<>();
        List<String> decreased = new ArrayList<>();
        List<String> unchanged = new ArrayList<>();
        boolean newRead = false;
        for (String tag : after.keySet()) {
            InterestProfileEntry old = before.get(tag);
            InterestProfileEntry now = after.get(tag);
            if (old == null) { newRead = true; continue; }
            if (now.readCount() > old.readCount() || (now.lastReadAt() != null
                    && (old.lastReadAt() == null || now.lastReadAt().isAfter(old.lastReadAt())))) newRead = true;
            double delta = now.finalWeight() - old.finalWeight();
            if (delta > 0.02) increased.add(tag);
            else if (delta < -0.02) decreased.add(tag);
            else unchanged.add(tag);
        }
        String summary;
        if (previous.isEmpty()) summary = current.isEmpty() ? "尚无阅读行为，当前没有兴趣画像。" : "首次生成兴趣画像。";
        else if (!newRead && added.isEmpty() && removed.isEmpty())
            summary = "本次刷新前没有新增阅读行为，因此近期兴趣画像未发生实质变化。";
        else summary = "检测到真实阅读或时间衰减带来的兴趣画像变化。";
        return new InterestChange(added, removed, increased, decreased, unchanged, newRead, summary);
    }

    private String contextJson(RecallTraceData data) {
        ObjectNode node = mapper.createObjectNode();
        node.put("currentPoolSize", data.currentPoolSize());
        node.put("mergedCount", data.mergedCount());
        node.put("blockedFilteredCount", data.blockedFilteredCount());
        node.put("recentReadFilteredCount", data.recentReadFilteredCount());
        node.put("recentlyReadUrlCount", data.recentlyReadUrlCount());
        node.put("historyVectorCount", data.historyVectorCount());
        return node.toString();
    }

    private int count(MultiRecallResult result, RecallSource source) {
        return result.channelCounts().getOrDefault(source, 0);
    }

    private String prettyRaw(RecallRunTrace run, List<ChannelView> channels,
                             List<CandidateView> candidates) {
        try {
            ObjectNode root = mapper.createObjectNode();
            root.set("run", mapper.valueToTree(run));
            root.set("channels", mapper.valueToTree(channels));
            root.set("candidates", mapper.valueToTree(candidates));
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception ignored) { return "{}"; }
    }

    private List<InterestProfileEntry> readInterests(String json) {
        try { return mapper.readValue(blankJson(json), new TypeReference<>() { }); }
        catch (Exception ignored) { return List.of(); }
    }
    private List<String> readStrings(String json) {
        try { return mapper.readValue(blankJson(json), new TypeReference<>() { }); }
        catch (Exception ignored) { return List.of(); }
    }
    private ChannelTraceInput readChannelInput(String json) {
        try { return mapper.readValue(json, ChannelTraceInput.class); }
        catch (Exception ignored) { return new ChannelTraceInput("TRACE_UNAVAILABLE", List.of(), 0, 0, "NONE", ""); }
    }
    private InterestChange readChange(String json) {
        try { return mapper.readValue(json, InterestChange.class); }
        catch (Exception ignored) { return new InterestChange(List.of(), List.of(), List.of(), List.of(), List.of(), false, ""); }
    }
    private String json(Object value) {
        try { return mapper.writeValueAsString(value == null ? List.of() : value); }
        catch (Exception ignored) { return "[]"; }
    }
    private String blankJson(String value) { return value == null || value.isBlank() ? "[]" : value; }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }
    private String safeTitle(String value) {
        if (value == null || value.isBlank()) return "未命名新闻";
        return value.length() <= 500 ? value : value.substring(0, 500);
    }
    private String key(String url, String title) {
        String normalized = CandidateMerger.normalizeUrl(url);
        return normalized.isBlank() ? CandidateMerger.normalizeTitle(title) : normalized;
    }
    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception ignored) { return ""; }
    }
    private String safeMessage(Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }

    public record InterestChange(List<String> addedTags, List<String> removedTags,
                                 List<String> increasedTags, List<String> decreasedTags,
                                 List<String> unchangedTags, boolean newReadDetected, String summary) {
        public InterestChange {
            addedTags = List.copyOf(addedTags); removedTags = List.copyOf(removedTags);
            increasedTags = List.copyOf(increasedTags); decreasedTags = List.copyOf(decreasedTags);
            unchangedTags = List.copyOf(unchangedTags);
        }
    }
    public record DashboardView(List<InterestProfileEntry> currentInterests,
                                List<RecallRunTrace> runs, long pageRunCount,
                                long todayNotificationCount, int dailyNotificationLimit,
                                String quietStart, String quietEnd, String scope) { }
    public record ChannelView(RecallChannelTrace entity, ChannelTraceInput input) { }
    public record CandidateView(RecallCandidateTrace entity, List<String> sources,
                                List<String> matchedInterestTags, List<String> signalReasons) { }
    public record DetailView(RecallRunTrace run, List<InterestProfileEntry> interests,
                             List<String> blockedKeywords, InterestChange change,
                             List<ChannelView> channels, List<CandidateView> candidates,
                             String rawJson) { }
}
