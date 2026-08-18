package com.example.newsagent.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class AsyncConfigTest {
    @Test
    void blockedBackgroundWarmupsCannotStarveRecallChannels() {
        AsyncConfig config = new AsyncConfig();
        Executor recall = config.recallExecutor(new AppProperties());
        Executor background = config.recommendationBackgroundExecutor();
        CountDownLatch backgroundStarted = new CountDownLatch(2);
        CountDownLatch releaseBackground = new CountDownLatch(1);
        CountDownLatch recallFinished = new CountDownLatch(4);
        try {
            for (int i = 0; i < 2; i++) {
                background.execute(() -> {
                    backgroundStarted.countDown();
                    try {
                        releaseBackground.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            assertThat(backgroundStarted.await(1, TimeUnit.SECONDS)).isTrue();

            assertTimeoutPreemptively(Duration.ofMillis(500), () -> {
                for (int i = 0; i < 4; i++) recall.execute(recallFinished::countDown);
                assertThat(recallFinished.await(300, TimeUnit.MILLISECONDS)).isTrue();
            });
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        } finally {
            releaseBackground.countDown();
            ((ThreadPoolTaskExecutor) recall).shutdown();
            ((ThreadPoolTaskExecutor) background).shutdown();
        }
    }
}
