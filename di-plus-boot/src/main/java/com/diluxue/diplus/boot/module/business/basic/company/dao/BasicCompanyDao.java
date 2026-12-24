package com.diluxue.diplus.boot.module.business.basic.company.dao;

import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 公司档案锁定与引用检查。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface BasicCompanyDao extends BaseMapper<BasicCompanyEntity>, DataChangeLogSnapshotProvider {

    @Override
    default boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE;
    }

    @Override
    default BasicCompanyEntity snapshot(Long targetDataId) {
        // 通过实体读取，避免输出 VO 的当前查看权影响实际审计差异。
        return selectById(targetDataId);
    }


    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);

    /** 当前读检查往来单位和仓库引用，任一引用存在即阻止删除。 */
    boolean referenced(@Param("id") Long id);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
