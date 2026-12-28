package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

/** 新增归还记录。原单版本用于拒绝重复或过期请求，未提交的行保持不变。 */
public record SampleReturnDTO(
        @NotNull @PositiveOrZero Integer version,
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        @NotEmpty @Size(max=500) List<@NotNull @Valid Item> lines) {
    /** 样品订单内的实物标签仅开放已授权的逐件码、颜色和尺码表头。 */
    @PageParam.Headers(value={"pieceCode","color","size"})
    public static class PieceQuery extends PageParam {
        /** 保留旧扫码调用未显式提交分页参数时的默认值。 */
        public PieceQuery() {
            setPageNum(1L);
            setPageSize(20L);
        }
    }

    /** 归还历史按原行显示名、逐件码、实际归还时间和件数查排，禁止通过流水查询其他单据。 */
    @PageParam.Headers(value={"variant","pieceCode","returnDate","returnQuantity"})
    public static class HistoryQuery extends PageParam {
        /** 旧调用未指定页码时仍返回首批记录。 */
        public HistoryQuery() {
            setPageNum(1L);
            setPageSize(20L);
        }
    }

    /** 原行主键和本次归还正整数件数。 */
    public record Item(@NotNull @Positive @SerializeAsString Long lineId,
                       @NotNull @Pattern(regexp="[1-9][0-9]{0,17}") String quantity,
                       @Size(max=64) String pieceCode,
                       @AuditField(policy=AuditFieldPolicy.IGNORE)
                       @Size(max=100) Map<String,List<String>> rowExtensions) {
        /** 逐件归还允许不提交动态列，必填校验仍由服务端执行。 */
        public Item(Long lineId, String quantity, String pieceCode) {
            this(lineId,quantity,pieceCode,null);
        }

        /** 兼容按款色码归还的旧调用，明确省略逐件码。 */
        public Item(Long lineId, String quantity) {
            this(lineId, quantity, null);
        }
    }
}
