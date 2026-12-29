package com.diluxue.diplus.boot.module.business.quality.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 检验项目与工艺不良参数及审计快照。
 * @author Codex
 * @since 2026/12/29
 */
@Mapper
public interface QualityCriterionDao extends BaseMapper<QualityCriterionEntity>, DataChangeLogSnapshotProvider {
    /**
     * 反查额外挂接在指定上级下的记录，状态和分页交原查询统一处理。
     * @param parentId 上级参数主键
     * @return 未删除的子项标识，查询异常交事务回滚
     */
    List<Long> extraChildren(@Param("parentId") Long parentId);

    /**
     * 从已锁定的来源集合反查全部关系，停用项也参与完整性核对。
     * @param parents 全部来源主键，非空且已去重
     * @return 主上级或任一其他上级命中的节点总数，共享节点只计一次
     */
    long countChildren(@Param("parents") List<Long> parents);

    /**
     * 写入前的同名检查，主上级和其他上级均参与，停用项仍保留名称。
     * @param item 拟保存的工艺内容或不良定义
     * @param parents 已锁定的全部上级主键
     * @return 任一上级已存在其他同名记录时为真，查询异常终止写入
     */
    boolean nameConflict(@Param("item") QualityCriterionEntity item, @Param("parents") List<Long> parents);
    /** 仅处理检验参数。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE;
    }

    /** 按参数主键读取审计快照。 */
    @Override
    default QualityCriterionEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }
}
