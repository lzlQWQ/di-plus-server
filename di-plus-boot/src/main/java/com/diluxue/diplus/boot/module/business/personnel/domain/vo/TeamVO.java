package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 生产班组授权视图。 */
@Data
@FieldResource(value = "personnelTeam", purpose = FieldResource.Purpose.OUTPUT, name = "生产班组")
public class TeamVO implements UserService.AuditRow, PageDesignService.Row {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 班组编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组编码", editable = true, order = 1)
    private String code;

    /** 班组名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组名称", editable = true, order = 2)
    private String name;

    /** 标准人数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准人数", editable = true, order = 3)
    private Integer people;

    /** 标准日工时。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准日工时", editable = true, order = 4)
    private BigDecimal hours;

    /** 擅长部位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "擅长部位", editable = true, order = 5)
    private String specialty;

    /** 生产班组。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产班组", editable = true, order = 6)
    private Boolean production;

    /** 委外班组。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委外班组", editable = true, order = 7)
    private Boolean outsourced;

    /** 参与排程。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参与排程", editable = true, order = 8)
    private Boolean scheduled;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 9)
    private Boolean disabled;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 12)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 13)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 14)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 15)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 页面扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 当前授权下可见的变更时间和操作摘要。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更记录", editable = false, order = 99)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> history;

    /** 新增填写与修改现有档案独立授权。 */
    @FieldResource(value = "personnelTeamCreate", name = "生产班组新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 新增时填写班组编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组编码", editable = true, order = 1)
        private String code;
        /** 新增时填写班组名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "班组名称", editable = true, order = 2)
        private String name;
        /** 新增时填写标准人数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准人数", editable = true, order = 3)
        private Integer people;
        /** 新增时填写标准日工时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准日工时", editable = true, order = 4)
        private BigDecimal hours;
        /** 新增时填写擅长部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "擅长部位", editable = true, order = 5)
        private String specialty;
        /** 新增时填写生产班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产班组", editable = true, order = 6)
        private Boolean production;
        /** 新增时填写委外班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委外班组", editable = true, order = 7)
        private Boolean outsourced;
        /** 新增时填写参与排程。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "参与排程", editable = true, order = 8)
        private Boolean scheduled;
        /** 新增时填写停用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 9)
        private Boolean disabled;
        /** 新增时填写备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private String remark;
    }
}
