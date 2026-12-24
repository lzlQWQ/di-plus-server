package com.diluxue.diplus.boot.module.business.process.operation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工序与部位唯一多对多关联实体，映射表 {@code process_operation_part}。
 *
 * <p>作为工序 ↔ 部位关系的唯一事实源，仅由工序档案保存/导入/删除维护；部位档案默认工序绝不反向改写本表。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("process_operation_part")
public class ProcessOperationPartEntity extends BaseEntity {

    /** 关联记录主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 工序主键 ID。 */
    @SerializeAsString
    private Long operationId;

    /** 部位主键 ID。 */
    @SerializeAsString
    private Long partId;

    /** 工序内部位选择顺序（从 0 递增）。 */
    private Integer sortOrder;

    /** 逻辑删除标志（0 有效、1 已删除）。 */
    @TableLogic
    private Integer deleted;
}
