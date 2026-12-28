package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 供给单据分页，固定检验条件与动态条件在分页前求交。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
public class SupplyQueryDTO extends ExtensionQuery {
    /** 单据编号或基础档案名称。 */
    @Size(max = 100)
    private String keyword;
    /** 当前操作状态。 */
    @Size(max = 20)
    private String status;
    /** 面辅料检验来源，见 {@link InspectionSource}。 */
    private InspectionSource sourceType;
    /** 面辅料检验方式，见 {@link InspectionType}。 */
    private InspectionType inspectionType;
}
