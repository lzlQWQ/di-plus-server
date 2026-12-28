package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 往来单位供应商档案分页、多语言导出及本页调序共用查询参数。
 *
 * <p>表头筛选与排序白名单显式绑定 {@code partnerSupplier} 资源，先校验实时字段查看权，
 * 再进入静态 XML 条件与排序分支，严禁拼接请求字段名。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = "partnerSupplier",
        value = {
                "code",
                "covenantName:covenantId",
                "voucherSubjectName:voucherSubjectId",
                "currencyName:currencyId",
                "exchangeRate",
                "orderCompanyNames:orderCompanyIds",
                "countryName:countryId",
                "externalCode",
                "name",
                "shortName",
                "supplierType",
                "supplierCategory",
                "sortOrder",
                "nameTw",
                "nameEn",
                "nameVi",
                "nameJa",
                "contactName",
                "contactPhone",
                "address",
                "payee",
                "bankName1",
                "bankAccount1",
                "enterpriseTaxNumber",
                "deliveryType",
                "extendStr1",
                "extendStr2",
                "extendStr3",
                "remark",
                "status",
                "checkState",
                "financeState",
                "filesState",
                "createByName:createBy",
                "updateByName:updateBy",
                "checkByName:checkBy",
                "createTime",
                "updateTime"
        }
)
public class PartnerSupplierQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 关键字，按编码、外部编码、名称、简称、联系人、电话或企业税号模糊检索。 */
    @Schema(description = "关键字")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120, message = "关键字长度不能超过 120 个字符")
    private String keyword;

    /** 左侧供应商分类树节点 ID，筛选时自动包含该节点全部有效下级。 */
    @Schema(description = "分类树节点 ID（含下级）")
    @SerializeAsString
    @Positive(message = "分类 ID 必须为正数")
    private Long categoryId;

    /**
     * 供货类型筛选：1 面料、2 辅料、3 全部。
     *
     * @see PartnerSupplierEnum
     */
    @Schema(description = "供货类型：1面料、2辅料、3全部")
    private Integer supplierType;

    /** 供应商分类字典值筛选，对应字典 {@code partner_supplier_category}。 */
    @Schema(description = "供应商分类字典值")
    @Size(max = 100, message = "供应商分类长度不能超过 100 个字符")
    private String supplierCategory;

    /**
     * 启停状态筛选：0 停用、1 启用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "启停状态：0停用、1启用")
    private Integer status;

    /**
     * 普通审核状态筛选：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "审核状态：0未审核、1已审核")
    private Integer checkState;

    /**
     * 财务审核状态筛选：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "财务审核状态：0未审核、1已审核")
    private Integer financeState;

    /**
     * 附件列表审核状态筛选：0 未审核、1 已审核。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "附件审核状态：0未审核、1已审核")
    private Integer filesState;
}
