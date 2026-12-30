package com.diluxue.diplus.boot.module.business.customer.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户档案分页、跨页导出及上下移定位共用查询参数。
 *
 * <p>表头筛选与表头排序通过 {@link PageParam.Headers} 登记静态白名单并联动字段查看权限校验，
 * 严禁由客户端字段名直接拼接 SQL。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = CustomerStatusEnum.RESOURCE_CUSTOMER,
        value = {
                "code",
                "name",
                "historicalName",
                "shortName",
                "nameEn",
                "nameTw",
                "nameVi",
                "nameJa",
                "sortOrder",
                "isParentCompany",
                "parentCompanyName:parentCompanyId",
                "countryName:countryId",
                "defaultCurrencyName:defaultCurrencyId",
                "warehouseName:warehouseId",
                "voucherSubjectName:voucherSubjectId",
                "delayDays",
                "salesmanDepartmentName:salesmanDepartmentId",
                "teamDepartmentName:teamDepartmentId",
                "creditLimit",
                "customerGrade",
                "payType",
                "contactName",
                "contactPhone",
                "email",
                "address",
                "englishAddress",
                "deliveryAddress",
                "taxRate",
                "customerType",
                "freightPaymentType",
                "receiveType",
                "priceType",
                "tradeMode",
                "deliveryType",
                "priceTier",
                "quantityTier",
                "entCustomerCode",
                "taxNumber",
                "taxpayerIdNo",
                "invoiceName",
                "remark",
                "isFactoryGenCustomer",
                "status",
                "checkState",
                "checkByName:checkBy",
                "checkTime",
                "financeState",
                "financeName:financeBy",
                "financeTime",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class CustomerArchiveQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 综合模糊搜索词（匹配客户编码、客户名称、客户简称）。 */
    @Schema(description = "关键字")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "关键字最多 200 字符")
    private String keyword;

    /** 客户编码模糊筛选。 */
    @Schema(description = "客户编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 255, message = "客户编码筛选最多 255 字符")
    private String code;

    /** 客户名称或简称模糊筛选。 */
    @Schema(description = "客户名称/简称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "客户名称筛选最多 160 字符")
    private String name;

    /** 联系人模糊筛选。 */
    @Schema(description = "联系人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "联系人筛选最多 100 字符")
    private String contactName;

    /** 联系电话模糊筛选。 */
    @Schema(description = "联系电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "联系电话筛选最多 64 字符")
    private String contactPhone;

    /** 联系地址模糊筛选。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "联系地址筛选最多 200 字符")
    private String address;

    /** 业务员用户 ID 精确筛选。 */
    @Schema(description = "业务员用户 ID")
    @SerializeAsString
    @Positive(message = "业务员用户 ID 必须为正数")
    private Long salesmanUserId;

    /** 客户等级精确筛选。 */
    @Schema(description = "客户等级")
    @Size(max = 100, message = "客户等级最多 100 字符")
    private String customerGrade;

    /**
     * 启停状态筛选（0 停用、1 启用）。
     *
     * @see CustomerStatusEnum
     */
    @Schema(description = "启停状态：0停用、1启用")
    @Min(value = 0, message = "启停状态取值不合法")
    @Max(value = 1, message = "启停状态取值不合法")
    private Integer status;

    /**
     * 业务审核状态筛选（0 未审、1 已审）。
     *
     * @see CustomerAuditStateEnum
     */
    @Schema(description = "业务审核状态：0未审、1已审")
    @Min(value = 0, message = "业务审核状态取值不合法")
    @Max(value = 1, message = "业务审核状态取值不合法")
    private Integer checkState;

    /**
     * 财务审核状态筛选（0 未财审、1 已财审）。
     *
     * @see CustomerAuditStateEnum
     */
    @Schema(description = "财务审核状态：0未财审、1已财审")
    @Min(value = 0, message = "财务审核状态取值不合法")
    @Max(value = 1, message = "财务审核状态取值不合法")
    private Integer financeState;

    /**
     * 组合审核阶段筛选（0 未审核、1 已业务审核未财审、2 已财务审核）。
     *
     * @see CustomerAuditStateEnum#FILTER_UNCHECKED
     * @see CustomerAuditStateEnum#FILTER_CHECKED_ONLY
     * @see CustomerAuditStateEnum#FILTER_FINANCE_CHECKED
     */
    @Schema(description = "审核阶段筛选：0未审核、1已业务审核、2已财务审核")
    @Min(value = 0, message = "审核阶段取值不合法")
    @Max(value = 2, message = "审核阶段取值不合法")
    private Integer auditState;
}
