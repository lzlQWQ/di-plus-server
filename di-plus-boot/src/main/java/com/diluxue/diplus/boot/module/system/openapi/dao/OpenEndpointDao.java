package com.diluxue.diplus.boot.module.system.openapi.dao;

import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 开放应用逐接口授权。复合主键兼容历史路径，字段规则与路径同事务写入。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Mapper
public interface OpenEndpointDao {
    /** 管理端读取应用的全部路径和限制。 */
    List<Endpoint> listByApp(@Param("appId") long appId);

    /** 网关只读本次操作，历史键和当前键均命中时取两者交集。 */
    List<Endpoint> findRoute(@Param("appId") long appId, @Param("route") String route,
                             @Param("legacy") String legacy);

    /** 应用已加锁并完成版本校验后，整体替换逐接口授权。 */
    int deleteByApp(@Param("appId") long appId);

    /** 按复合键批量写入同一应用的接口与字段限制。 */
    int insertAll(@Param("appId") long appId, @Param("rows") List<Endpoint> rows);
}
