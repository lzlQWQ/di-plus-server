package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 默认仓库规则持久化记录。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_warehouse_rule", autoResultMap = true)
public class BasicWarehouseRuleEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 规则名称。 */
    @DataChangeLogFieldLabel("规则名称")
    private String name;

    /** 业务类型。 */
    @DataChangeLogFieldLabel("业务类型")
    private String business;

    /** 部门。 */
    @DataChangeLogFieldLabel("部门")
    @SerializeAsString
    private Long departmentId;

    /** 物料分类。 */
    @DataChangeLogFieldLabel("物料分类")
    @SerializeAsString
    private Long categoryId;

    /** 默认仓库。 */
    @DataChangeLogFieldLabel("默认仓库")
    @SerializeAsString
    private Long warehouseId;

    /** 优先级。 */
    @DataChangeLogFieldLabel("优先级")
    private Integer priority;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
