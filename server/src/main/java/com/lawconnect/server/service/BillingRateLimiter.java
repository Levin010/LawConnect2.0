package com.lawconnect.server.service;

import com.lawconnect.server.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BillingRateLimiter {
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    public void check(String key, int limit) {
        long minute = Instant.now().getEpochSecond() / 60;
        Window window = windows.compute(key, (k, current) -> current == null || current.minute != minute ? new Window(minute, 1) : new Window(minute, current.count + 1));
        if (window.count > limit) throw new DomainException("RATE_LIMITED", "Too many requests. Please wait and try again.", HttpStatus.TOO_MANY_REQUESTS);
    }
    private record Window(long minute, int count) {}
}
