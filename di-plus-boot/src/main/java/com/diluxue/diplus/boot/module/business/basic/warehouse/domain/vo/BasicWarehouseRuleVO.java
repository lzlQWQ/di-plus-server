package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 默认仓库规则授权输出。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "basicWarehouseRule", purpose = FieldResource.Purpose.OUTPUT, name = "默认仓库规则")
public class BasicWarehouseRuleVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 规则名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = true, order = 2)
    private String name;

    /** 业务类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 3)
    private String business;

    /** 部门。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 4)
    private Long departmentId;

    /** 部门授权名称。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "departmentId")
    private String departmentName;

    /** 物料分类。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 5)
    private Long categoryId;

    /** 物料分类授权名称。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;

    /** 默认仓库。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认仓库", editable = true, order = 6)
    private Long warehouseId;

    /** 默认仓库授权名称。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 优先级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "优先级", editable = true, order = 7)
    private Integer priority;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 9)
    private Boolean disabledFlag;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;

    /** 新增专用字段授权目录。查询与编辑使用主视图的字段，导入与复制走新增授权。 */
    @FieldResource(value = "basicWarehouseRuleCreate", purpose = FieldResource.Purpose.OUTPUT, name = "默认仓库规则·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = true, order = 101)
        private Boolean name;

        /** 业务类型新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = true, order = 102)
        private Boolean business;

        /** 部门新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 103)
        private Boolean departmentId;

        /** 物料分类新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料分类", editable = true, order = 104)
        private Boolean categoryId;

        /** 默认仓库新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认仓库", editable = true, order = 105)
        private Boolean warehouseId;

        /** 优先级新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "优先级", editable = true, order = 106)
        private Boolean priority;

        /** 备注新增权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 107)
        private Boolean remark;

    }
}
