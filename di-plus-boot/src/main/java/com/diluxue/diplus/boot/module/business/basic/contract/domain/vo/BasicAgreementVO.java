package com.diluxue.diplus.boot.module.business.basic.contract.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 往来框架协议授权输出。 */
@Data
@FieldResource(value = "basicAgreement", name = "往来框架协议", purpose = FieldResource.Purpose.OUTPUT)
public class BasicAgreementVO implements UserService.AuditRow, PageDesignService.Row {
    /** 动态值在业务服务按已授权主键批量读取。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 2)
    private String number;

    /** 协议名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "协议名称", editable = true, order = 3)
    private String name;

    /** 合同主体。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同主体", editable = true, order = 4)
    @SerializeAsString
    private Long partyId;

    /** 合同主体名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "partyId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String partyName;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 5)
    @SerializeAsString
    private Long supplierId;

    /** 供应商名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String supplierName;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 6)
    @SerializeAsString
    private Long factoryId;

    /** 加工厂名称，只在业务列和来源可见时返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String factoryName;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 7)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 8)
    private LocalDate endDate;

    /** 协议条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "协议条款", editable = true, order = 9)
    private String terms;

    /** 已审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审核", editable = false, order = 10)
    private Boolean approved;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
    private String remark;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    @SerializeAsString
    private Long createBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 16)
    @SerializeAsString
    private Long updateBy;

    /** 仅展示有权读取的人员姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    private LocalDateTime updateTime;

    /** 新建与原档编辑分开授权。 */
    @FieldResource(value = "basicAgreementCreate", name = "往来框架协议·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 协议名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "协议名称", editable = true, order = 1)
        private Boolean name;

        /** 合同主体。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同主体", editable = true, order = 2)
        private Boolean partyId;

        /** 供应商。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 3)
        private Boolean supplierId;

        /** 加工厂。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 4)
        private Boolean factoryId;

        /** 生效日期。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 5)
        private Boolean beginDate;

        /** 截止日期。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 6)
        private Boolean endDate;

        /** 协议条款。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "协议条款", editable = true, order = 7)
        private Boolean terms;

        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }
}
