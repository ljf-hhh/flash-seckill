package com.junfeng.flash_seckill;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.junfeng.flash_seckill.mapper")
public class FlashSeckillApplication {

	public static void main(String[] args) {
		SpringApplication.run(FlashSeckillApplication.class, args);
	}

}
