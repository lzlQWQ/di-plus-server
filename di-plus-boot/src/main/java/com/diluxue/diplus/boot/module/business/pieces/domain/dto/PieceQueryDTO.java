package com.diluxue.diplus.boot.module.business.pieces.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "pieceStock", value = {"number", "boxCode", "kind", "status", "quantity", "createTime"})
public class PieceQueryDTO extends ExtensionQuery {
    /** 单号关键字。 */
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 工票号只由裁剪服务按来源范围过滤。 */
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class})
    private String ticketNo;
    /** 核对整箱时按完整实箱标签查找，避免相似前缀混入。 */
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    private String boxCode;
    /** 业务类型。 */
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class})
    private String kind;
    /** 状态。 */
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class})
    private String status;
}
