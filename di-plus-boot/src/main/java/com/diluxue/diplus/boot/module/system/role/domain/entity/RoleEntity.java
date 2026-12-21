package com.diluxue.diplus.boot.module.system.role.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("role")
public class RoleEntity extends BaseEntity {
    /**
     * 主键id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 角色编码
     */
    private String roleCode;

    /**
     * 角色备注
     */
    private String remark;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 更新时间
     */

    /**
     * 创建时间
     */
}
