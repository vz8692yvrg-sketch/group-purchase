package com.campus.groupbuy;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 社区团购（生鲜自提）拼团系统 启动类
 * 认证完全由 JWT 过滤器负责，排除默认 UserDetailsService 自动配置，避免生成随机密码
 */
@EnableScheduling
@MapperScan("com.campus.groupbuy.mapper")
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class GroupPurchaseApplication {

    public static void main(String[] args) {
        SpringApplication.run(GroupPurchaseApplication.class, args);
    }
}
