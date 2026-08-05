package com.example.crs.component;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;

@Component
public class ReportGenerationLock {

    private final AtomicBoolean running = new AtomicBoolean(false);

    public boolean start() {
        return running.compareAndSet(false, true);
    }

    public void stop() {
        running.set(false);
    }

    public boolean isRunning() {
        return running.get();
    }
}
