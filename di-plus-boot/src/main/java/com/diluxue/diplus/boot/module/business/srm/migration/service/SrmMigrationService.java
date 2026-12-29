package com.diluxue.diplus.boot.module.business.srm.migration.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationAddDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO;

/**
 * 供应商迁移预检、受控导入和旧衣智只读对账。
 * @author Codex
 * @since 2026/12/29
 */
public interface SrmMigrationService {
    /**
     * 查询迁移批次，验证权限与批次一致性，冲突时拒绝操作。
     * @param query 已绑定的查询范围
     * @return 可见分页
     */
    PageResult<SrmMigrationVO> queryPage(SrmMigrationQueryDTO query);

    /**
     * 查看迁移差异，验证权限与批次一致性，冲突时拒绝操作。
     * @param id 批次主键
     * @return 批次及授权差异
     */
    SrmMigrationVO queryDetail(Long id);

    /**
     * 登记并预检来源，验证权限与批次一致性，冲突时拒绝操作。
     * @param input 待处理来源或版本
     * @return 批次及授权差异
     */
    SrmMigrationVO createPrecheck(SrmMigrationAddDTO input);

    /**
     * 确认受控迁移，验证权限与批次一致性，冲突时拒绝操作。
     * @param input 待处理来源或版本
     * @return 批次及授权差异
     */
    SrmMigrationVO createConfirmation(SrmMigrationUpdateDTO input);

    /**
     * 重跑来源预检，验证权限与批次一致性，冲突时拒绝操作。
     * @param input 待处理来源或版本
     * @return 批次及授权差异
     */
    SrmMigrationVO createRecheck(SrmMigrationUpdateDTO input);

    /**
     * 说明并跳过异常行，验证权限与批次一致性，冲突时拒绝操作。
     * @param input 待处理来源或版本
     * @return 批次及授权差异
     */
    SrmMigrationVO createExclusion(SrmMigrationUpdateDTO input);
}
