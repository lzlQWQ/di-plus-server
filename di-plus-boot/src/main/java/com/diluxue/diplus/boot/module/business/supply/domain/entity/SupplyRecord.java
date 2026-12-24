package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 一次业务分批记录，来源及批次维度由服务端确定，实体不直接用作响应。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("supply_record")
public class SupplyRecord extends BaseEntity {
    /** 主键 */
    @TableId
    public Long id;
    /** 业务类型 */
    public String kind;
    /** 编号 */
    public String number;
    /** 状态 */
    public String status;
    /** 建档部门 */
    public Long departmentId;
    /** 业务日期 */
    public LocalDate bizDate;
    /** 名称 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String name;
    /** 所属公司 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long companyId;
    /** 地址 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String address;
    /** 仓库 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long warehouseId;
    /** 货位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long binId;
    /** 授权人员 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long employeeId;
    /** 科目类别 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String category;
    /** 采购单 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long purchaseOrderId;
    /** 采购明细 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long purchaseId;
    /** 批次 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String batch;
    /** 数量 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal quantity;
    /** 来源单据 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceId;
    /** 不合格数 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal rejected;
    /** 缺陷说明 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String defect;
    /** 已确认抵扣 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long reservationId;
    /** 生产明细 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long productionId;
    /** 生产单 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long orderId;
    /** 用料行 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long bomId;
    /** 需求款色行 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleLineId;
    /** 原因 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String reason;
    /** 款号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleId;
    /** 原物料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long originalId;
    /** 物料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long materialId;
    /** 外发工序 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long processId;
    /** 加工厂 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long factoryId;
    /** 单价 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 生产线 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long lineId;
    /** 当日产能 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal capacity;
    /** 交期 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate dueDate;
    /** 凭证科目 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long subjectId;
    /** 本方银行账号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long accountId;
    /** 金额 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 备注 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 单位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String unit;
    /** 规格 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String spec;
    /** 颜色色号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 往来单位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long partyId;
    /** 客户建成品仓的内部防重键，普通建仓表单不接受该键。 */
    public Long customerId;
    /** 币种 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long currencyId;
    /** 采购价格 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal unitCost;
    /** 入库批次 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long lotId;
    /** 版本用料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String revision;
    /** 版本 */
    @Version
    public Integer version;
    /** 删除标识 */
    @TableLogic
    public Boolean deleted;
}
