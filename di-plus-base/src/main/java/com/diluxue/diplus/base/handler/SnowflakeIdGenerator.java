package com.diluxue.diplus.base.handler;

import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.diluxue.diplus.base.config.SnowflakeIdGeneratorProperties;
import org.springframework.stereotype.Component;

/**
 * 基于 MyBatis-Plus 默认 Snowflake 实现的业务主键生成器。
 *
 * <p>执行流程：读取已校验的工作节点和数据中心节点配置 ->
 * 创建 MyBatis-Plus 默认生成器 -> 委托生成 Long 类型业务主键。</p>
 *
 * @author lzl
 * @since 2026/08/28
 */
@Component
public class SnowflakeIdGenerator implements IdentifierGenerator {

    /**
     * MyBatis-Plus 提供的 Snowflake 生成器，负责序列号与时钟回拨处理。
     */
    private final DefaultIdentifierGenerator delegate;

    /**
     * 创建并初始化 MyBatis-Plus Snowflake 主键生成器。
     *
     * <p>执行流程：读取已通过配置绑定校验的节点参数 ->
     * 调用 MyBatis-Plus 默认生成器构造方法 -> 保存委托生成器供后续生成主键。</p>
     *
     * @param properties Snowflake 工作节点与数据中心节点配置
     */
    public SnowflakeIdGenerator(SnowflakeIdGeneratorProperties properties) {
        // 使用经范围校验的节点配置初始化 MyBatis-Plus 默认 Snowflake 算法。
        this.delegate = new DefaultIdentifierGenerator(properties.getWorkerId(), properties.getDatacenterId());
    }

    /**
     * 为 MyBatis-Plus 的 ASSIGN_ID 策略生成下一条主键。
     *
     * <p>执行流程：委托 MyBatis-Plus 默认生成器 -> 返回其生成的 Long 主键。</p>
     *
     * @param entity 待持久化实体；默认算法不依赖实体字段
     * @return 新生成的 Snowflake Long 主键
     */
    @Override
    public Long nextId(Object entity) {
        // 委托 MyBatis-Plus 生成当前实体的 Snowflake Long 主键。
        return delegate.nextId(entity);
    }

    /**
     * 为手写 Mapper XML 插入语句生成下一条 Long 主键。
     *
     * <p>执行流程：以空实体委托 MyBatis-Plus 默认生成器 -> 返回可直接绑定到 XML 参数的 Long 主键。</p>
     *
     * @return 新生成的 Snowflake Long 主键
     */
    public Long nextLongId() {
        // 为未映射实体的手写 SQL 生成 Snowflake Long 主键。
        return delegate.nextId(null);
    }
}
