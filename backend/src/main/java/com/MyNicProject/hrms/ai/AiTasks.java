package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.config.AppProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Runs slow model requests after the response has been sent, so a page never
 * waits for them. A small fixed pool also limits how many run at once.
 */
@Slf4j
@Component
public class AiTasks {

    private final boolean async;
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 60, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(50), new ThreadPoolExecutor.AbortPolicy());

    public AiTasks(AppProperties properties) {
        this.async = properties.ai().serviceAsync();
        pool.allowCoreThreadTimeOut(true);
    }

    /**
     * @param task      must handle its own failures
     * @param whenBusy  run instead, at once, if too many requests are already waiting
     */
    public void submit(Runnable task, Runnable whenBusy) {
        if (!async) {
            task.run();
            return;
        }
        // Keeps the request ID in the log lines and in the call to the AI service.
        Map<String, String> context = MDC.getCopyOfContextMap();
        try {
            pool.execute(() -> {
                if (context != null) {
                    MDC.setContextMap(context);
                }
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.error("A background AI task failed", e);
                } finally {
                    MDC.clear();
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            whenBusy.run();
        }
    }

    @PreDestroy
    void stop() {
        pool.shutdownNow();
    }
}
