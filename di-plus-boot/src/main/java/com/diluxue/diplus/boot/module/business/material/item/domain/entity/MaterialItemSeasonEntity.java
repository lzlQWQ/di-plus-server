package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料适用年份季节。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_season")
public class MaterialItemSeasonEntity extends MaterialDetailEntity {

    /** 年份。 */
    @SerializeAsString
    private Long yearId;

    /** 季节。 */
    @SerializeAsString
    private Long seasonId;
}
