package com.diluxue.diplus.boot.module.business.basic.freight.domain.vo;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.time.LocalDate;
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
 * 分段运价授权输出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicFreight", purpose = FieldResource.Purpose.OUTPUT, name = "分段运价")
public class BasicFreightVO implements UserService.AuditRow, PageDesignService.Row {

    /** 仅原档列表和详情返回当前可见扩展，禁止参与日志及对象比较。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @Schema(hidden = true)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 运价名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运价名称", editable = true, order = 2)
    private String name;

    /** 供应商。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 3)
    private Long supplierId;

    /** 已授权的供应商名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;

    /** 运输方式。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 4)
    private Long transportId;

    /** 已授权的运输方式名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    private String transportName;

    /** 出发地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出发地", editable = true, order = 5)
    private String depart;

    /** 目的地。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的地", editable = true, order = 6)
    private String destination;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 7)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 8)
    private LocalDate endDate;

    /** 起始数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始数量", editable = true, order = 9)
    private Integer minQty;

    /** 截止数量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止数量", editable = true, order = 10)
    private Integer maxQty;

    /** 计价单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价单位", editable = true, order = 11)
    private String unit;

    /** 单价。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 12)
    private BigDecimal price;

    /** 报价采用的币种档案，缺失时不得自动推断。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价币种", editable = true, order = 17)
    private Long currencyId;

    /** 仅回显有来源查看权限的编码与名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    /** 运输天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输天数", editable = true, order = 13)
    private Integer arrivalDays;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
    private String remark;

    /** 已审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审核", editable = false, order = 15)
    private Boolean approvedFlag;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 16)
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
    @FieldResource(value = "basicFreightCreate", purpose = FieldResource.Purpose.OUTPUT, name = "分段运价·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运价名称", editable = true, order = 101)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 102)
        private Boolean supplierId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输方式", editable = true, order = 103)
        private Boolean transportId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出发地", editable = true, order = 104)
        private Boolean depart;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目的地", editable = true, order = 105)
        private Boolean destination;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 106)
        private Boolean beginDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日期", editable = true, order = 107)
        private Boolean endDate;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起始数量", editable = true, order = 108)
        private Boolean minQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止数量", editable = true, order = 109)
        private Boolean maxQty;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计价单位", editable = true, order = 110)
        private Boolean unit;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 111)
        private Boolean price;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运输天数", editable = true, order = 112)
        private Boolean arrivalDays;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 113)
        private Boolean remark;

        /** 新增和导入独立授予报价币种填写权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价币种", editable = true, order = 114)
        private Boolean currencyId;

    }
}
