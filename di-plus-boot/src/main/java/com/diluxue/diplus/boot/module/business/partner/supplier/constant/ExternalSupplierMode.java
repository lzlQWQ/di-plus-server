package com.diluxue.diplus.boot.module.business.partner.supplier.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 来源系统对供应商的授权上限，独立于本地三类审核、评分和组合状态。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
@Getter
@RequiredArgsConstructor
public enum ExternalSupplierMode implements BaseEnum {
    /** 仅同步档案。 */
    DISPLAY("仅展示"),
    /** 允许关联物料，不允许采购。 */
    MATERIAL("可关联物料"),
    /** 允许物料及采购，仍受本地选商限制。 */
    PURCHASE("可采购"),
    /** 保留历史关系，阻止新增引用。 */
    SUSPENDED("外部停用"),
    /** 来源撤回准入，保留档案供对账。 */
    REVOKED("外部撤回");

    /** 状态描述。 */
    private final String desc;

    /** 返回开放接口与持久化共用的稳定状态码。 */
    @Override
    public String getValue() {
        return name();
    }

    /** 仅已获准关联的来源档案可以启用。 */
    public boolean allowsMaterial() {
        return this == MATERIAL || this == PURCHASE;
    }
}
