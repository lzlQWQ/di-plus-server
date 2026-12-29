package com.diluxue.diplus.boot.module.business.partner.account.domain.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 往来单位收款账户批量新增请求参数，单行新增同样以 {@code rows} 单元素数组提交。
 *
 * <p>顶层仅接收父档定位与版本号及明细列表，禁止传递档案身份；嵌套行不依赖顶层
 * {@code FieldRequestAdvice} 过滤，而是通过显式 JSON setter 记录实际到达的属性并在服务层逐项核验字段权限。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerAccount", purpose = FieldResource.Purpose.CREATE)
public class PartnerAccountAddDTO {

    /** 单次批量提交允许的最大收款账户明细行数。 */
    public static final int MAX_BATCH_ROWS = 200;

    /** 所属往来单位档案主键 ID。 */
    @Schema(description = "所属档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属档案主键 ID 不能为空")
    @Positive(message = "所属档案主键 ID 必须为正数")
    private Long archiveId;

    /** 所属档案主表乐观锁版本号。 */
    @Schema(description = "所属档案主表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "所属档案版本号不能为空")
    @PositiveOrZero(message = "所属档案版本号不能小于零")
    private Integer version;

    /** 所属档案身份扩展表乐观锁版本号，用于锁定本侧扩展并防并发冲突。 */
    @Schema(description = "所属档案扩展表版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "档案扩展版本号不能为空")
    @PositiveOrZero(message = "所属档案扩展表版本号不能小于零")
    private Integer extensionVersion;

    /** 待新增的收款账户明细行列表，单行新增时包含 1 条元素。 */
    @Schema(description = "待新增收款账户明细行列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(message = "收款账户明细不能为空")
    @Size(max = MAX_BATCH_ROWS, message = "单次最多提交 200 条收款账户")
    @Valid
    private List<@NotNull(message = "收款账户明细项不能为空") Row> rows;

    /**
     * 收款账户单行可写明细结构，记录本次请求实际到达的可写属性及未识别属性。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @NoArgsConstructor
    public static class Row {

        /** 属性名常量：收款方名称。 */
        public static final String PROP_PAYEE = "payee";

        /** 属性名常量：所选银行目录 ID。 */
        public static final String PROP_BANK_ID = "bankId";

        /** 属性名常量：开户银行名称。 */
        public static final String PROP_BANK_NAME = "bankName";

        /** 属性名常量：银行代码。 */
        public static final String PROP_BANK_CODE = "bankCode";

        /** 属性名常量：开户行行号。 */
        public static final String PROP_BANK_NUMBER = "bankNumber";

        /** 属性名常量：银行账号。 */
        public static final String PROP_BANK_ACCOUNT = "bankAccount";

        /** 属性名常量：账户性质。 */
        public static final String PROP_ACCOUNT_TYPE = "accountType";

        /** 属性名常量：账户状态。 */
        public static final String PROP_STATUS = "status";

        /** 属性名常量：纳税人识别号。 */
        public static final String PROP_TAXPAYER_NUMBER = "taxpayerNumber";

        /** 属性名常量：开票地址。 */
        public static final String PROP_ADDRESS = "address";

        /** 属性名常量：开票电话。 */
        public static final String PROP_PHONE = "phone";

        /** 属性名常量：银行国际交易代码。 */
        public static final String PROP_SWIFT_CODE = "swiftCode";

        /** 属性名常量：备注。 */
        public static final String PROP_REMARK = "remark";

        /** 同资源已识别但禁止普通写入的系统只读展示属性集合，出现时按只读规则跳过忽略。 */
        private static final Set<String> IGNORED_READONLY_FIELDS = Set.of(
                "archiveId",
                "erpId",
                "sourceTenantId",
                "sourceId",
                "externalSync",
                "createBy",
                "createTime",
                "updateBy",
                "updateTime"
        );

        /** 收款方名称（户名）。 */
        @Schema(description = "收款方名称")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String payee;

        /** 所选银行目录 ID（可选，传入时按目录读取登记值）。 */
        @Schema(description = "所选银行目录 ID")
        @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long bankId;

        /** 开户银行名称。 */
        @Schema(description = "开户银行")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankName;

        /** 银行代码，按文本保留前导零。 */
        @Schema(description = "银行代码")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankCode;

        /** 开户行行号，按文本保留前导零。 */
        @Schema(description = "开户行行号")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankNumber;

        /** 银行账号（服务端去除空白与连字符后校验非空与长度）。 */
        @Schema(description = "银行账号")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankAccount;

        /**
         * 账户性质，1 表示私账，2 表示公账。
         *
         * @see PartnerAccountEnum
         */
        @Schema(description = "账户性质：1私账、2公账")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer accountType;

        /**
         * 账户状态，0 表示停用，1 表示启用；新建缺省为 0，直接设为 1 须具备启用操作权与状态字段修改权。
         *
         * @see PartnerAccountEnum#STATUS_DISABLED
         * @see PartnerAccountEnum#STATUS_ENABLED
         */
        @Schema(description = "账户状态：0停用、1启用")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Integer status;

        /** 纳税人识别号。 */
        @Schema(description = "纳税人识别号")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String taxpayerNumber;

        /** 开票地址。 */
        @Schema(description = "开票地址")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String address;

        /** 开票电话。 */
        @Schema(description = "开票电话")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String phone;

        /** 银行国际交易代码。 */
        @Schema(description = "银行国际交易代码")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String swiftCode;

        /** 收款银行。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 160, message = "请检查收款银行")
        private String receivingBank;

        /** 记录receivingBank显式提交 -> 区分未提交和主动清空。 */
        public void setReceivingBank(String receivingBank) {
            this.receivingBank = receivingBank;
            // 仅请求中出现的属性参与合并。
            this.submittedFields.add("receivingBank");
        }

        /** 票种。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 16, message = "请检查票种")
        private String invoiceType;

        /** 记录invoiceType显式提交 -> 区分未提交和主动清空。 */
        public void setInvoiceType(String invoiceType) {
            this.invoiceType = invoiceType;
            // 仅请求中出现的属性参与合并。
            this.submittedFields.add("invoiceType");
        }

        /** 票面税率（%）。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @DecimalMin(value = "0")
        @DecimalMax(value = "100")
        @Digits(integer = 3, fraction = 4)
        private BigDecimal invoiceTaxRate;

        /** 记录invoiceTaxRate显式提交 -> 区分未提交和主动清空。 */
        public void setInvoiceTaxRate(BigDecimal invoiceTaxRate) {
            this.invoiceTaxRate = invoiceTaxRate;
            // 仅请求中出现的属性参与合并。
            this.submittedFields.add("invoiceTaxRate");
        }

        /** 实收税点（%）。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @DecimalMin(value = "0")
        @DecimalMax(value = "100")
        @Digits(integer = 3, fraction = 4)
        private BigDecimal actualTaxRate;

        /** 记录actualTaxRate显式提交 -> 区分未提交和主动清空。 */
        public void setActualTaxRate(BigDecimal actualTaxRate) {
            this.actualTaxRate = actualTaxRate;
            // 仅请求中出现的属性参与合并。
            this.submittedFields.add("actualTaxRate");
        }

        /** 备注。 */
        @Schema(description = "备注")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark;

        /** 记录本次反序列化或赋值触达的可写业务属性名集合，用于区分省略与显式清空。 */
        @JsonIgnore
        private final Set<String> submittedFields = new LinkedHashSet<>();

        /** 记录本次反序列化中出现的未识别 JSON 属性名集合，服务层据此返回 30001 参数错误。 */
        @JsonIgnore
        private final Set<String> unknownFields = new LinkedHashSet<>();

        /**
         * 捕获当前嵌套行中未映射到可写属性的 JSON 键：同资源只读展示键直接忽略，未知键登记以拦截非法入参。
         *
         * <p>执行流程：步骤一 -> 键名为空时直接返回 ->
         * 步骤二 -> 命中同资源系统只读属性白名单时跳过，否则登记到未知属性集。</p>
         *
         * @param name  JSON 属性名
         * @param value JSON 属性值
         */
        @JsonAnySetter
        public void captureOtherProperty(String name, Object value) {
            if (name == null || IGNORED_READONLY_FIELDS.contains(name)) {
                return;
            }
            // 记录未识别属性名，待服务层统一返回 30001 拒绝请求
            unknownFields.add(name);
        }

        /**
         * 设置收款方名称并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入收款方名称 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param payee 收款方名称
         */
        public void setPayee(String payee) {
            this.payee = payee;
            this.submittedFields.add(PROP_PAYEE);
        }

        /**
         * 设置所选银行目录 ID 并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入银行目录 ID -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param bankId 银行目录 ID，可为 {@code null}
         */
        public void setBankId(Long bankId) {
            this.bankId = bankId;
            this.submittedFields.add(PROP_BANK_ID);
        }

        /**
         * 设置开户银行名称并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入开户银行名称 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param bankName 开户银行名称
         */
        public void setBankName(String bankName) {
            this.bankName = bankName;
            this.submittedFields.add(PROP_BANK_NAME);
        }

        /**
         * 设置银行代码并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入银行代码 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param bankCode 银行代码，可为 {@code null}
         */
        public void setBankCode(String bankCode) {
            this.bankCode = bankCode;
            this.submittedFields.add(PROP_BANK_CODE);
        }

        /**
         * 设置开户行行号并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入开户行行号 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param bankNumber 开户行行号，可为 {@code null}
         */
        public void setBankNumber(String bankNumber) {
            this.bankNumber = bankNumber;
            this.submittedFields.add(PROP_BANK_NUMBER);
        }

        /**
         * 设置银行账号并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入银行账号 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param bankAccount 银行账号
         */
        public void setBankAccount(String bankAccount) {
            this.bankAccount = bankAccount;
            this.submittedFields.add(PROP_BANK_ACCOUNT);
        }

        /**
         * 设置账户性质并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入账户性质编码 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param accountType 账户性质编码（1 私账、2 公账）
         */
        public void setAccountType(Integer accountType) {
            this.accountType = accountType;
            this.submittedFields.add(PROP_ACCOUNT_TYPE);
        }

        /**
         * 设置账户状态并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入账户状态编码 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param status 账户状态编码（0 停用、1 启用）
         */
        public void setStatus(Integer status) {
            this.status = status;
            this.submittedFields.add(PROP_STATUS);
        }

        /**
         * 设置纳税人识别号并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入纳税人识别号 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param taxpayerNumber 纳税人识别号，可为 {@code null}
         */
        public void setTaxpayerNumber(String taxpayerNumber) {
            this.taxpayerNumber = taxpayerNumber;
            this.submittedFields.add(PROP_TAXPAYER_NUMBER);
        }

        /**
         * 设置开票地址并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入开票地址 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param address 开票地址，可为 {@code null}
         */
        public void setAddress(String address) {
            this.address = address;
            this.submittedFields.add(PROP_ADDRESS);
        }

        /**
         * 设置开票电话并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入开票电话 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param phone 开票电话，可为 {@code null}
         */
        public void setPhone(String phone) {
            this.phone = phone;
            this.submittedFields.add(PROP_PHONE);
        }

        /**
         * 设置银行国际交易代码并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入国际交易代码 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param swiftCode 银行国际交易代码，可为 {@code null}
         */
        public void setSwiftCode(String swiftCode) {
            this.swiftCode = swiftCode;
            this.submittedFields.add(PROP_SWIFT_CODE);
        }

        /**
         * 设置备注并记录该属性已提交。
         *
         * <p>执行流程：步骤一 -> 写入备注 -> 步骤二 -> 登记属性已提交。</p>
         *
         * @param remark 备注，可为 {@code null}
         */
        public void setRemark(String remark) {
            this.remark = remark;
            this.submittedFields.add(PROP_REMARK);
        }

        /**
         * 判断指定业务属性在本次提交行中是否实际出现。
         *
         * <p>执行流程：步骤一 -> 查询已提交属性集是否包含目标属性名并返回结果。</p>
         *
         * @param property 属性名常量
         * @return 实际提交返回 {@code true}
         */
        public boolean hasSubmitted(String property) {
            return property != null && submittedFields.contains(property);
        }

        /**
         * 返回本次提交行触达的全部可写业务属性只读集合。
         *
         * <p>执行流程：步骤一 -> 返回内部已提交集合的不可变视图。</p>
         *
         * @return 只读已提交属性集合
         */
        public Set<String> submittedFields() {
            return Collections.unmodifiableSet(submittedFields);
        }

        /**
         * 返回本次提交行捕获到的全部未知 JSON 属性名只读集合。
         *
         * <p>执行流程：步骤一 -> 返回内部未知属性集合的不可变视图。</p>
         *
         * @return 只读未知属性名集合
         */
        public Set<String> unknownFields() {
            return Collections.unmodifiableSet(unknownFields);
        }
    }
}
