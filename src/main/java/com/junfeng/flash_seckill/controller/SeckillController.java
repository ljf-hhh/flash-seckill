package com.junfeng.flash_seckill.controller;

import com.junfeng.flash_seckill.common.Result;
import com.junfeng.flash_seckill.service.SeckillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/seckill")
@RequiredArgsConstructor
public class SeckillController {

    private final SeckillService seckillService;

    @PostMapping("/v1/do")
    public Result<String> doSeckill(
            @RequestParam Long productId,
            @RequestParam Long userId) {
        String result = seckillService.doSeckill(productId, userId);
        return Result.ok(result);
    }
}