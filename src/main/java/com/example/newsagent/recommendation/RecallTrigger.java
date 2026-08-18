package com.example.newsagent.recommendation;

public enum RecallTrigger {
    PAGE_REFRESH,
    CATEGORY_SWITCH,
    HOME_PAGE,
    AGENT_SCHEDULED,
    AGENT_MANUAL;

    public boolean isAgent() {
        return this == AGENT_SCHEDULED || this == AGENT_MANUAL;
    }

    public boolean isPage() {
        return !isAgent();
    }
}
