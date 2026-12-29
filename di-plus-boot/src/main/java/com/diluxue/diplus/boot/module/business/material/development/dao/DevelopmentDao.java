package com.diluxue.diplus.boot.module.business.material.development.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Map;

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
