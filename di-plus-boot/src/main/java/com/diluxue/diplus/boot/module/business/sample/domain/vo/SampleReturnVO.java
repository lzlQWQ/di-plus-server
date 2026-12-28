package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import java.time.LocalDateTime;
import java.util.List;

/** 归还记录。颜色、尺码由前端按原行主键匹配已授权明细，不重复输出人员、原单和款号信息。 */
public record SampleReturnVO(String id, String lineId, String returnQuantity, LocalDateTime returnDate) {
    /** 单张借单的归还记录分页。 */
    public record History(long total, List<SampleReturnVO> list) {}
}
