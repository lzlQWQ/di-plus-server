package com.diluxue.diplus.boot.module.business.finished.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 检验项目。取自制单的字段在送检时固定。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("finished_inspection_line")
public class FinishedInspectionLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 检验单。 */
    public Long inspectionId;
    /** 行号。 */
    public Integer seq;
    /** 技术项目键。 */
    public String sourceKey;
    /** 检验类别。 */
    public String kind;
    /** 检验项目。 */
    public String label;
    /** 检验标准。 */
    public String standard;
    /** 尺寸公差。 */
    public BigDecimal tolerance;
    /** 实测尺寸。 */
    public BigDecimal actual;
    /** 项目合格。 */
    public Boolean qualified;
    /** 检验说明。 */
    public String note;
    /** 物料。 */
    public Long materialId;
    /** 辅料标志。 */
    public Boolean accessoryFlag;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 由动态字段服务维护。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public Map<String, List<String>> rowExtensions;
}
