package com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 设备组与机台分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "workstationEquipment", name = "设备组与机台", purpose = FieldResource.Purpose.OUTPUT)
public class WorkstationEquipmentVO implements PageDesignService.Row, UserService.AuditRow {

    /** 目录主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 启用状态，采用 {@link WorkstationEquipmentStatus} 的常量名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用状态", editable = true, order = 1)
    private String status;

    /** 所属设备组的真实主键，仅机台记录使用。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属设备组", editable = false, order = 2)
    private Long parentId;

    /** 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 3)
    private String code;

    /** 仅随编码查看权展示，不接受入参。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean autoCode;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 4)
    private String name;

    /** 规格型号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格型号", editable = true, order = 5)
    private String specification;

    /** 工位编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位编号", editable = true, order = 6)
    private String stationNo;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
    private String remark;

    /** 通过本批仍在范围内的父级实时取得，仅所属设备组和名称同时可读才返回。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 31)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 32)
    private LocalDateTime updateTime;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 42)
    private Long updateBy;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 新增填写权与编辑权独立，所属设备组在建档后不可变。
     * @author Codex
     * @since 2026/12/31
     */
    @FieldResource(value = "workstationEquipmentCreate", name = "设备组与机台·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 启用状态，采用 {@link WorkstationEquipmentStatus} 的常量名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用状态", editable = true, order = 101)
        private Boolean status;

        /** 所属设备组的真实主键，仅机台记录使用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属设备组", editable = true, order = 102)
        private Boolean parentId;

        /** 编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 103)
        private Boolean code;

        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 104)
        private Boolean name;

        /** 规格型号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格型号", editable = true, order = 105)
        private Boolean specification;

        /** 工位编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位编号", editable = true, order = 106)
        private Boolean stationNo;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 107)
        private Boolean remark;
    }
}
