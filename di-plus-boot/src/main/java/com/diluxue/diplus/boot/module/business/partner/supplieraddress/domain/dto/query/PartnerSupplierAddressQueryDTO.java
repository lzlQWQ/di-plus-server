package com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 供应商地址档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "partnerSupplierAddress", value = {"id:", "name", "linkAddress", "linkName", "linkTel", "email", "faxNumber", "otherAddress", "placeOrigin", "purchasePeriod", "deliveryType", "payType", "invoiceType", "taxRate", "exchangeRate", "standardMoney", "payee", "bankName", "bankAccount", "bankAccountTwo", "alipayAccount", "creditCode", "enterpriseTaxNumber", "voucherSubjectName", "covenantName", "remark", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class PartnerSupplierAddressQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /** 按供应商筛选。 */
    @SerializeAsString
    private Long supplierId;

    /** 按国家地区筛选。 */
    @SerializeAsString
    private Long countryId;

    /** 按币种筛选。 */
    @SerializeAsString
    private Long currencyId;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<PartnerSupplierAddressEntity> toWrapper() {
        return toWrapper(false, false);
    }

    /**
     * 对有来源权限的用户按关联标签检索，其他用户仍可按历史文字检索。
     * @param subjectVisible 允许查阅科目编码和名称
     * @param covenantVisible 允许查阅条款类型及名称
     * @return 只使用固定表达式和绑定参数的查询
     */
    public LambdaQueryWrapper<PartnerSupplierAddressEntity> toWrapper(boolean subjectVisible, boolean covenantVisible) {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("partnerSupplierAddress", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<PartnerSupplierAddressEntity> wrapper = Wrappers.lambdaQuery(PartnerSupplierAddressEntity.class)
                .eq(disabledFlag != null, PartnerSupplierAddressEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        wrapper.eq(supplierId != null, PartnerSupplierAddressEntity::getSupplierId, supplierId);
        wrapper.eq(countryId != null, PartnerSupplierAddressEntity::getCountryId, countryId);
        wrapper.eq(currencyId != null, PartnerSupplierAddressEntity::getCurrencyId, currencyId);
        var columns = Map.<String, SFunction<PartnerSupplierAddressEntity, ?>>ofEntries(
                Map.entry("id", PartnerSupplierAddressEntity::getId),
                Map.entry("name", PartnerSupplierAddressEntity::getName),
                Map.entry("linkAddress", PartnerSupplierAddressEntity::getLinkAddress),
                Map.entry("linkName", PartnerSupplierAddressEntity::getLinkName),
                Map.entry("linkTel", PartnerSupplierAddressEntity::getLinkTel),
                Map.entry("email", PartnerSupplierAddressEntity::getEmail),
                Map.entry("faxNumber", PartnerSupplierAddressEntity::getFaxNumber),
                Map.entry("otherAddress", PartnerSupplierAddressEntity::getOtherAddress),
                Map.entry("placeOrigin", PartnerSupplierAddressEntity::getPlaceOrigin),
                Map.entry("purchasePeriod", PartnerSupplierAddressEntity::getPurchasePeriod),
                Map.entry("deliveryType", PartnerSupplierAddressEntity::getDeliveryType),
                Map.entry("payType", PartnerSupplierAddressEntity::getPayType),
                Map.entry("invoiceType", PartnerSupplierAddressEntity::getInvoiceType),
                Map.entry("taxRate", PartnerSupplierAddressEntity::getTaxRate),
                Map.entry("exchangeRate", PartnerSupplierAddressEntity::getExchangeRate),
                Map.entry("standardMoney", PartnerSupplierAddressEntity::getStandardMoney),
                Map.entry("payee", PartnerSupplierAddressEntity::getPayee),
                Map.entry("bankName", PartnerSupplierAddressEntity::getBankName),
                Map.entry("bankAccount", PartnerSupplierAddressEntity::getBankAccount),
                Map.entry("bankAccountTwo", PartnerSupplierAddressEntity::getBankAccountTwo),
                Map.entry("alipayAccount", PartnerSupplierAddressEntity::getAlipayAccount),
                Map.entry("creditCode", PartnerSupplierAddressEntity::getCreditCode),
                Map.entry("enterpriseTaxNumber", PartnerSupplierAddressEntity::getEnterpriseTaxNumber),
                Map.entry("voucherSubjectName", PartnerSupplierAddressEntity::getVoucherSubjectName),
                Map.entry("covenantName", PartnerSupplierAddressEntity::getCovenantName),
                Map.entry("remark", PartnerSupplierAddressEntity::getRemark),
                Map.entry("disabledFlag", PartnerSupplierAddressEntity::getDisabledFlag),
                Map.entry("createTime", PartnerSupplierAddressEntity::getCreateTime),
                Map.entry("updateTime", PartnerSupplierAddressEntity::getUpdateTime));
        // 未授权时只允许搜索真实的历史手填文字，不可用结果数量、排序推测被隐藏的关联。
        // 旧值为 utf8mb4_0900_as_cs，科目表跟随建库默认排序规则；两个分支显式统一后再做 LIKE 和排序。
        String subject = subjectVisible
                ? "CASE WHEN voucher_subject_id IS NULL THEN voucher_subject_name COLLATE utf8mb4_0900_as_cs "
                + "ELSE (SELECT CONCAT(r.number, ' · ', r.name) COLLATE utf8mb4_0900_as_cs FROM supply_record r WHERE r.deleted=0 "
                + "AND r.kind='Subject' AND r.status IN ('APPROVED','DISABLED') AND r.id=partner_supplier_address.voucher_subject_id) END"
                : "CASE WHEN voucher_subject_id IS NULL THEN voucher_subject_name END";
        String covenant = covenantVisible
                ? "CASE WHEN covenant_id IS NULL THEN covenant_name COLLATE utf8mb4_0900_as_cs "
                + "ELSE (SELECT CONCAT(c.covenant_type, ' · ', c.name) COLLATE utf8mb4_0900_as_cs FROM basic_covenant c "
                + "WHERE c.deleted=0 AND c.id=partner_supplier_address.covenant_id) END"
                : "CASE WHEN covenant_id IS NULL THEN covenant_name END";
        var expressions = Map.of("voucherSubjectName", subject, "covenantName", covenant);
        if (term != null) {
            var visible = java.util.List.of("name", "linkAddress", "linkName", "linkTel", "email", "faxNumber", "otherAddress", "placeOrigin", "deliveryType", "payType", "invoiceType", "standardMoney", "payee", "bankName", "voucherSubjectName", "covenantName", "remark").stream()
                    .filter(key -> fields.canView("partnerSupplierAddress", key)).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(PartnerSupplierAddressEntity::getId);
            else wrapper.and(group -> visible.forEach(key -> {
                if (expressions.containsKey(key)) group.or().apply(expressions.get(key) + " LIKE {0}", "%" + term + "%");
                else group.or().like(columns.get(key), term);
            }));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns, expressions)
                .orderByDesc(PartnerSupplierAddressEntity::getCreateTime, PartnerSupplierAddressEntity::getId);
    }
}
