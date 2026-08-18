package com.example.newsagent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class AsyncConfig {

    @Bean(name = "agentExecutor")
    public Executor agentExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("news-agent-");
        executor.initialize();
        return executor;
    }

    @Bean(name = "recallExecutor")
    public Executor recallExecutor(AppProperties appProperties) {
        AppProperties.Recall properties = appProperties.getRecommendation().getRecall();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(1, properties.getExecutorCoreSize()));
        executor.setMaxPoolSize(Math.max(properties.getExecutorCoreSize(), properties.getExecutorMaxSize()));
        executor.setQueueCapacity(Math.max(1, properties.getExecutorQueueCapacity()));
        executor.setThreadNamePrefix("news-recall-");
        executor.initialize();
        return executor;
    }

    /** 远程向量预热和探索主题生成不得占用四路召回执行器。 */
    @Bean(name = "recommendationBackgroundExecutor")
    public Executor recommendationBackgroundExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(64);
        executor.setThreadNamePrefix("news-recall-background-");
        executor.initialize();
        return executor;
    }
}
