package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 适用客户只允许跟随已锁定的面辅料主档维护。
 * @author lzl
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_customer")
public class MaterialItemCustomerEntity extends BaseEntity {
    /** 关系主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 关联的面料或辅料。 */
    @SerializeAsString
    private Long materialId;

    /** 适用客户。 */
    @SerializeAsString
    private Long customerId;

    /** 保留选择顺序。 */
    private Integer sortOrder;

    /** 与主档版本一起防止覆盖并发改动。 */
    @Version
    private Integer version;

    /** 解除关联后保留审计来源。 */
    @TableLogic
    private Boolean deleted;
}
