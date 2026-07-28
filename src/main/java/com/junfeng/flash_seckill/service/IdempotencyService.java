package com.junfeng.flash_seckill.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class IdempotencyService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Value("${seckill.idempotency.ttl-seconds:300}")
    private long ttlSeconds;

    private static final String TOKEN_PREFIX = "seckill:token:";

    /**
     * 生成幂等 Token，存入 Redis，返回给前端
     */
    public String generateToken() {
        String token = UUID.randomUUID().toString().replace("-", "");
        String key = TOKEN_PREFIX + token;
        stringRedisTemplate.opsForValue().set(key, "1", ttlSeconds, TimeUnit.SECONDS);
        return token;
    }

    /**
     * 校验并消费 Token（原子操作：存在则删除返回 true，否则返回 false）
     * Lua 保证"查询+删除"不被并发破坏
     */
    private static final DefaultRedisScript<Long> CONSUME_TOKEN_SCRIPT;
    static {
        CONSUME_TOKEN_SCRIPT = new DefaultRedisScript<>();
        CONSUME_TOKEN_SCRIPT.setResultType(Long.class);
        CONSUME_TOKEN_SCRIPT.setScriptText(
                "if redis.call('EXISTS', KEYS[1]) == 1 then " +
                        "    redis.call('DEL', KEYS[1]) " +
                        "    return 1 " +
                        "else " +
                        "    return 0 " +
                        "end");
    }

    public boolean consumeToken(String token) {
        if (token == null || token.isBlank())
            return false;
        String key = TOKEN_PREFIX + token;
        Long result = stringRedisTemplate.execute(
                CONSUME_TOKEN_SCRIPT,
                Collections.singletonList(key));
        return Long.valueOf(1L).equals(result);
    }
}