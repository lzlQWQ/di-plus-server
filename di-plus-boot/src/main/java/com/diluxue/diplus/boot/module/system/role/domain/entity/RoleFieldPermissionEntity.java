package com.diluxue.diplus.boot.module.system.role.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 角色字段授权持久化实体，映射 {@code role_field_permission} 表，记录角色对业务字段的查看或修改动作授权。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@TableName("role_field_permission")
public class RoleFieldPermissionEntity extends BaseEntity {

    /**
     * 主键标识，由全局雪花算法策略生成。
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 关联角色主键，逻辑关联 {@code role.id}。
     */
    @SerializeAsString
    private Long roleId;

    /**
     * 字段所属业务资源标识，区分大小写。
     */
    private String resourceCode;

    /**
     * 字段标识，区分大小写。
     */
    private String fieldCode;

    /**
     * 字段动作类型编码，1 表示查看、2 表示修改，每个动作独立占一行。
     *
     * @see FieldActionEnum
     */
    private Integer actionType;

    /**
     * 逻辑删除状态，0 表示授权有效，1 表示已撤销。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
