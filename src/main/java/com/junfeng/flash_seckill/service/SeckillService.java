package com.junfeng.flash_seckill.service;

public interface SeckillService {
    String doSeckill(Long productId, Long userId);

    // Redis + Lua version
    String doSeckillV2(Long productId, Long userId);

    // Redisson version
    String doSeckillV3(Long productId, Long userId);

    String doSeckillV4(Long productId, Long userId, String idempotencyToken);

    String generateIdempotencyToken();
}
