package com.diluxue.diplus.boot.module.business.product.application.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;


/**
 * 款号申请持久化实体。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_application")
public class ProductApplicationEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 建档员工所属部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 申请单号。 */
    private String number;

    /** 货品名称。 */
    private String name;

    /** 款式说明。 */
    private String designDescription;

    /** 计量单位。 */
    @SerializeAsString
    private Long unitId;

    /** 预计数量。 */
    private Integer estimateQty;

    /** 已撤回。 */
    private Boolean withdrawnFlag;

    /** 生成款号。 */
    @SerializeAsString
    private Long itemId;

    /** 送审时生成的报价，仅在报价作废且撤回送审时解除。 */
    @SerializeAsString
    private Long quoteId;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;
}
