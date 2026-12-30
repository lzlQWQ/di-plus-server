package com.diluxue.diplus.boot.module.business.quality.physical.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Source;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.State;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** 待转、独立物测、成品物测和导出共用筛选条件。 */
@Getter
@Setter
@PageParam.Headers(resource = "qualityPhysical", value = {"number", "status", "sourceType", "remark", "createTime"})
public class PhysicalQueryDTO extends ExtensionQuery {
    /** 授权单号和送检来源关键字。 */
    @Size(max = 80, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 送检来源，见 {@link Source}。 */
    private Source sourceType;
    /** 按送货单等指定来源反查生效结果，仍受来源和报告的双重授权。 */
    @SerializeAsString
    private Long sourceId;
    /** 待转或报告状态，见 {@link State}。 */
    private State status;

    /** 同一生产订单合并打印。只接受选中报告及其版本，不接收来源、检测值或分页条件。 */
    @Getter
    @Setter
    public static class OrderColorPrint {
        /** 按打印顺序提交理化报告主键，每份仅可选择一次。 */
        @NotNull
        @Size(min = 2, max = 50)
        private List<@NotNull @Positive Long> ids;
        /** 与报告主键一一对应的列表版本，重复版本号须保留。 */
        @NotNull
        @Size(min = 2, max = 50)
        private List<@NotNull @PositiveOrZero Integer> versions;
    }
}
