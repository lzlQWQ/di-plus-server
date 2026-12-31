package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * 制单样衣账，一张借出或归还单对应一个制单成品批次。库存单编号由库存模块独立管理。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@Setter
@TableName("mps_sample")
public class MpsSampleEntity extends BaseEntity {
    /** 仅草稿允许填写。 */
    public static final String DRAFT = "DRAFT";
    /** 仅库存过账成功时进入此状态。 */
    public static final String APPROVED = "APPROVED";
    /** 借出时扣减成品批次。 */
    public static final String LOAN = "LOAN";
    /** 归还时恢复同一制单的成品库存。 */
    public static final String RETURN = "RETURN";
    /** 草稿删除保留历史，不再参与借还核量。 */
    @TableLogic
    private Boolean deleted;
    /** 资料按建档部门和创建人控制。 */
    private Long departmentId;
    /** 台账主键。 */
    @TableId
    private Long id;
    /** 并发版本。 */
    @Version
    private Integer version;
    /** 单号。 */
    private String number;
    /** 借还类型。 */
    private String kind;
    /** 状态。 */
    private String status;
    /** 业务日期。 */
    @TableField("biz_date")
    private LocalDate date;
    /** 用途。 */
    private String purpose;
    /** 送检类型。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String inspection;
    /** 借还人员。 */
    private Long employeeId;
    /** 仓库。 */
    private Long warehouseId;
    /** 成品批次。 */
    private Long lotId;
    /** 生产制单。 */
    private Long mpsLineId;
    /** 款号。 */
    private Long styleId;
    /** 规格。 */
    private Long skuId;
    /** 库位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long binId;
    /** PO。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String po;
    /** 颜色。 */
    private String color;
    /** 尺码。 */
    @TableField("size_name")
    private String size;
    /** 件数。 */
    private BigDecimal quantity;
    /** 已归还件数。 */
    private BigDecimal returnedQuantity;
    /** 原借出单。 */
    private Long sourceId;
    /** 联动库存单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long stockId;
    /** 冲销时核对原库存单的真实过账版本。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer stockVersion;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
