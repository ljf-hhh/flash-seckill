CREATE DATABASE IF NOT EXISTS seckill DEFAULT CHARACTER SET utf8mb4;
USE seckill;

CREATE TABLE `product` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `name`        VARCHAR(128)  NOT NULL COMMENT '商品名称',
  `stock`       INT           NOT NULL DEFAULT 0 COMMENT '库存数量',
  `price`       DECIMAL(10,2) NOT NULL COMMENT '价格',
  `version`     INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB;

CREATE TABLE `order_record` (
  `id`          BIGINT   NOT NULL AUTO_INCREMENT,
  `product_id`  BIGINT   NOT NULL,
  `user_id`     BIGINT   NOT NULL,
  `status`      TINYINT  NOT NULL DEFAULT 1 COMMENT '1=成功 0=失败',
  `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  INDEX `idx_product` (`product_id`),
  INDEX `idx_user`    (`user_id`)
) ENGINE=InnoDB;

INSERT INTO `product` (`name`, `stock`, `price`)
VALUES ('限量秒杀商品 A', 100, 99.00);
