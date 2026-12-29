package com.diluxue.diplus.boot.module.business.srm.migration.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 迁移对象，持久化使用稳定英文编码。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum MigrationObject implements BaseEnum {
    /** 目录。 */
    CATEGORY("目录"),
    /** 人员。 */
    PERSON("人员"),
    /** 供应商。 */
    SUPPLIER("供应商"),
    /** 加工厂。 */
    FACTORY("加工厂"),
    /** 收款账户。 */
    ACCOUNT("收款账户"),
    /** 供货组合。 */
    RELATION("供货组合"),
    /** 物料。 */
    MATERIAL("物料"),
    /** 评分。 */
    SCORE("评分"),
    /** 历史凭据。 */
    HISTORY("历史凭据"),
    /** 衣智差异。 */
    RECONCILE("衣智差异");

    /** 后台显示用中文名称。 */
    private final String desc;

    /** 读取枚举名 -> 返回对账编码。 */
    @Override
    public String getValue() {
        // 编码与持久化列保持一致。
        return name();
    }
}
