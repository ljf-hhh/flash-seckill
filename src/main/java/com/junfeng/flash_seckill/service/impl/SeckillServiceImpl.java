package com.junfeng.flash_seckill.service.impl;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.junfeng.flash_seckill.config.MqConfig;
import com.junfeng.flash_seckill.entity.OrderRecord;
import com.junfeng.flash_seckill.entity.Product;
import com.junfeng.flash_seckill.mapper.OrderRecordMapper;
import com.junfeng.flash_seckill.mapper.ProductMapper;
import com.junfeng.flash_seckill.mq.SeckillMessage;
import com.junfeng.flash_seckill.service.IdempotencyService;
import com.junfeng.flash_seckill.service.RateLimiterService;
import com.junfeng.flash_seckill.service.SeckillService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {

    private final ProductMapper productMapper;
    private final OrderRecordMapper orderRecordMapper;

    private static final String STOCK_DEDUCT_LUA = "local stock = tonumber(redis.call('get', KEYS[1])) " +
            "if stock and stock > 0 then " +
            "    redis.call('decr', KEYS[1]) " +
            "    return 1 " +
            "else " +
            "    return 0 " +
            "end";

    private static final RedisScript<Long> DEDUCT_SCRIPT = new DefaultRedisScript<>(STOCK_DEDUCT_LUA, Long.class);

    // ---- 注入依赖（类顶部）----
    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 朴素版秒杀 —— 故意不加任何并发控制
     * 并发场景下会出现超卖，Week 1 留存"案发现场"
     */
    @Transactional
    @Override
    public String doSeckill(Long productId, Long userId) {
        // 1. 查库存
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return "商品不存在";
        }

        // 2. 判断库存 —— race condition 在这里
        if (product.getStock() <= 0) {
            return "库存不足";
        }

        // 3. 扣减库存（没有原子性保证）
        product.setStock(product.getStock() - 1);
        productMapper.updateById(product);

        // 4. 创建订单
        OrderRecord order = new OrderRecord();
        order.setProductId(productId);
        order.setUserId(userId);
        order.setStatus(1);
        orderRecordMapper.insert(order);

        return "秒杀成功，订单ID: " + order.getId();
    }

    @Override
    public String doSeckillV2(Long productId, Long userId) {
        String stockKey = "seckill:stock:" + productId;

        // 1. Lua 原子扣减：成功返回1，库存不足返回0
        Long result = redisTemplate.execute(
                DEDUCT_SCRIPT,
                Collections.singletonList(stockKey));

        if (result == null || result == 0L) {
            return "商品已售完";
        }

        // 2. deduct stock; won't update MySQL stock here, will let the RabbitMQ
        // consumer handle it asynchronously
        // product.setStock(product.getStock() - 1);
        // productMapper.updateById(product);

        // 3. Redis 扣减成功 → 写订单到 MySQL
        OrderRecord order = new OrderRecord();
        order.setProductId(productId);
        order.setUserId(userId);
        order.setStatus(1);
        order.setCreatedAt(LocalDateTime.now());
        orderRecordMapper.insert(order);

        return "秒杀成功，订单ID：" + order.getId();
    }

    @Override
    public String doSeckillV3(Long productId, Long userId) {
        RLock lock = redissonClient.getLock("seckill:lock:" + productId);
        try {
            // 尝试加锁，最多等待3毫秒，自动续期WatchDog
            if (lock.tryLock(3, -1, TimeUnit.SECONDS)) {
                String stockKey = "seckill:stock:" + productId;

                String stockStr = redisTemplate.opsForValue().get(stockKey);
                int stock = Integer.parseInt(stockStr != null ? stockStr : "0");
                if (stock <= 0) {
                    return "商品已售完";
                }

                redisTemplate.opsForValue().decrement(stockKey);

                OrderRecord order = new OrderRecord();
                order.setProductId(productId);
                order.setUserId(userId);
                order.setStatus(1);
                order.setCreatedAt(LocalDateTime.now());
                orderRecordMapper.insert(order);

                return "秒杀成功（锁方案），订单ID：" + order.getId();
            } else {
                return "抢锁失败，请重试";
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "秒杀失败";
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RateLimiterService rateLimiterService;

    @Autowired
    private IdempotencyService idempotencyService;

    @Override
    public String doSeckillV4(Long productId, Long userId, String idempotencyToken) {

        // 幂等校验：token 只能用一次
        if (!idempotencyService.consumeToken(idempotencyToken)) {
            return "Invalid or duplicate request token";
        }

        // 滑动窗口限流：每用户每秒最多 1 次
        if (!rateLimiterService.isAllowed(userId)) {
            return "Too many requests, slow down";
        }

        // Redis Lua 原子扣库存（与 v2 完全相同）
        String stockKey = "seckill:stock:" + productId;
        Long deductResult = (Long) redisTemplate.execute(
                DEDUCT_SCRIPT,
                Collections.singletonList(stockKey));
        if (deductResult == null || deductResult == 0L) {
            return "Stock sold out";
        }

        // 发 MQ，异步创建订单（不阻塞当前线程）
        SeckillMessage message = new SeckillMessage(productId, userId);
        rabbitTemplate.convertAndSend(MqConfig.EXCHANGE, MqConfig.ROUTING_KEY, message);

        return "Seckill accepted, order is being processed";
    }

    @Override
    public String generateIdempotencyToken() {
        return idempotencyService.generateToken();
    }
}