package com.diluxue.diplus.boot.module.business.process.incoming.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

/**
 * 来料加工工序持久化与事务内变更快照。
 * @author DiPlus
 * @since 2026/12/31
 */
@Mapper
public interface ProcessIncomingDao extends BaseMapper<ProcessIncomingEntity>, DataChangeLogSnapshotProvider {

    /**
     * 核对类型值 -> 仅为来料加工工序提供审计。
     * @param businessType 审计框架分派的业务类型
     * @return 类型不符时返回 false，由框架选用其他业务提供者
     */
    @Override
    default boolean supports(int businessType) {
        // 不与外发工序和客户来料的同号记录混用。
        return businessType == DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE;
    }

    /**
     * 按真实主键读取当次记录 -> 保留版本，删除或缺失返回空，不记录名称、关联键和动态值。
     * @param id 当前事务处理的档案主键
     * @return 可见记录的当前版本，缺失时返回空，读取错误由审计事务处理
     */
    @Override
    default Map<String, Object> snapshot(Long id) {
        // 仅内部切面使用，禁止将投影作为业务查询结果。
        var row = selectById(id);
        return row == null ? null : Map.of("version", row.getVersion(), "enabled", row.getEnabled());
    }
}
