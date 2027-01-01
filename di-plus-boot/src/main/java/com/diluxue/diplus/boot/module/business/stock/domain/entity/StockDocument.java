package com.diluxue.diplus.boot.module.business.stock.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存单据，只在业务服务内处理，输出前须裁剪业务字段与关联资料。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("stock_document")
public class StockDocument extends BaseEntity implements PageDesignService.Row {
    /** 业务审核时复核本单凭图，有权详情显示预览。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long receiptImage;
    /** 仅销售出库。首图以外的有序主键随原单版本保存，不单独登记为可编辑字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String receiptImageExtras;
    /** 联动销售单归属入库，后续普通接口不准改写。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    public Long receiptOriginId;
    /** 本轮过账预分配的销售单主键，冲销后释放关联。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long receiptSaleId;
    /** 自动流程结束时的版本，人工改动后禁止静默撤单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Integer receiptSaleVersion;
    /** 主键。 */
    @TableId
    public Long id;
    /** 库存单号。 */
    public String number;
    /** 单据类别，使用 {@link StockKind} 的枚举名。 */
    public String kind;
    /** 审批及过账状态，作废与删除分别记录。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 业务日期。 */
    @TableField(value = "biz_date")
    public LocalDate date;
    /** 本单据所属仓库，调拨时为调出仓。 */
    public Long warehouseId;
    /** 调入仓库。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long targetWarehouseId;
    /** 智能调拨的通知来源，服务端赋值，库存页面不得提交或透出此内部关联。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonIgnore
    public Long noticeAllotId;
    /** 仅在制单样衣审核事务内绑定，冲销作废后仍保留历史归属。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonIgnore
    public Long mpsSampleId;
    /** 服务器根据库存抵扣单生成，原批次归属变更不再次记实存。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonIgnore
    public Long reservationHoldId;
    /** 已关闭余量的配货来源，仅内部创建调拨时绑定。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonIgnore
    public Long allocationOriginId;
    /** 仅配货关闭时由服务端记录，恢复后释放，单行只能关联一次有效调拨。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @com.fasterxml.jackson.annotation.JsonIgnore
    public Long allocationTransferId;
    /** 销售出库审价，仅允许独立动作置位。 */
    public Boolean priceApproved;
    /** 成品单据财审，仅允许独立动作置位。 */
    public Boolean financeApproved;
    /** 已完成客户收货确认，不代表库存再次扣减。 */
    public Boolean received;
    /** 销售客户。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long customerId;
    /** 次品退厂的加工厂，按原入库来源复核。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long factoryId;
    /** 辅料单头框码，清框后允许重新绑定另一物理框。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String frameCode;
    /** 库存变动原因。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String reason;
    /** 卷匹和期初入库单的条码启停，单据状态独立。 */
    public Boolean barcodeState;
    /** 单据合计数量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal totalQuantity;
    /** 单据合计金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal totalAmount;
    /** 单据备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 乐观锁版本，更新时须与当前记录一致。 */
    @Version
    public Integer version;
    /** 逻辑删除标志，历史行仍保留。 */
    @TableLogic
    public Boolean deleted;
    /** 仅供明细动态列工作簿定位当前单据下已授权的行。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<StockLine> lines;
    /** 经页面设计服务校验的扩展值，不写入业务表及日志。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
}
