package com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.quality.workshop.constant.WorkshopStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 车间质检记录。来源配码和件数在扫码时固定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("quality_workshop")
public class Workshop extends BaseEntity implements PageDesignService.Row {
    /** 主键。 */
    @TableId
    public Long id;
    /** 质检单号。 */
    public String number;
    /** 建档部门。 */
    public Long departmentId;
    /** 状态见 {@link WorkshopStatus}。 */
    public String status;
    /** 派工单。 */
    public Long dispatchId;
    /** 派工单号。 */
    public String dispatchNo;
    /** 中标项目。 */
    public Long projectId;
    /** 项目用料行。 */
    public Long projectLineId;
    /** 立项单号快照。 */
    public String projectNumber;
    /** 报价用料名称快照。 */
    public String materialName;
    /** 制单。 */
    public Long mpsId;
    /** 制单号。 */
    public String mpsNo;
    /** 款号。 */
    public String itemCode;
    /** 颜色。 */
    public String color;
    /** 尺码。 */
    public String sizeName;
    /** 工序。 */
    public String processName;
    /** 委派人员。 */
    public Long inspectorId;
    /** 实检件数。 */
    public BigDecimal inspectionQty;
    /** 不良件数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal badQty;
    /** 合格计件。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal acceptedQty;
    /** 已由派工完成返工的件数。 */
    public BigDecimal repairedQty;
    /** 缺陷说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String defect;
    /** 任务备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 任务阶段留档图片。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String taskImages;
    /** 确认阶段留档图片。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String confirmImages;
    /** 结果阶段留档图片。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String resultImages;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除。 */
    @TableLogic
    public Boolean deleted;
    /** 动态值由公共页设计服务收敛。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String,List<String>> extensions;
}
