package com.example.newsagent.recommendation;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class ArticleCacheMutationCoordinator {
    private final ReentrantLock lock = new ReentrantLock();

    public <T> T execute(Supplier<T> operation) {
        lock.lock();
        try {
            return operation.get();
        } finally {
            lock.unlock();
        }
    }
}
