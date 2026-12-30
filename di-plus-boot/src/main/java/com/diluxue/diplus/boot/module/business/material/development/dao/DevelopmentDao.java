package com.diluxue.diplus.boot.module.business.material.development.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentLineEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentTemporaryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Map;
import java.util.Collection;
import java.util.List;

/**
 * 开发单锁定及脱敏审计。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface DevelopmentDao extends BaseMapper<DevelopmentEntity>, DataChangeLogSnapshotProvider {
    /**
     * 锁定范围内的原单。无权限时与不存在均返回空。
     * @param id 主键
     * @param scope 服务端解析的写入范围
     * @return 事务内最新单据
     */
    DevelopmentEntity lock(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 在原单操作范围内读取明细，以持久化顺序返回。办理前额外加锁。
     * @param id 业务层已经核实的父记录
     * @param scope 开发单本人及部门范围
     * @param lock 是否锁定关联行
     * @return 明细行，旧手工单返回空表
     */
    List<DevelopmentLineEntity> lines(@Param("id") Long id, @Param("scope") ResolvedDataScope scope,
            @Param("lock") boolean lock);

    /**
     * 只按开发范围及既有来源标识查询临时料，提交按主键序锁定。
     * @param ids 业务层核实的非空标识集合
     * @param scope 开发来源范围
     * @param lock 是否在办理前锁定来源
     * @return 本次可访问的临时料，缺失行由服务拒绝
     */
    List<DevelopmentTemporaryEntity> sources(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope, @Param("lock") boolean lock);

    /** 按业务类型选择当前提供者。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_DEVELOPMENT_VALUE;
    }

    /** 根据原单定位 -> 只保留版本和状态，缺失记录返回空。 */
    @Override
    default Map<String,Object> snapshot(Long targetDataId) {
        // 仅审计切面内部调用，不保存面料资料、工艺或动态字段。
        var row = selectById(targetDataId);
        return row == null ? null : Map.of("version",row.getVersion(),"status",row.getStatus());
    }
}
