package com.junfeng.flash_seckill.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
@Slf4j
public class RateLimiterService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Value("${seckill.rate-limit.window-ms:1000}")
    private long windowMs;

    @Value("${seckill.rate-limit.max-requests:1}")
    private long maxRequests;

    /**
     * ZSet 滑动窗口 Lua 脚本：
     * KEYS[1] = rate:limit:{userId}
     * ARGV[1] = 当前时间戳(ms)
     * ARGV[2] = 窗口大小(ms)
     * ARGV[3] = 最大请求数
     * 返回 1 = 允许，0 = 限流
     */
    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT;
    static {
        RATE_LIMIT_SCRIPT = new DefaultRedisScript<>();
        RATE_LIMIT_SCRIPT.setResultType(Long.class);
        RATE_LIMIT_SCRIPT.setScriptText(
                "local key = KEYS[1] " +
                        "local now = tonumber(ARGV[1]) " +
                        "local window = tonumber(ARGV[2]) " +
                        "local limit = tonumber(ARGV[3]) " +
                        "redis.call('ZREMRANGEBYSCORE', key, '-inf', now - window) " +
                        "local count = tonumber(redis.call('ZCARD', key)) " +
                        "if count >= limit then return 0 end " +
                        "redis.call('ZADD', key, now, tostring(now)) " +
                        "redis.call('PEXPIRE', key, window) " +
                        "return 1");
    }

    public boolean isAllowed(Long userId) {
        String key = "rate:limit:" + userId;
        long now = System.currentTimeMillis();
        Long result = stringRedisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(now),
                String.valueOf(windowMs),
                String.valueOf(maxRequests));
        return Long.valueOf(1L).equals(result);
    }
}