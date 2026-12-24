package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款号客户持久化实体，对应已建表 {@code product_item_customer}。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_customer")
public class ProductItemCustomerEntity extends BaseEntity {

    /** 款号客户关系主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属款号 ID。 */
    @SerializeAsString
    private Long itemId;

    /** 关联客户档案 ID。 */
    @SerializeAsString
    private Long customerId;

    /** 该客户使用的客户款号。 */
    private String customerItemCode;

    /** 该客户使用的客户款名。 */
    private String customerItemName;

    /** 是否为主客户标记（false 否，true 是）。 */
    private Boolean primaryFlag;

    /** 乐观锁版本号，用于并发更新校验。 */
    @Version
    private Integer version;

    /** 逻辑删除状态（false 有效，true 已删除）。 */
    @TableLogic
    private Boolean deleted;
}
