package com.junfeng.flash_seckill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.junfeng.flash_seckill.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {
    @Update("UPDATE product SET stock = stock - 1 WHERE id = #{productId} AND stock > 0")
    int decrementStock(@Param("productId") Long productId);
}
