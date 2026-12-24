package com.diluxue.diplus.boot.module.business.product.standard.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 执行标准档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "product_standard", autoResultMap = true)
public class ProductStandardEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 标准名称。 */
    @DataChangeLogFieldLabel("标准名称")
    private String name;

    /** 执行标准。 */
    @DataChangeLogFieldLabel("执行标准")
    private String standard;

    /** 安全类别。 */
    @DataChangeLogFieldLabel("安全类别")
    private String safe;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
