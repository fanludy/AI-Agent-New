package com.example.newsagent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Agent agent = new Agent();
    private final Policy policy = new Policy();
    private final Rag rag = new Rag();
    private final Tagging tagging = new Tagging();
    private final Recommendation recommendation = new Recommendation();
    private final Endpoint deepseek = new Endpoint();
    private final Endpoint embedding = new Endpoint();
    private final Endpoint news = new Endpoint();

    public Agent getAgent() { return agent; }
    public Policy getPolicy() { return policy; }
    public Rag getRag() { return rag; }
    public Tagging getTagging() { return tagging; }
    public Recommendation getRecommendation() { return recommendation; }
    public Endpoint getDeepseek() { return deepseek; }
    public Endpoint getEmbedding() { return embedding; }
    public Endpoint getNews() { return news; }

    public static class Agent {
        private int maxSteps = 6;
        private int cooldownMinutes = 10;
        private boolean schedulerEnabled;
        private String cron = "0 0 */12 * * *";

        public int getMaxSteps() { return maxSteps; }
        public void setMaxSteps(int maxSteps) { this.maxSteps = maxSteps; }
        public int getCooldownMinutes() { return cooldownMinutes; }
        public void setCooldownMinutes(int cooldownMinutes) { this.cooldownMinutes = cooldownMinutes; }
        public boolean isSchedulerEnabled() { return schedulerEnabled; }
        public void setSchedulerEnabled(boolean schedulerEnabled) { this.schedulerEnabled = schedulerEnabled; }
        public String getCron() { return cron; }
        public void setCron(String cron) { this.cron = cron; }
    }

    public static class Policy {
        private int maxDailyNotifications = 5;
        private LocalTime quietStart = LocalTime.MIDNIGHT;
        private LocalTime quietEnd = LocalTime.of(8, 0);

        public int getMaxDailyNotifications() { return maxDailyNotifications; }
        public void setMaxDailyNotifications(int maxDailyNotifications) { this.maxDailyNotifications = maxDailyNotifications; }
        public LocalTime getQuietStart() { return quietStart; }
        public void setQuietStart(LocalTime quietStart) { this.quietStart = quietStart; }
        public LocalTime getQuietEnd() { return quietEnd; }
        public void setQuietEnd(LocalTime quietEnd) { this.quietEnd = quietEnd; }
    }

    public static class Rag {
        private int chunkSize = 600;
        private int chunkOverlap = 100;
        private int naturalBoundaryWindow = 120;
        private int articleQaTopK = 3;
        private double articleQaMinSimilarity = 0.45;
        private int agentMemoryTopK = 3;
        private double agentMemoryMinSimilarity = 0.55;
        private int relatedMemoryTopK = 3;
        private double relatedMemoryMinSimilarity = 0.55;
        private double memoryTriggerSimilarity = 0.62;

        public int getChunkSize() { return chunkSize; }
        public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }
        public int getChunkOverlap() { return chunkOverlap; }
        public void setChunkOverlap(int chunkOverlap) { this.chunkOverlap = chunkOverlap; }
        public int getNaturalBoundaryWindow() { return naturalBoundaryWindow; }
        public void setNaturalBoundaryWindow(int naturalBoundaryWindow) { this.naturalBoundaryWindow = naturalBoundaryWindow; }
        public int getArticleQaTopK() { return articleQaTopK; }
        public void setArticleQaTopK(int articleQaTopK) { this.articleQaTopK = articleQaTopK; }
        public double getArticleQaMinSimilarity() { return articleQaMinSimilarity; }
        public void setArticleQaMinSimilarity(double value) { this.articleQaMinSimilarity = value; }
        public int getAgentMemoryTopK() { return agentMemoryTopK; }
        public void setAgentMemoryTopK(int agentMemoryTopK) { this.agentMemoryTopK = agentMemoryTopK; }
        public double getAgentMemoryMinSimilarity() { return agentMemoryMinSimilarity; }
        public void setAgentMemoryMinSimilarity(double value) { this.agentMemoryMinSimilarity = value; }
        public int getRelatedMemoryTopK() { return relatedMemoryTopK; }
        public void setRelatedMemoryTopK(int relatedMemoryTopK) { this.relatedMemoryTopK = relatedMemoryTopK; }
        public double getRelatedMemoryMinSimilarity() { return relatedMemoryMinSimilarity; }
        public void setRelatedMemoryMinSimilarity(double value) { this.relatedMemoryMinSimilarity = value; }
        public double getMemoryTriggerSimilarity() { return memoryTriggerSimilarity; }
        public void setMemoryTriggerSimilarity(double value) { this.memoryTriggerSimilarity = value; }
    }

    public static class Tagging {
        private boolean enabled = true;
        private int batchSize = 12;
        private double highConfidence = 0.82;
        private double minConfidence = 0.55;
        private int timeoutMillis = 4_000;
        private int maxDescriptionLength = 320;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
        public double getHighConfidence() { return highConfidence; }
        public void setHighConfidence(double highConfidence) { this.highConfidence = highConfidence; }
        public double getMinConfidence() { return minConfidence; }
        public void setMinConfidence(double minConfidence) { this.minConfidence = minConfidence; }
        public int getTimeoutMillis() { return timeoutMillis; }
        public void setTimeoutMillis(int timeoutMillis) { this.timeoutMillis = timeoutMillis; }
        public int getMaxDescriptionLength() { return maxDescriptionLength; }
        public void setMaxDescriptionLength(int maxDescriptionLength) { this.maxDescriptionLength = maxDescriptionLength; }
    }

    public static class Recommendation {
        private final Recall recall = new Recall();

        public Recall getRecall() { return recall; }
    }

    public static class Recall {
        private boolean enabled = true;
        private int recentMemoryLimit = 20;
        private int recentTopicLimit = 4;
        private int perTopicLimit = 5;
        private int recentRecallLimit = 12;
        private double recentHalfLifeHours = 168;
        private int semanticTopK = 10;
        private double semanticMinSimilarity = 0.25;
        private int currentPoolSize = 40;
        private int currentPoolTtlSeconds = 300;
        private int newsSearchTtlSeconds = 180;
        private int explorationTopicCount = 4;
        private int explorationRecallLimit = 8;
        private int explorationTtlMinutes = 30;
        private int hotFreshLimit = 10;
        private double hotFreshHalfLifeHours = 48;
        private int candidateLimit = 20;
        private int finalTopK = 5;
        private int personalizedHeadSize = 6;
        private int feedSize = 20;
        private double minPersonalizedScore = 0.10;
        private boolean filterRecentlyRead = true;
        private int readExclusionHours = 72;
        private int exposureWindowMinutes = 30;
        private double exposurePenaltyWeight = 0.12;
        private int vectorWarmupLimit = 6;
        private int channelTimeoutMillis = 1_000;
        private int overallTimeoutMillis = 1_500;
        private int executorCoreSize = 4;
        private int executorMaxSize = 4;
        private int executorQueueCapacity = 32;
        private boolean traceEnabled = true;
        private int traceRetentionDays = 14;
        private String traceCleanupCron = "0 40 3 * * *";
        private double recentInterestWeight = 0.35;
        private double semanticWeight = 0.30;
        private double explorationWeight = 0.12;
        private double hotFreshWeight = 0.15;
        private double freshnessWeight = 0.08;
        private double multiHitBonus = 0.08;
        private int maxPerSemanticTag = 2;
        private int maxPerBroadCategory = 3;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public int getRecentMemoryLimit() { return recentMemoryLimit; }
        public void setRecentMemoryLimit(int value) { this.recentMemoryLimit = value; }
        public int getRecentTopicLimit() { return recentTopicLimit; }
        public void setRecentTopicLimit(int value) { this.recentTopicLimit = value; }
        public int getPerTopicLimit() { return perTopicLimit; }
        public void setPerTopicLimit(int value) { this.perTopicLimit = value; }
        public int getRecentRecallLimit() { return recentRecallLimit; }
        public void setRecentRecallLimit(int value) { this.recentRecallLimit = value; }
        public double getRecentHalfLifeHours() { return recentHalfLifeHours; }
        public void setRecentHalfLifeHours(double value) { this.recentHalfLifeHours = value; }
        public int getSemanticTopK() { return semanticTopK; }
        public void setSemanticTopK(int value) { this.semanticTopK = value; }
        public double getSemanticMinSimilarity() { return semanticMinSimilarity; }
        public void setSemanticMinSimilarity(double value) { this.semanticMinSimilarity = value; }
        public int getCurrentPoolSize() { return currentPoolSize; }
        public void setCurrentPoolSize(int value) { this.currentPoolSize = value; }
        public int getCurrentPoolTtlSeconds() { return currentPoolTtlSeconds; }
        public void setCurrentPoolTtlSeconds(int value) { this.currentPoolTtlSeconds = value; }
        public int getNewsSearchTtlSeconds() { return newsSearchTtlSeconds; }
        public void setNewsSearchTtlSeconds(int value) { this.newsSearchTtlSeconds = value; }
        public int getExplorationTopicCount() { return explorationTopicCount; }
        public void setExplorationTopicCount(int value) { this.explorationTopicCount = value; }
        public int getExplorationRecallLimit() { return explorationRecallLimit; }
        public void setExplorationRecallLimit(int value) { this.explorationRecallLimit = value; }
        public int getExplorationTtlMinutes() { return explorationTtlMinutes; }
        public void setExplorationTtlMinutes(int value) { this.explorationTtlMinutes = value; }
        public int getHotFreshLimit() { return hotFreshLimit; }
        public void setHotFreshLimit(int value) { this.hotFreshLimit = value; }
        public double getHotFreshHalfLifeHours() { return hotFreshHalfLifeHours; }
        public void setHotFreshHalfLifeHours(double value) { this.hotFreshHalfLifeHours = value; }
        public int getCandidateLimit() { return candidateLimit; }
        public void setCandidateLimit(int value) { this.candidateLimit = value; }
        public int getFinalTopK() { return finalTopK; }
        public void setFinalTopK(int value) { this.finalTopK = value; }
        public int getPersonalizedHeadSize() { return personalizedHeadSize; }
        public void setPersonalizedHeadSize(int value) { this.personalizedHeadSize = value; }
        public int getFeedSize() { return feedSize; }
        public void setFeedSize(int value) { this.feedSize = value; }
        public double getMinPersonalizedScore() { return minPersonalizedScore; }
        public void setMinPersonalizedScore(double value) { this.minPersonalizedScore = value; }
        public boolean isFilterRecentlyRead() { return filterRecentlyRead; }
        public void setFilterRecentlyRead(boolean value) { this.filterRecentlyRead = value; }
        public int getReadExclusionHours() { return readExclusionHours; }
        public void setReadExclusionHours(int value) { this.readExclusionHours = value; }
        public int getExposureWindowMinutes() { return exposureWindowMinutes; }
        public void setExposureWindowMinutes(int value) { this.exposureWindowMinutes = value; }
        public double getExposurePenaltyWeight() { return exposurePenaltyWeight; }
        public void setExposurePenaltyWeight(double value) { this.exposurePenaltyWeight = value; }
        public int getVectorWarmupLimit() { return vectorWarmupLimit; }
        public void setVectorWarmupLimit(int value) { this.vectorWarmupLimit = value; }
        public int getChannelTimeoutMillis() { return channelTimeoutMillis; }
        public void setChannelTimeoutMillis(int value) { this.channelTimeoutMillis = value; }
        public int getOverallTimeoutMillis() { return overallTimeoutMillis; }
        public void setOverallTimeoutMillis(int value) { this.overallTimeoutMillis = value; }
        public int getExecutorCoreSize() { return executorCoreSize; }
        public void setExecutorCoreSize(int value) { this.executorCoreSize = value; }
        public int getExecutorMaxSize() { return executorMaxSize; }
        public void setExecutorMaxSize(int value) { this.executorMaxSize = value; }
        public int getExecutorQueueCapacity() { return executorQueueCapacity; }
        public void setExecutorQueueCapacity(int value) { this.executorQueueCapacity = value; }
        public boolean isTraceEnabled() { return traceEnabled; }
        public void setTraceEnabled(boolean value) { this.traceEnabled = value; }
        public int getTraceRetentionDays() { return traceRetentionDays; }
        public void setTraceRetentionDays(int value) { this.traceRetentionDays = value; }
        public String getTraceCleanupCron() { return traceCleanupCron; }
        public void setTraceCleanupCron(String value) { this.traceCleanupCron = value; }
        public double getRecentInterestWeight() { return recentInterestWeight; }
        public void setRecentInterestWeight(double value) { this.recentInterestWeight = value; }
        public double getSemanticWeight() { return semanticWeight; }
        public void setSemanticWeight(double value) { this.semanticWeight = value; }
        public double getExplorationWeight() { return explorationWeight; }
        public void setExplorationWeight(double value) { this.explorationWeight = value; }
        public double getHotFreshWeight() { return hotFreshWeight; }
        public void setHotFreshWeight(double value) { this.hotFreshWeight = value; }
        public double getFreshnessWeight() { return freshnessWeight; }
        public void setFreshnessWeight(double value) { this.freshnessWeight = value; }
        public double getMultiHitBonus() { return multiHitBonus; }
        public void setMultiHitBonus(double value) { this.multiHitBonus = value; }
        public int getMaxPerSemanticTag() { return maxPerSemanticTag; }
        public void setMaxPerSemanticTag(int value) { this.maxPerSemanticTag = value; }
        public int getMaxPerBroadCategory() { return maxPerBroadCategory; }
        public void setMaxPerBroadCategory(int value) { this.maxPerBroadCategory = value; }
    }

    public static class Endpoint {
        private String apiKey = "";
        private String url = "";
        private String model = "";

        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public boolean isConfigured() { return apiKey != null && !apiKey.isBlank(); }
    }
}
