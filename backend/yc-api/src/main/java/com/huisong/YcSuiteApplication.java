package com.huisong;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 慧淞信息技术一体化企业管理系统 V1.0 启动类。
 *
 * 单进程模块化单体，扫描 com.huisong 下所有业务模块。
 *
 * @author 老周
 * @since 2026-10-06
 */
@SpringBootApplication(scanBasePackages = "com.huisong")
@MapperScan("com.huisong.**.mapper")
@EnableScheduling
@EnableTransactionManagement
public class YcSuiteApplication {

    public static void main(String[] args) {
        SpringApplication.run(YcSuiteApplication.class, args);
    }
}
