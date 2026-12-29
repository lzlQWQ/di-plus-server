package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * 已授权样单的库存与收发流水查询。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers({"pieceCode","color","size","warehouse","movement","delta","balance","createTime"})
public class SampleStockQueryDTO extends PageParam {
    /** 页面绑定的样品订单。 */
    @NotNull @Positive @SerializeAsString
    private Long sourceId;
    /** 精确扫码定位当前实物。 */
    @Size(max=64)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private String pieceCode;
    /** 有值时限定单仓，不能放宽授权。 */
    @Positive @SerializeAsString
    private Long warehouseId;
    /** 仅显示每件最后一笔流水。 */
    private boolean currentOnly;

    /** 使用原分页字段 -> 拦截负页或过大的页码。 */
    @Override
    @Min(1)
    @Max(1000000)
    public Long getPageNum() {
        // 限制分页偏移的计算范围。
        return super.getPageNum();
    }

    /** 复用统一分页上限 -> 禁止未分页方式读取完整历史。 */
    @Override
    @Min(1)
    public Long getPageSize() {
        // 合法条数同时受公司分页设置控制。
        return super.getPageSize();
    }
}
