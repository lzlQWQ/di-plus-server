package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 每张检验单独占一份明细，主单版本锁和明细版本锁在同一事务生效。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "supply_inspection_detail", autoResultMap = true)
public class InspectionDetailEntity extends BaseEntity {
    /** 存储主键，不提供按此主键对外查询的入口。 */
    @TableId
    private Long id;
    /** 父检验单。 */
    private Long inspectionId;
    /** 仅面料逐卷实测，不作为库存分卷动作。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Roll> rolls = List.of();
    /** 按录入顺序记录缺陷，图片必须属于父单。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Flaw> flaws = List.of();
    /** 独立乐观锁。 */
    @Version
    private Integer version;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;

    /** 卷号、实测数量与不良数量均按检验单单位填写。 */
    public record Roll(String rollNo, String rollQuantity, String rollRejected) {}

    /** 缺陷分项，图片存本单文件主键串，不存路径。 */
    public record Flaw(String flawRollNo, String flawName, String flawPosition, String flawPoints,
                       String flawQuantity, String flawImages) {}
}
