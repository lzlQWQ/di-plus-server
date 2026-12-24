package com.diluxue.diplus.boot.module.system.user.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.permission.constant.FieldActionEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * 用户直接授权持久化实体，映射 {@code user_direct_permission} 表，
 * 按行分别承载用户个人的菜单或操作授权、业务数据范围授权及字段动作授权，单行仅启用其中一组字段。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@TableName(value = "user_direct_permission", autoResultMap = true)
public class UserDirectPermissionEntity extends BaseEntity {

    /**
     * 主键标识，由全局雪花算法策略生成。
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 被授权用户主键，逻辑关联 {@code user.id}。
     */
    @SerializeAsString
    private Long userId;

    /**
     * 直接授予的页面或操作主键，逻辑关联 {@code menu.id}；仅菜单授权行填写，其余授权行置空。
     */
    @SerializeAsString
    private Long menuId;

    /**
     * 直接授予的数据范围业务类型编码；仅数据范围授权行填写，其余授权行置空。
     *
     * @see DataScopeTypeEnum
     */
    private Integer dataScopeType;

    /**
     * 直接授予的数据可见范围编码；仅数据范围授权行填写，其余授权行置空。
     *
     * @see DataScopeViewTypeEnum
     */
    private Integer viewType;

    /**
     * 指定部门数据范围下的部门主键集合，仅当 {@link #viewType} 为指定部门时存储非空列表，其余场景为 {@code null}。
     */
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    @SerializeElementsAsString
    private List<Long> departmentIds;

    /** 指定仓库主键，不与部门集合混用。 */
    @TableField(typeHandler = LongJsonListTypeHandler.class)
    @SerializeElementsAsString
    private List<Long> warehouseIds;

    /**
     * 字段所属业务资源标识，区分大小写；仅字段动作授权行填写，其余授权行置空。
     */
    private String resourceCode;

    /**
     * 字段标识，区分大小写；仅字段动作授权行填写，其余授权行置空。
     */
    private String fieldCode;

    /**
     * 字段动作类型编码，1 表示查看、2 表示修改；仅字段动作授权行填写，其余授权行置空。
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
