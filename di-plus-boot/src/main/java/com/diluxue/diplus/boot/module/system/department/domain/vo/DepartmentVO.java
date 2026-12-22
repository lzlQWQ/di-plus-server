package com.diluxue.diplus.boot.module.system.department.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 部门展示视图对象；仅负责人姓名映射员工姓名字段，未匹配或无权查看时省略该键，保留负责人主键关联。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
@FieldResource(value = "systemUser", purpose = FieldResource.Purpose.OUTPUT)
public class DepartmentVO {

    /** 部门主键标识。 */
    @Schema(description = "部门主键ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 部门名称。 */
    @Schema(description = "部门名称")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String departmentName;

    /** 上级部门主键标识。 */
    @Schema(description = "上级部门ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long parentId;

    /** 部门排序号。 */
    @Schema(description = "排序")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer sort;

    /** 部门负责人用户主键，仅用于部门关联，不因姓名不可见而省略。 */
    @Schema(description = "负责人用户ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long managerId;

    /** 部门负责人姓名，映射员工姓名字段，未匹配或无查看权时省略键名。 */
    @Schema(description = "负责人姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "realName")
    private String managerName;

    /** 部门备注说明。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String remark;

    /** 部门创建时间。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 部门更新时间。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime updateTime;
}
