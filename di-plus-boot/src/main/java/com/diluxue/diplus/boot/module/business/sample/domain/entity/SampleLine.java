package com.diluxue.diplus.boot.module.business.sample.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.*;
import com.diluxue.diplus.base.module.support.audit.security.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 样衣管理 · 单据明细。仅业务服务使用，禁止作为未裁剪的响应对象。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sample_line")
public class SampleLine extends BaseEntity implements DetailColumn {
    /** 业务行稳定主键。 */
    @TableId
    public Long id;
    /** 样衣单据主键。 */
    public Long documentId;
    /** 行位置。 */
    @TableField(value = "biz_seq")
    public Integer seq;
    /** 面辅料。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long materialId;
    /** 规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String spec;
    /** 数量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal quantity;
    /** 单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 报价净用量的追加损耗百分比，历史含损耗用量留空。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal lossRate;
    /** 颜色。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 尺码。 */
    @TableField(value = "biz_size", updateStrategy = FieldStrategy.ALWAYS)
    public String size;
    /** 已审样品单的逐件码。历史和按件数借样的明细不填。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String pieceCode;
    /** 员工。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long employeeId;
    /** 样板节点。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long nodeId;
    /** 样板派工组。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String teamName;
    /** 排期工序对应的评审问题。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long repairLineId;
    /** 样单配码明细，历史无键不推断。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long orderLineId;
    /** 进度和产能引用的排期任务，工作号不作为关联键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long scheduleLineId;
    /** 开始日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate startDate;
    /** 结束日期。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate endDate;
    /** 部位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String part;
    /** 问题。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String issue;
    /** 建议。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String suggestion;
    /** 评审图片只能绑定通用目录的授权文件。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long reviewImageId;
    /** 评审图片 2 只作补充展示，不绑定主图坐标及批注。 */
    @TableField(value = "review_image2_id", updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long reviewImage2Id;
    /** 评审图片 3 只作补充展示，不绑定主图坐标及批注。 */
    @TableField(value = "review_image3_id", updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long reviewImage3Id;
    /** 评审图片 4 只作补充展示，不绑定主图坐标及批注。 */
    @TableField(value = "review_image4_id", updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long reviewImage4Id;
    /** 位置采用百分数以适配图片缩放。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal pointX;
    /** 自图片顶部起的纵向百分数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal pointY;
    /** 图片批注原文不写入操作日志。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String annotation;
    /** 进度（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal progress;
    /** 工时。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal hours;
    /** 样品订单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceId;
    /** 进度或产能的来源行，手工计件时为空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long workLineId;
    /** 防重占用键，作废或移除时置空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Long activeWorkLineId;
    /** 进度、产能及手工工资登记的同一批工作编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String workCode;
    /** 仅由工资服务从已校验的订单、员工和工作号构造，作废或移除时释放。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String activeWorkKey;
    /** 工作内容。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String workName;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 行金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal lineAmount;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 移除明细后保留原值。 */
    @TableLogic
    public Boolean deleted;
    /** 仅传递经页面设计模块校验的扩展值。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
