package com.diluxue.diplus.boot.module.business.supply.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 面辅料批次检验方式，决定是否必须录入实抽数量。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@RequiredArgsConstructor
public enum InspectionType implements BaseEnum {
    /** 整批受检，实检数等于批次数。 */
    FULL("FULL", "全检"),
    /** 抽检数单独录入，必须落在本批覆盖量内。 */
    SAMPLE("SAMPLE", "抽检"),
    /** 仅启用且标有免检的物料分类，可按授权放行。 */
    EXEMPT("EXEMPT", "免检");

    /** 业务请求和数据库共同保存的检验方式。 */
    private final String value;
    /** 表单显示名称。 */
    private final String desc;
}
