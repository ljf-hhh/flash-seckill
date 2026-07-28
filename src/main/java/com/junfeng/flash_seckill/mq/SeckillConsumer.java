package com.junfeng.flash_seckill.mq;

import com.junfeng.flash_seckill.config.MqConfig;
import com.junfeng.flash_seckill.entity.OrderRecord;
import com.junfeng.flash_seckill.mapper.OrderRecordMapper;
import com.junfeng.flash_seckill.mapper.ProductMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@Slf4j
public class SeckillConsumer {

    @Autowired
    private OrderRecordMapper orderRecordMapper;

    @Autowired
    private ProductMapper productMapper;

    @RabbitListener(queues = MqConfig.ORDER_QUEUE)
    @Transactional
    public void handleSeckillOrder(SeckillMessage message) {
        Long productId = message.getProductId();
        Long userId = message.getUserId();
        log.info("[MQ Consumer] received: productId={}, userId={}", productId, userId);

        // ---- Consumer 幂等：防止 RabbitMQ 重投导致重复下单 ----
        // Long existCount = orderRecordMapper.selectCount(
        // new
        // com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<OrderRecord>()
        // .eq("product_id", productId)
        // .eq("user_id", userId));
        // if (existCount > 0) {
        // log.warn("[MQ Consumer] duplicate message, skip: productId={}, userId={}",
        // productId, userId);
        // return;
        // }

        // 创建订单
        OrderRecord order = new OrderRecord();
        order.setProductId(productId);
        order.setUserId(userId);
        order.setStatus(1);
        order.setCreatedAt(LocalDateTime.now());
        orderRecordMapper.insert(order);

        // 同步 MySQL product.stock
        int rows = productMapper.decrementStock(productId);
        if (rows == 0) {
            log.error("[MQ Consumer] MySQL stock sync failed! productId={}", productId);
            // 生产环境需要发告警 / 写补偿任务，这里先记日志
            throw new RuntimeException("MySQL stock sync failed, triggering rollback");
        }

        log.info("[MQ Consumer] order created & stock synced: productId={}, userId={}", productId, userId);
    }
}