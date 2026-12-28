package com.diluxue.diplus.boot.module.business.finished.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection;
import org.apache.ibatis.annotations.Mapper;

/** 成品检验单数据访问。 */
@Mapper
public interface FinishedInspectionDao extends BaseMapper<FinishedInspection> {
    /**
     * 持有制单锁后检查全部部门的下游引用，避免未授权部门的检验被来源变更破坏。
     * @param mpsId 已授权的生产制单
     * @param deleting 删除制单或移除配码时包含已作废的引用
     * @return 是否存在阻止操作的检验记录
     */
    default boolean inUseByMps(Long mpsId, boolean deleting) {
        // 只返回是否存在，不泄露引用记录标识或业务数据。
        return exists(Wrappers.lambdaQuery(FinishedInspection.class)
                .eq(FinishedInspection::getMpsId, mpsId).ne(!deleting, FinishedInspection::getStatus, "VOID"));
    }
}
