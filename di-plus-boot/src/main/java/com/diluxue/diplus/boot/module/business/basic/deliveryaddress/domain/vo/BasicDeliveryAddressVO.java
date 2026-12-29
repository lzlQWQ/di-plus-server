package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo;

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
 * 送货地址档案授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicDeliveryAddress", purpose = FieldResource.Purpose.OUTPUT, name = "送货地址档案")
public class BasicDeliveryAddressVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 地址编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址编码", editable = true, order = 2)
    private String code;

    /** 地址名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址名称", editable = true, order = 3)
    private String name;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 4)
    private String shortName;

    /** 送货地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货地址", editable = true, order = 5)
    private String address;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 6)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 7)
    private String linkTel;

    /** 传真。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 8)
    private String fax;

    /** 邮编。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮编", editable = true, order = 9)
    private String postalCode;

    /** 工厂送货地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂送货地址", editable = true, order = 10)
    private Boolean factoryDeliveryAddress;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 11)
    private String nameEn;

    /** 英文地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文地址", editable = true, order = 12)
    private String addressEn;

    /** 日文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名称", editable = true, order = 13)
    private String nameJa;

    /** 日文地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文地址", editable = true, order = 14)
    private String addressJa;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 15)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 16)
    private Boolean disabledFlag;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 公司默认送货地址。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认送货地址", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean defaultFlag;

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
    @FieldResource(value = "basicDeliveryAddressCreate", purpose = FieldResource.Purpose.OUTPUT, name = "送货地址档案·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址编码", editable = true, order = 101)
        private Boolean code;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址名称", editable = true, order = 102)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 103)
        private Boolean shortName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货地址", editable = true, order = 104)
        private Boolean address;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 105)
        private Boolean linkName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 106)
        private Boolean linkTel;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 107)
        private Boolean fax;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮编", editable = true, order = 108)
        private Boolean postalCode;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂送货地址", editable = true, order = 109)
        private Boolean factoryDeliveryAddress;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 110)
        private Boolean nameEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文地址", editable = true, order = 111)
        private Boolean addressEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名称", editable = true, order = 112)
        private Boolean nameJa;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文地址", editable = true, order = 113)
        private Boolean addressJa;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 114)
        private Boolean remark;
    }
}
