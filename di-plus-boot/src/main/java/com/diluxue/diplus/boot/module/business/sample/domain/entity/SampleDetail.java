package com.diluxue.diplus.boot.module.business.sample.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 样单和评审的独立业务明细，不参与样品件数、工资产量与借样额度计算。 */
@Data
@EqualsAndHashCode(callSuper=true)
@TableName("sample_detail")
public class SampleDetail extends BaseEntity implements DetailColumn {
    /** 业务行稳定主键。 */
    @TableId
    public Long id;
    /** 继承当前单据的数据范围与状态。 */
    public Long documentId;
    /** 分组名只允许由入口白名单赋值。 */
    public String detailGroup;
    /** 组内顺序。 */
    @TableField("biz_seq")
    public Integer seq;
    /** 面辅料。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long materialId;
    /** 每件用料单耗或报价工序用量，按明细组互斥，独立于参考工时。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal quantity;
    /** 规格。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String spec;
    /** 用途。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String usageName;
    /** 损耗率（%）。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal lossRate;
    /** 明细备注。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 工序名称。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String operationName;
    /** 部位。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String part;
    /** 员工。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long employeeId;
    /** 工时。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal hours;
    /** 工价（元）。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 尺寸部位。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String measurePart;
    /** 尺码。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String measureSize;
    /** 标准尺寸。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal standardValue;
    /** 实测尺寸。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal actualValue;
    /** 允许偏差。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal tolerance;
    /** 包装名称。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String packName;
    /** 包装数量。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal packQuantity;
    /** 包装单位。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String packUnit;
    /** 样衣图片。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public Long photoId;
    /** 图片说明。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String photoCaption;
    /** 实验部位。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String testPart;
    /** 实验颜色。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String testColor;
    /** 实验项目。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String experimentName;
    /** 验证时长。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal verifyDuration;
    /** 验证次数。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public BigDecimal verifyFrequency;
    /** 验证结果。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String verifyResult;
    /** 处理方案。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String handleScheme;
    /** 处理结果。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String handleResult;
    /** 不合格原因。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String failureReason;
    /** 责任归属。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String responsibilityOwner;
    /** 报价方案名。 */
    public String schemeName;
    /** ISO 币种。 */
    public String currency;
    /** 一单位报价币种对应人民币元。 */
    public BigDecimal exchangeRate;
    /** 本方案报价件数。 */
    public BigDecimal projectQty;
    /** 行乐观锁。 */
    @Version
    public Integer version;
    /** 移除保留历史。 */
    @TableLogic
    public Boolean deleted;
    /** 按独立组名与行主键存储。 */
    @TableField(exist=false)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    public Map<String,List<String>> rowExtensions;
}
