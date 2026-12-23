package com.diluxue.diplus.boot;

import com.diluxue.diplus.base.listener.Ip2RegionListener;
import com.diluxue.diplus.base.listener.LogVariableListener;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import com.diluxue.diplus.boot.config.DevelopmentMigration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * DiPlus 服务启动入口
 *
 * @author lzl
 * @date 2026-08-19
 */
@EnableCaching
@EnableAspectJAutoProxy(proxyTargetClass = true, exposeProxy = true)
@ComponentScan(DiPlusApplication.COMPONENT_SCAN)
@MapperScan(value = DiPlusApplication.COMPONENT_SCAN, annotationClass = Mapper.class)
@SpringBootApplication(exclude = {UserDetailsServiceAutoConfiguration.class, FlywayAutoConfiguration.class})
public class DiPlusApplication {

    /** 覆盖基础模块和全部业务装配的根扫描包。 */
    public static final String COMPONENT_SCAN = "com.diluxue.diplus";

    /**
     * 启动服务并注册日志及地区资源监听器。
     * 执行流程：创建应用 -> 注册基础监听器 -> 加载配置并启动容器。
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        // 使用目标启动类作为自动配置和应用装配入口。
        SpringApplication application = new SpringApplication(DiPlusApplication.class);
        // 添加 日志监听器，使 log4j2-spring.xml 可以间接读取到配置文件的属性
        application.addListeners(new LogVariableListener(), new Ip2RegionListener());
        // 在业务 Bean 和任务访问数据源前完成受控开发库升级，禁止框架另外执行默认迁移。
        application.addInitializers(new DevelopmentMigration());
        // 完成配置加载、组件扫描和 HTTP 服务启动。
        application.run(args);
    }
}
