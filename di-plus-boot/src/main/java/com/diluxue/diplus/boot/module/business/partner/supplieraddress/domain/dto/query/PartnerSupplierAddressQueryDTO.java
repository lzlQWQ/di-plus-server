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
        if (term != null) {
            var visible = java.util.List.of("name", "linkAddress", "linkName", "linkTel", "email", "faxNumber", "otherAddress", "placeOrigin", "deliveryType", "payType", "invoiceType", "standardMoney", "payee", "bankName", "voucherSubjectName", "covenantName", "remark").stream()
                    .filter(key -> fields.canView("partnerSupplierAddress", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(PartnerSupplierAddressEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(PartnerSupplierAddressEntity::getCreateTime, PartnerSupplierAddressEntity::getId);
    }
}
