package com.diluxue.diplus.boot.module.business.material.conversion.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 单位换算锁定与引用检查。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface MaterialConversionDao extends BaseMapper<MaterialConversionEntity>, DataChangeLogSnapshotProvider {

    /** 仅承接单位换算审计快照。 */
    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE;
    }

    /** 审计记录从实际业务实体读取，前端无权指定快照。 */
    @Override
    default MaterialConversionEntity snapshot(Long targetDataId) {
        return selectById(targetDataId);
    }

    /** 按顺序索引锁定最后一行，新增始终位于末尾。 */
    Integer lockLastOrder();

    /** 仅锁定顺序调整所需的有效记录键、序号与版本。 */
    java.util.List<MaterialConversionEntity> lockOrdered();

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);

    /** 双向判断单位对是否仍被物料引用。
     * @param a 单位一
     * @param b 单位二
     * @return 是否命中
     */
    boolean referenced(@Param("a") Long a, @Param("b") Long b);

    /** 按正反方向查找同一有效换算。
     * @param a 单位一
     * @param b 单位二
     * @return 命中值，未命中时为空
     */
    MaterialConversionEntity lockPair(@Param("a") Long a, @Param("b") Long b);

    /** 查询字典选项的当前引用，未被使用时返回 false。
     * @param id 原字典项主键
     * @return 是否被引用
     */
    boolean usesOption(@Param("id") Long id);
}
