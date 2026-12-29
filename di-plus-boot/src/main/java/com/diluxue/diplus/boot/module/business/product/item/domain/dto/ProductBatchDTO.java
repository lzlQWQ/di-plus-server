package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.util.List;

/** 批量操作只接收定位信息与目标值，既有明细在服务端合并。 */
@Data
public class ProductBatchDTO {
    /** 报价客户须为款号已关联的可见客户。 */
    @Positive @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long customerId;

    /** 同类同步时单独锁定并核对版本的来源款。 */
    @Valid
    private Row source;

    /** 生成款色时明确选择的已审颜色。 */
    @Size(min = 1, max = 100)
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> colorIds;

    /** 移类或申请生成时选定的分类。 */
    @SerializeAsString @Positive private Long categoryId;
    @Valid @NotEmpty @Size(max=500) private List<@NotNull Row> rows;

    @Data
    public static class Row {
        /** 单据或档案主键，跨端一律使用字符串。 */
        @SerializeAsString @NotNull @Positive private Long id;
        @NotNull @PositiveOrZero private Integer version;
        /** 批量绑定款图时使用的文件主键。 */
        @SerializeAsString @Positive private Long fileId;
        @Min(1) @Max(5) private Integer imageType;
        @Size(max=80) private String colorCode;
    }
}
