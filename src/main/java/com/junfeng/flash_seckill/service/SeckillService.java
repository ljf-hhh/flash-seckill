package com.junfeng.flash_seckill.service;

public interface SeckillService {
    String doSeckill(Long productId, Long userId);

    String doSeckillV2(Long productId, Long userId);
}
