package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料风险评估。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_risk")
public class MaterialItemRiskEntity extends MaterialDetailEntity {

    /** 风险类型。 */
    private String riskType;

    /** 风险内容。 */
    private String content;

    /** 应对方案。 */
    private String advice;

    /** 备注。 */
    private String remark;
}
