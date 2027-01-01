package com.diluxue.diplus.boot.module.business.annual.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity;
import java.util.Map;
import com.diluxue.diplus.base.module.support.dict.domain.vo.DictDataVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/**
 * 年度企划持久化与事务内变更快照。
 * @author Codex
 * @since 2026/12/31
 */
@Mapper
public interface AnnualPlanDao extends BaseMapper<AnnualPlanEntity>, DataChangeLogSnapshotProvider {

    /**
     * 核对类型值 -> 仅为年度企划提供审计。
     * @param businessType 审计框架分派的业务类型
     * @return 类型不符时返回 false，由框架选用其他业务提供者
     */
    @Override
    default boolean supports(int businessType) {
        // 不与其他业务单据的记录混用。
        return businessType == DataChangeLogBusinessTypeEnum.ANNUAL_PLAN_VALUE;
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
        return row == null ? null : Map.of("version", row.getVersion());
    }

    /** 已在应用层校验固定字典范围。写入时按字典和明细序一次锁定本次复核所用的字典项。 */
    List<DictDataVO> lockOptions();
}
