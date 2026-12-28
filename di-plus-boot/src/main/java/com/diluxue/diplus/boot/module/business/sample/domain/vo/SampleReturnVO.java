package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import java.time.LocalDateTime;
import java.util.List;

/** 归还记录。颜色、尺码由前端按原行主键匹配已授权明细，不重复输出人员、原单和款号信息。 */
public record SampleReturnVO(String id, String lineId, String returnQuantity, LocalDateTime returnDate) {
    /** 已审核来源单内的标签，按原明细行号、件序排序。 */
    public record Piece(String pieceCode, String color, String size) {}
    /** 逐件码分页，避免大数量订单一次生成全部标签。 */
    public record Pieces(long total, List<Piece> list) {}
    /** 单张借单的归还记录分页。 */
    public record History(long total, List<SampleReturnVO> list) {}
}
