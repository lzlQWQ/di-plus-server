package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Getter;
import lombok.Setter;

/** 归还记录。颜色、尺码由前端按原行主键匹配已授权明细，不重复输出人员、原单和款号信息。 */
@Getter
@Setter
public class SampleReturnVO implements DetailColumn {
    /** 流水主键，区别于借单行主键。 */
    private String id;
    /** 原借单明细主键。 */
    private String lineId;
    /** 本次归还件数。 */
    private String returnQuantity;
    /** 登记时间。 */
    private LocalDateTime returnDate;
    /** 仅返回已授权的归还流水动态列。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> rowExtensions;

    /** 已审核来源单内的标签，按原明细行号、件序排序。 */
    public record Piece(String pieceCode, String color, String size) {}
    /** 逐件码分页，避免大数量订单一次生成全部标签。 */
    public record Pieces(long total, List<Piece> list) {}
    /** 单张借单的归还记录分页。 */
    public record History(long total, List<SampleReturnVO> list) {}
}
