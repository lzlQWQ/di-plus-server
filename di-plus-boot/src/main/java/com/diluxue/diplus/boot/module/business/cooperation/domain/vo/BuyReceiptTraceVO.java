package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import java.util.List;

/**
 * 成品外购收退核对。三张单据、所有有效下游和业务字段均有权时才返回整份投影。
 * 数量沿用原行计量和十进制精度。业务单号与单内行序用于展示，内部关联键只在服务端使用。
 *
 * @param number 已审核成品外购单号
 * @param lines 按原行序排列的外购行
 * @author DiPlus
 * @since 2026/12/31
 */
public record BuyReceiptTraceVO(String number, List<OrderLine> lines) {
    /**
     * 同一外购行的有效入库及退货汇总，不跨行换算或合并。
     * @param seq 外购行序
     * @param style 已通过款号档案权限核验的标签
     * @param quantity 外购数量
     * @param pendingInbound 已保存但未过账的入库占用
     * @param postedInbound 已过账入库
     * @param totals 退货与财审数量
     * @param receipts 该行的分批入库
     */
    public record OrderLine(Integer seq, String style, String quantity, String pendingInbound,
                            String postedInbound, Totals totals, List<Receipt> receipts) {}

    /**
     * 原入库行。
     * @param number 外购入库单号
     * @param seq 入库行序
     * @param status 入库状态，见 {@link BuyReceiptState}
     * @param quantity 原入库行数量
     * @param financeApproved 原入库单财审标志
     * @param totals 按该入库行汇总的有效退货和财审口径
     * @param returns 对应该行的全部有效退货行
     */
    public record Receipt(String number, Integer seq, BuyReceiptState status, String quantity,
                          boolean financeApproved, Totals totals, List<Returned> returns) {}

    /**
     * 原退货行。
     * @param number 退货单号
     * @param seq 退货行序
     * @param status 退货状态，见 {@link BuyReceiptState}
     * @param quantity 原退货数量
     */
    public record Returned(String number, Integer seq, BuyReceiptState status, String quantity) {}

    /**
     * 已财审和待财审均限已过账入库扣去全部有效退货后的数量，当前没有应付对账来源。
     * @param postedReturn 已过账退货
     * @param pendingReturn 草稿及已审核未过账的退货占用
     * @param netInbound 实际净入库
     * @param reviewed 已财审可核数量
     * @param awaiting 待财审数量
     */
    public record Totals(String postedReturn, String pendingReturn, String netInbound, String reviewed, String awaiting) {}
}
