package com.diluxue.diplus.boot.module.system.role.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * 角色与数据范围关联实体，持久化角色可见范围和独立的部门、仓库集合。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@TableName(value = "role_data_scope", autoResultMap = true)
public class RoleDataScopeEntity extends BaseEntity {

    /**
     * 主键标识。
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 数据范围业务类型编码，区分部门类业务与仓库查询、操作。
     *
     * @see DataScopeTypeEnum
     */
    private Integer dataScopeType;

    /**
     * 数据可见范围编码，限定本人、部门、指定仓库或全部数据。
     *
     * @see DataScopeViewTypeEnum
     */
    private Integer viewType;

    /**
     * 指定部门范围下的部门主键集合，统一按 {@code List<Long>} 序列化与反序列化。
     */
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    @SerializeElementsAsString
    private List<Long> departmentIds;

    /** 指定仓库主键，不与部门集合混用。 */
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    @SerializeElementsAsString
    private List<Long> warehouseIds;

    /**
     * 关联角色主键标识。
     */
    @SerializeAsString
    private Long roleId;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;
}
