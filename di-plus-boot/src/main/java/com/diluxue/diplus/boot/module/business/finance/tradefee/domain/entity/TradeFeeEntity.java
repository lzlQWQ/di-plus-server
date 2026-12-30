package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.List;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;

/**
 * 一组出货货品、一笔入库费用或一份申请构成一个独立审核单元。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName(value = "finance_trade_fee", autoResultMap = true)
public class TradeFeeEntity extends BaseEntity {
    /** 财务单主键。 */
    @TableId
    public Long id;
    /** 原建档部门。 */
    public Long departmentId;
    /** 来源初次生成时的版本。 */
    public Integer sourceVersion;
    /** 活跃来源唯一占用，作废后释放。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String claimKey;
    /** 单号。 */
    public String number;
    /** 业务类型。 */
    public String kind;
    /** 状态。 */
    public String status;
    /** 入库或出库来源。 */
    public Long sourceId;
    /** 出库货品行。 */
    public Long sourceLineId;
    /** 多行合票包含第一行，历史单行保持空值。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    public List<Long> invoiceLineIds;
    /** 分行计价的完整来源与申报快照。历史统一单价票保留空值。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    public List<InvoiceItem> invoiceItems;

    /** 货币和数量用十进制字符串保存，避免数据库 JSON 浮点转换破坏核价精度。 */
    public record InvoiceItem(Long sourceId, Long sourceLineId, Integer sourceVersion, String sourceDate,
                              Long customerId, Long currencyId, String currencyCode, String unit,
                              @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantity,
                              @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
                              @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal declarePrice,
                              @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount, String remark) {}

    /** 来源数量。 */
    public BigDecimal quantity;
    /** 出库价。 */
    public BigDecimal price;
    /** 申报价。 */
    public BigDecimal declarePrice;
    /** 开票金额。 */
    public BigDecimal amount;
    /** 已核价。 */
    public Boolean verified;
    /** 费用项目。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long feeId;
    /** 费用金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal feeAmount;
    /** 凭证编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String voucher;
    /** 绑定的财务专用凭据，保存时整组核对归属。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    public List<Long> attachmentIds;
    /** 船名航次或航班。 */
    public String voyage;
    /** 起运港。 */
    public Long departurePortId;
    /** 到达港。 */
    public Long arrivalPortId;
    /** 该批体积（立方米）。 */
    public BigDecimal volume;
    /** 原分摊总体积。 */
    public BigDecimal totalVolume;
    /** 分摊首张费用单号。 */
    public String allocationNumber;
    /** 原分摊总金额。 */
    public BigDecimal allocationTotal;
    /** 事由。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 退回原因。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String reason;
    /** 关联异常费用。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long expenseId;
    /** 并发版本。 */
    @Version
    public Integer version;
    /** 保留历史记录。 */
    @TableLogic
    public Boolean deleted;
}
