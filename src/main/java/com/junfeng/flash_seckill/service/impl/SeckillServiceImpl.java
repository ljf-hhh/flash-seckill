package com.junfeng.flash_seckill.service.impl;

import com.junfeng.flash_seckill.entity.OrderRecord;
import com.junfeng.flash_seckill.entity.Product;
import com.junfeng.flash_seckill.mapper.OrderRecordMapper;
import com.junfeng.flash_seckill.mapper.ProductMapper;
import com.junfeng.flash_seckill.service.SeckillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {

    private final ProductMapper productMapper;
    private final OrderRecordMapper orderRecordMapper;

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
}