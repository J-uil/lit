package com.campus.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 校园接单服务平台启动类。
 *
 * <p>@EnableScheduling 用于开启定时任务：订单超时检测、完成后自动确认等。</p>
 */
@SpringBootApplication
@EnableScheduling
public class CampusOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusOrderApplication.class, args);
    }
}
