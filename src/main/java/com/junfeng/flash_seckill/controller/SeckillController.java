package com.junfeng.flash_seckill.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.junfeng.flash_seckill.common.Result;
import com.junfeng.flash_seckill.entity.Product;
import com.junfeng.flash_seckill.mapper.ProductMapper;
import com.junfeng.flash_seckill.service.IdempotencyService;
import com.junfeng.flash_seckill.service.SeckillService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/seckill")
@RequiredArgsConstructor
public class SeckillController {

    @Autowired
    private StringRedisTemplate redisTemplate;
    private final SeckillService seckillService;
    private final ProductMapper productMapper;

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

    @PostMapping("/init/{productId}")
    public String initStock(@PathVariable Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return "Product not found: " + productId;
        }
        String stockKey = "seckill:stock:" + productId;
        redisTemplate.opsForValue().set(stockKey, String.valueOf(product.getStock()));
        return "Stock initialized from MySQL: " + product.getStock();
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

    // 注入新 service
    @Autowired
    private IdempotencyService idempotencyService;

    /**
     * 获取幂等 Token（每次下单前先调这个拿 token）
     */
    @GetMapping("/idempotency-token")
    public String getIdempotencyToken() {
        return seckillService.generateIdempotencyToken();
    }

    /**
     * v4：异步下单 + 限流 + 幂等
     * Header: X-Idempotency-Token: {token}
     */
    @PostMapping("/v4/do")
    public String doSeckillV4(
            @RequestParam Long productId,
            @RequestParam Long userId,
            @RequestHeader("X-Idempotency-Token") String idempotencyToken) {
        return seckillService.doSeckillV4(productId, userId, idempotencyToken);
    }
}