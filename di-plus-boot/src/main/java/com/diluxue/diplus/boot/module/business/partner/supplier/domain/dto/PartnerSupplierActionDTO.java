package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 供应商专用批量动作与列表行内编辑统一请求参数。
 *
 * <p>服务层每个动作入口按契约严格校验仅允许携带本动作的专属字段，拒收跨动作参数及未知属性：
 * 启停仅收 {@code targets + status}；改备用字段 1 仅收 {@code targets + extendStr1}；
 * 普通审核/财审/附件审核仅收 {@code targets + approved}；本页调序仅收定位、相邻行定位、{@code direction} 与 {@code query}；
 * 行内编辑仅收 {@code rows}。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerSupplierActionDTO {

    /** 单次批量动作允许的最大目标档案条数。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 批量操作目标定位列表（启停、改备用字段1、三类审核使用）。 */
    @Schema(description = "批量操作目标定位列表")
    @Size(max = MAX_BATCH_SIZE, message = "单次批量操作最多 200 条记录")
    @Valid
    private List<@NotNull(message = "目标定位项不能为空") Target> targets;

    /**
     * 目标启停状态（仅 {@code PUT /status} 使用）：0 停用、1 启用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "目标启停状态：0停用、1启用")
    private Integer status;

    /** 备用字段 1 目标值（仅 {@code PUT /extension} 使用，允许传 null 显式清空）。 */
    @Schema(description = "备用字段1目标值")
    @Size(max = 255, message = "备用字段1长度不能超过 255 个字符")
    private String extendStr1;

    /** 标记本次请求是否显式传递了 {@code extendStr1}（区分省略与显式清空）。 */
    @JsonIgnore
    private boolean extendStr1Submitted;

    /** 审核/撤审动作方向（仅三类审核端点使用：{@code true} 审核，{@code false} 撤销审核）。 */
    @Schema(description = "审核动作方向：true审核、false撤销审核")
    private Boolean approved;

    /** 当前调序目标档案主键 ID（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商 ID")
    @SerializeAsString
    @Positive(message = "当前供应商 ID 必须为正数")
    private Long id;

    /** 当前调序目标主表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商主表版本号")
    @PositiveOrZero(message = "当前主表版本号不能小于 0")
    private Integer version;

    /** 当前调序目标扩展表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前调序供应商扩展表版本号")
    @PositiveOrZero(message = "当前扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 相邻调序目标档案主键 ID（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商 ID")
    @SerializeAsString
    @Positive(message = "相邻供应商 ID 必须为正数")
    private Long adjacentId;

    /** 相邻调序目标主表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商主表版本号")
    @PositiveOrZero(message = "相邻主表版本号不能小于 0")
    private Integer adjacentVersion;

    /** 相邻调序目标扩展表版本号（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "相邻调序供应商扩展表版本号")
    @PositiveOrZero(message = "相邻扩展表版本号不能小于 0")
    private Integer adjacentExtensionVersion;

    /**
     * 本页调序方向（仅 {@code PUT /order} 使用：{@code up} 上移 / {@code down} 下移）。
     *
     * @see PartnerSupplierEnum#DIRECTION_UP
     * @see PartnerSupplierEnum#DIRECTION_DOWN
     */
    @Schema(description = "调序方向：up上移、down下移")
    private String direction;

    /** 调序时当前列表查询与分页参数（仅 {@code PUT /order} 使用）。 */
    @Schema(description = "当前列表分页查询条件")
    @Valid
    private PartnerSupplierQueryDTO query;

    /** 列表行内批量编辑变更行（仅 {@code PUT /rows} 使用）。 */
    @Schema(description = "列表行内变更行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = MAX_BATCH_SIZE, message = "单次行内保存最多 200 行")
    @Valid
    private List<@NotNull(message = "行内编辑项不能为空") InlineRow> rows;

    /** 顶层未知属性集合，用于拒绝客户端注入审核人、时间或其他非法参数。 */
    @JsonIgnore
    private final Set<String> unknownFields = new LinkedHashSet<>();

    /**
     * 设置备用字段 1 并记录已显式提交，供快捷修改区分省略与显式清空。
     *
     * <p>执行流程：步骤一 -> 赋值 extendStr1 -> 步骤二 -> 将 extendStr1Submitted 置为 true。</p>
     *
     * @param extendStr1 备用字段 1 值，可为 {@code null}
     */
    public void setExtendStr1(String extendStr1) {
        this.extendStr1 = extendStr1;
        this.extendStr1Submitted = true;
    }

    /**
     * 捕获顶层未声明属性，拦截客户端试图传入审核人、审核时间等非法字段。
     *
     * <p>执行流程：步骤一 -> 键非空时记入顶层未知属性集合。</p>
     *
     * @param name  JSON 属性名
     * @param value JSON 属性值
     */
    @JsonAnySetter
    public void captureUnknownField(String name, Object value) {
        if (name != null) {
            unknownFields.add(name);
        }
    }

    /**
     * 返回顶层未识别属性只读集合。
     *
     * <p>执行流程：步骤一 -> 返回内部未知属性集合的不可变视图。</p>
     *
     * @return 顶层未知属性集合
     */
    public Set<String> unknownFields() {
        return Collections.unmodifiableSet(unknownFields);
    }

    /**
     * 供应商双版本定位项（主表版本 + 扩展表版本）。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    public static class Target {

        /** 供应商档案主键 ID。 */
        @Schema(description = "供应商档案主键 ID")
        @SerializeAsString
        @NotNull(message = "供应商 ID 不能为空")
        @Positive(message = "供应商 ID 必须为正数")
        private Long id;

        /** 主表乐观锁版本号。 */
        @Schema(description = "主表乐观锁版本号")
        @NotNull(message = "主表版本号不能为空")
        @PositiveOrZero(message = "主表版本号不能小于 0")
        private Integer version;

        /** 供应商扩展表乐观锁版本号。 */
        @Schema(description = "扩展表乐观锁版本号")
        @NotNull(message = "扩展表版本号不能为空")
        @PositiveOrZero(message = "扩展表版本号不能小于 0")
        private Integer extensionVersion;
    }

    /**
     * 供应商列表行内编辑单行变更载体，通过显式 setter 追踪实际提交字段并拦截未知键。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @NoArgsConstructor
    public static class InlineRow {

        /** 属性名常量：编码。 */
        public static final String PROP_CODE = "code";

        /** 属性名常量：外部编码。 */
        public static final String PROP_EXTERNAL_CODE = "externalCode";

        /** 属性名常量：名称。 */
        public static final String PROP_NAME = "name";

        /** 属性名常量：简称。 */
        public static final String PROP_SHORT_NAME = "shortName";

        /** 属性名常量：供货类型。 */
        public static final String PROP_SUPPLIER_TYPE = "supplierType";

        /** 属性名常量：供应商分类字典值。 */
        public static final String PROP_SUPPLIER_CATEGORY = "supplierCategory";

        /** 属性名常量：排序号。 */
        public static final String PROP_SORT_ORDER = "sortOrder";

        /** 属性名常量：繁体中文名。 */
        public static final String PROP_NAME_TW = "nameTw";

        /** 属性名常量：英文名。 */
        public static final String PROP_NAME_EN = "nameEn";

        /** 属性名常量：越南语名。 */
        public static final String PROP_NAME_VI = "nameVi";

        /** 属性名常量：日文名。 */
        public static final String PROP_NAME_JA = "nameJa";

        /** 属性名常量：主联系人姓名。 */
        public static final String PROP_CONTACT_NAME = "contactName";

        /** 属性名常量：主联系人电话。 */
        public static final String PROP_CONTACT_PHONE = "contactPhone";

        /** 属性名常量：联系地址。 */
        public static final String PROP_ADDRESS = "address";

        /** 属性名常量：收款人。 */
        public static final String PROP_PAYEE = "payee";

        /** 属性名常量：开户银行。 */
        public static final String PROP_BANK_NAME_1 = "bankName1";

        /** 属性名常量：银行账号一。 */
        public static final String PROP_BANK_ACCOUNT_1 = "bankAccount1";

        /** 属性名常量：银行账号二。 */
        public static final String PROP_BANK_ACCOUNT_2 = "bankAccount2";

        /** 属性名常量：企业税号。 */
        public static final String PROP_ENTERPRISE_TAX_NUMBER = "enterpriseTaxNumber";

        /** 属性名常量：交货方式。 */
        public static final String PROP_DELIVERY_TYPE = "deliveryType";

        /** 属性名常量：税率。 */
        public static final String PROP_TAX_RATE = "taxRate";

        /** 属性名常量：票点。 */
        public static final String PROP_INVOICE_TAX = "invoiceTax";

        /** 属性名常量：备用字段 1。 */
        public static final String PROP_EXTEND_STR1 = "extendStr1";

        /** 属性名常量：备用字段 2。 */
        public static final String PROP_EXTEND_STR2 = "extendStr2";

        /** 属性名常量：备用字段 3。 */
        public static final String PROP_EXTEND_STR3 = "extendStr3";

        /** 属性名常量：备注。 */
        public static final String PROP_REMARK = "remark";

        /** 行内编辑可安全忽略的同资源只读展示属性白名单。 */
        private static final Set<String> IGNORED_READONLY_FIELDS = Set.of(
                "archiveType", "erpId", "erpSubsidiaryId", "sourceTenantId", "sourceId",
                "status", "checkState", "checkBy", "checkByName", "checkTime",
                "financeState", "financeName", "financeTime",
                "filesState", "filesName", "filesTime",
                "createBy", "createByName", "createTime", "updateBy", "updateByName", "updateTime"
        );

        /** 供应商档案主键 ID。 */
        @SerializeAsString
        @NotNull(message = "供应商 ID 不能为空")
        @Positive(message = "供应商 ID 必须为正数")
        private Long id;

        /** 主表乐观锁版本号。 */
        @NotNull(message = "主表版本号不能为空")
        @PositiveOrZero(message = "主表版本号不能小于 0")
        private Integer version;

        /** 扩展表乐观锁版本号。 */
        @NotNull(message = "扩展表版本号不能为空")
        @PositiveOrZero(message = "扩展表版本号不能小于 0")
        private Integer extensionVersion;

        /** 供应商编码。 */
        private String code;

        /** 外部编码。 */
        private String externalCode;

        /** 供应商名称。 */
        private String name;

        /** 供应商简称。 */
        private String shortName;

        /** 供货类型：1 面料、2 辅料、3 全部。 */
        private Integer supplierType;

        /** 供应商分类字典值。 */
        private String supplierCategory;

        /** 排序号。 */
        private Integer sortOrder;

        /** 繁体中文名。 */
        private String nameTw;

        /** 英文名。 */
        private String nameEn;

        /** 越南语名。 */
        private String nameVi;

        /** 日文名。 */
        private String nameJa;

        /** 主联系人姓名。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String contactName;

        /** 主联系人电话。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String contactPhone;

        /** 联系地址。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String address;

        /** 档案收款人。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String payee;

        /** 开户银行。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankName1;

        /** 银行账号一。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankAccount1;

        /** 银行账号二。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankAccount2;

        /** 企业税号。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String enterpriseTaxNumber;

        /** 交货方式。 */
        private String deliveryType;

        /** 税率百分数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal taxRate;

        /** 票点百分数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal invoiceTax;

        /** 备用字段 1。 */
        private String extendStr1;

        /** 备用字段 2。 */
        private String extendStr2;

        /** 备用字段 3。 */
        private String extendStr3;

        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark;

        /** 本行实际到达的可写属性名集合。 */
        @JsonIgnore
        private final Set<String> submittedFields = new LinkedHashSet<>();

        /** 本行中未识别的非法属性名集合。 */
        @JsonIgnore
        private final Set<String> unknownFields = new LinkedHashSet<>();

        /**
         * 捕获行内未声明属性：只读展示字段忽略，未知键记入集合待服务层返回 30001。
         *
         * <p>执行流程：步骤一 -> 命中只读展示白名单则跳过 -> 步骤二 -> 否则记入 unknownFields。</p>
         *
         * @param name  JSON 属性名
         * @param value JSON 属性值
         */
        @JsonAnySetter
        public void captureOtherProperty(String name, Object value) {
            if (name == null || IGNORED_READONLY_FIELDS.contains(name)) {
                return;
            }
            unknownFields.add(name);
        }

        /** 设置供应商 ID。 */
        public void setId(Long id) {
            this.id = id;
        }

        /** 设置主表版本号。 */
        public void setVersion(Integer version) {
            this.version = version;
        }

        /** 设置扩展表版本号。 */
        public void setExtensionVersion(Integer extensionVersion) {
            this.extensionVersion = extensionVersion;
        }

        /** 设置编码并标记已提交。 */
        public void setCode(String code) {
            this.code = code;
            this.submittedFields.add(PROP_CODE);
        }

        /** 设置外部编码并标记已提交。 */
        public void setExternalCode(String externalCode) {
            this.externalCode = externalCode;
            this.submittedFields.add(PROP_EXTERNAL_CODE);
        }

        /** 设置名称并标记已提交。 */
        public void setName(String name) {
            this.name = name;
            this.submittedFields.add(PROP_NAME);
        }

        /** 设置简称并标记已提交。 */
        public void setShortName(String shortName) {
            this.shortName = shortName;
            this.submittedFields.add(PROP_SHORT_NAME);
        }

        /** 设置供货类型并标记已提交。 */
        public void setSupplierType(Integer supplierType) {
            this.supplierType = supplierType;
            this.submittedFields.add(PROP_SUPPLIER_TYPE);
        }

        /** 设置供应商分类并标记已提交。 */
        public void setSupplierCategory(String supplierCategory) {
            this.supplierCategory = supplierCategory;
            this.submittedFields.add(PROP_SUPPLIER_CATEGORY);
        }

        /** 设置排序号并标记已提交。 */
        public void setSortOrder(Integer sortOrder) {
            this.sortOrder = sortOrder;
            this.submittedFields.add(PROP_SORT_ORDER);
        }

        /** 设置繁体中文名并标记已提交。 */
        public void setNameTw(String nameTw) {
            this.nameTw = nameTw;
            this.submittedFields.add(PROP_NAME_TW);
        }

        /** 设置英文名并标记已提交。 */
        public void setNameEn(String nameEn) {
            this.nameEn = nameEn;
            this.submittedFields.add(PROP_NAME_EN);
        }

        /** 设置越南语名并标记已提交。 */
        public void setNameVi(String nameVi) {
            this.nameVi = nameVi;
            this.submittedFields.add(PROP_NAME_VI);
        }

        /** 设置日文名并标记已提交。 */
        public void setNameJa(String nameJa) {
            this.nameJa = nameJa;
            this.submittedFields.add(PROP_NAME_JA);
        }

        /** 设置联系人并标记已提交。 */
        public void setContactName(String contactName) {
            this.contactName = contactName;
            this.submittedFields.add(PROP_CONTACT_NAME);
        }

        /** 设置联系电话并标记已提交。 */
        public void setContactPhone(String contactPhone) {
            this.contactPhone = contactPhone;
            this.submittedFields.add(PROP_CONTACT_PHONE);
        }

        /** 设置联系地址并标记已提交。 */
        public void setAddress(String address) {
            this.address = address;
            this.submittedFields.add(PROP_ADDRESS);
        }

        /** 设置收款人并标记已提交。 */
        public void setPayee(String payee) {
            this.payee = payee;
            this.submittedFields.add(PROP_PAYEE);
        }

        /** 设置开户银行并标记已提交。 */
        public void setBankName1(String bankName1) {
            this.bankName1 = bankName1;
            this.submittedFields.add(PROP_BANK_NAME_1);
        }

        /** 设置银行账号一并标记已提交。 */
        public void setBankAccount1(String bankAccount1) {
            this.bankAccount1 = bankAccount1;
            this.submittedFields.add(PROP_BANK_ACCOUNT_1);
        }

        /** 设置银行账号二并标记已提交。 */
        public void setBankAccount2(String bankAccount2) {
            this.bankAccount2 = bankAccount2;
            this.submittedFields.add(PROP_BANK_ACCOUNT_2);
        }

        /** 设置企业税号并标记已提交。 */
        public void setEnterpriseTaxNumber(String enterpriseTaxNumber) {
            this.enterpriseTaxNumber = enterpriseTaxNumber;
            this.submittedFields.add(PROP_ENTERPRISE_TAX_NUMBER);
        }

        /** 设置交货方式并标记已提交。 */
        public void setDeliveryType(String deliveryType) {
            this.deliveryType = deliveryType;
            this.submittedFields.add(PROP_DELIVERY_TYPE);
        }

        /** 设置税率并标记已提交。 */
        public void setTaxRate(BigDecimal taxRate) {
            this.taxRate = taxRate;
            this.submittedFields.add(PROP_TAX_RATE);
        }

        /** 设置票点并标记已提交。 */
        public void setInvoiceTax(BigDecimal invoiceTax) {
            this.invoiceTax = invoiceTax;
            this.submittedFields.add(PROP_INVOICE_TAX);
        }

        /** 设置备用字段 1 并标记已提交。 */
        public void setExtendStr1(String extendStr1) {
            this.extendStr1 = extendStr1;
            this.submittedFields.add(PROP_EXTEND_STR1);
        }

        /** 设置备用字段 2 并标记已提交。 */
        public void setExtendStr2(String extendStr2) {
            this.extendStr2 = extendStr2;
            this.submittedFields.add(PROP_EXTEND_STR2);
        }

        /** 设置备用字段 3 并标记已提交。 */
        public void setExtendStr3(String extendStr3) {
            this.extendStr3 = extendStr3;
            this.submittedFields.add(PROP_EXTEND_STR3);
        }

        /** 设置备注并标记已提交。 */
        public void setRemark(String remark) {
            this.remark = remark;
            this.submittedFields.add(PROP_REMARK);
        }

        /**
         * 判断指定属性是否在本行中显式提交。
         *
         * <p>执行流程：步骤一 -> 检查 submittedFields 集合是否包含目标属性名。</p>
         *
         * @param property 属性名常量
         * @return 已提交返回 {@code true}
         */
        public boolean hasSubmitted(String property) {
            return property != null && submittedFields.contains(property);
        }

        /**
         * 返回本行未识别属性只读集合。
         *
         * <p>执行流程：步骤一 -> 返回内部未知属性集合不可变视图。</p>
         *
         * @return 未知属性集合
         */
        public Set<String> unknownFields() {
            return Collections.unmodifiableSet(unknownFields);
        }
    }
}
