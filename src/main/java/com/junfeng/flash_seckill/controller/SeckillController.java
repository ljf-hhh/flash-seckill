package com.junfeng.flash_seckill.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.junfeng.flash_seckill.common.Result;
import com.junfeng.flash_seckill.service.SeckillService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/seckill")
@RequiredArgsConstructor
public class SeckillController {

    @Autowired
    private StringRedisTemplate redisTemplate;
    private final SeckillService seckillService;

    @PostMapping("/v1/do")
    public Result<String> doSeckill(
            @RequestParam Long productId,
            @RequestParam Long userId) {
        String result = seckillService.doSeckill(productId, userId);
        return Result.ok(result);
    }

    /**
     * 初始化商品库存到Redis（测试前调用）
     * 例：POST /seckill/init/1/100 → 商品1的库存初始化为100
     */
    @PostMapping("/init/{productId}/{stock}")
    public String initStock(@PathVariable Long productId, @PathVariable Integer stock) {
        String key = "seckill:stock:" + productId;
        redisTemplate.opsForValue().set(key, String.valueOf(stock));
        return "库存初始化成功，key=" + key + "，stock=" + stock;
    }

    @PostMapping("/v2/do")
    public String doSeckillV2(@RequestParam Long productId,
            @RequestParam Long userId) {
        return seckillService.doSeckillV2(productId, userId);
    }

    @PostMapping("/v3/do")
    public String doSeckillV3(@RequestParam Long productId,
            @RequestParam Long userId) {
        return seckillService.doSeckillV3(productId, userId);
    }

}