package com.diluxue.diplus.boot.module.business.cutting.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.cutting.constant.CuttingState;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 分页前按授权的单号、状态、表头及扩展条件过滤。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "cuttingPlan", value = {"number", "status", "quantity", "marker", "cutDate", "layers", "ratio", "bundleSize"})
public class CuttingQueryDTO extends ExtensionQuery {
    /** 开放应用显式请求责任人资料时须核验员工选项路径。 */
    private Boolean crewDetails;
    /** 裁剪计划号。 */
    @Size(max = 80)
    private String keyword;
    /** 计划状态，见 {@link CuttingState}。 */
    @Pattern(regexp = "DRAFT|APPROVED|VOID")
    private String status;
}
