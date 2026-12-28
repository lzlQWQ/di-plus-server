package com.diluxue.diplus.boot.module.business.finished.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 成品检验单。取自制单的字段在送检时固定。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("finished_inspection")
public class FinishedInspection extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 单号。 */
    public String number;
    /** 状态。 */
    public String status;
    /** 建档部门。 */
    public Long departmentId;
    /** 送检日期。 */
    @TableField("biz_date")
    public LocalDate date;
    /** 生产制单。 */
    public Long mpsId;
    /** 制单配码。 */
    public Long mpsLineId;
    /** 制单号。 */
    public String mpsNo;
    /** 生产订单号。 */
    public String productionNo;
    /** 款号。 */
    public String itemCode;
    /** 款名。 */
    public String itemName;
    /** PO。 */
    public String po;
    /** 颜色。 */
    public String color;
    /** 尺码。 */
    public String sizeName;
    /** 配码件数。 */
    public BigDecimal lineQuantity;
    /** 送检件数。 */
    public Integer batchQty;
    /** 实检件数。 */
    public Integer inspectionQty;
    /** 不良件数。 */
    public Integer badQty;
    /** 合格件数。 */
    public Integer goodQty;
    /** 检验合格。 */
    public Boolean passed;
    /** 原检验单。 */
    public Long parentId;
    /** 检验方案。 */
    public Long planId;
    /** 缺陷说明。 */
    public String defect;
    /** 缺陷图片。 */
    public String defectImages;
    /** 备注。 */
    public String remark;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 由动态字段服务维护。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> extensions;
    /** 当前单据的稳定项目行，供工作簿和必填校验读取。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public List<FinishedInspectionLine> lines;
    /** 试算时的来源版本，供提交时核对，保存后使用固定项目快照。 */
    @TableField(exist = false)
    public Integer mpsVersion;
}
