package com.diluxue.diplus.boot.module.system.department.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 部门持久化实体。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
@NoArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("department")
public class DepartmentEntity extends BaseEntity {

    /** 部门主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 部门名称。 */
    private String departmentName;

    /** 上级部门主键，顶级部门为 0。 */
    @SerializeAsString
    private Long parentId;

    /** 显示排序，升序排列。 */
    private Integer sort;

    /** 部门负责人用户主键。 */
    @SerializeAsString
    private Long managerId;

    /** 备注。 */
    private String remark;

    /** 逻辑删除标记，0 未删除，1 已删除。 */
    private Integer deleted;
}
