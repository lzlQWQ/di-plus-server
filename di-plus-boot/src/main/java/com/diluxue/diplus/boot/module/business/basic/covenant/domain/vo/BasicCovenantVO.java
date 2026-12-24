package com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo;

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
 * 合同条款档案授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicCovenant", purpose = FieldResource.Purpose.OUTPUT, name = "合同条款档案")
public class BasicCovenantVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 条款名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款名称", editable = true, order = 2)
    private String name;

    /** 适用单据。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用单据", editable = true, order = 3)
    private String covenantType;

    /** 付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 4)
    private String payType;

    /** 默认条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认条款", editable = true, order = 5)
    private Boolean defaultFlag;

    /** 条款正文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款正文", editable = true, order = 6)
    private String covenant;

    /** 繁体正文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体正文", editable = true, order = 7)
    private String covenantTw;

    /** 英文正文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文正文", editable = true, order = 8)
    private String covenantEn;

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

    /** 导入、复制和新建共用的独立授权目录。 */
    @FieldResource(value = "basicCovenantCreate", purpose = FieldResource.Purpose.OUTPUT, name = "合同条款·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款名称", editable = true, order = 101)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用单据", editable = true, order = 102)
        private Boolean covenantType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 103)
        private Boolean payType;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认条款", editable = true, order = 104)
        private Boolean defaultFlag;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条款正文", editable = true, order = 105)
        private Boolean covenant;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体正文", editable = true, order = 106)
        private Boolean covenantTw;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文正文", editable = true, order = 107)
        private Boolean covenantEn;
    }
}
