package com.diluxue.diplus.base.module.support.config;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.config.domain.ConfigEntity;
import com.diluxue.diplus.base.module.support.config.domain.dto.query.ConfigQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 系统参数配置 config Dao层
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface ConfigDao extends BaseMapper<ConfigEntity> {

    /**
     * 分页查询系统配置
     *
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param page 业务请求参数
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    List<ConfigEntity> queryPage(Page page, @Param("query") ConfigQueryDTO queryDTO);

    /**
     * 根据key查询获取数据
     *
     */
    ConfigEntity selectByKey(String key);
    /** 锁定一条有效配置，协议发布在同一事务内串行。
     * @param key 配置键
     * @return 当前配置，缺失为空 */
    ConfigEntity selectByKeyForUpdate(@Param("key") String key);
}
