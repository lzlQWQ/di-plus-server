package com.diluxue.diplus.boot.module.business.basic.transport.domain.vo;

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
 * 运输方式档案授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicTransport", purpose = FieldResource.Purpose.OUTPUT, name = "运输方式档案")
public class BasicTransportVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 运输方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 2)
    private String name;

    /** 到货天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到货天数", editable = true, order = 3)
    private Integer arrivalDays;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 5)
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
    @FieldResource(value = "basicTransportCreate", purpose = FieldResource.Purpose.OUTPUT, name = "运输方式档案·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 101)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到货天数", editable = true, order = 102)
        private Boolean arrivalDays;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 103)
        private Boolean remark;
    }
}
