package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 在已锁定的借单内逐行核算。相同颜色和尺码也不得跨行抵扣。 */
record SampleReturns(Map<Long,BigDecimal> quantities, boolean complete) {
    /** null 仅用于原有整单归还；分次归还必须明确指定每个原借样行。 */
    static SampleReturns allocate(List<SampleLine> rows, Map<Long,BigDecimal> returned, List<SampleReturnDTO.Item> request) {
        var left=new LinkedHashMap<Long,BigDecimal>();
        // 只按原行识别标签；已还清的逐件行不再阻挡剩余普通行的整单归还。
        var labels=new LinkedHashMap<Long,String>();
        for (var row:rows) {
            var balance=row.quantity.subtract(returned.getOrDefault(row.id,BigDecimal.ZERO));
            if (balance.signum()<0 || balance.stripTrailingZeros().scale()>0) fail("原借样明细数量异常，请先核对");
            if (balance.signum()>0) left.put(row.id,balance);
            if (balance.signum()>0 && row.pieceCode!=null) labels.put(row.id,row.pieceCode);
        }
        if (left.isEmpty()) fail("没有待归还的样衣");
        if (request==null && !labels.isEmpty()) fail("仍有逐件借样，请先扫描逐件码归还");
        if (request==null) return new SampleReturns(left,true);
        if (request.isEmpty()) fail("请填写本次归还件数");
        var quantities=new LinkedHashMap<Long,BigDecimal>();
        boolean complete=true;
        for (var item:request) {
            var available=left.remove(item.lineId());
            if (available==null) fail("借样明细无效、重复或已还清");
            if (!java.util.Objects.equals(labels.get(item.lineId()),item.pieceCode())) fail("请核对归还逐件码和原行");
            if (item.quantity()==null || !item.quantity().matches("[1-9][0-9]{0,17}")) fail("归还件数须为正整数");
            var quantity=new BigDecimal(item.quantity());
            if (quantity.compareTo(available)>0) fail("本次归还超过该行待还件数");
            if (quantity.compareTo(available)<0) complete=false;
            quantities.put(item.lineId(),quantity);
        }
        return new SampleReturns(quantities,complete && left.isEmpty());
    }

    /** 失败时不输出请求中的行标识或实际数量。 */
    private static void fail(String reason) {
        throw new BusinessException(UserErrorCode.PARAM_ERROR,reason);
    }
}
