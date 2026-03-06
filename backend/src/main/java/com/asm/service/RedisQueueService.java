package com.asm.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisQueueService {

    private static final String SCAN_QUEUE = "asm:scan_queue";

    private final StringRedisTemplate redisTemplate;

    public void enqueueScan(Long scanId) {
        redisTemplate.opsForList().rightPush(SCAN_QUEUE, scanId.toString());
        log.info("Enqueued scan {} to Redis queue", scanId);
    }
}
