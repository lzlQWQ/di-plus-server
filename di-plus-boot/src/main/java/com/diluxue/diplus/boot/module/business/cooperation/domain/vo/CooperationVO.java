package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。 */
public record CooperationVO(@JsonValue Map<String,Object> fields) {
    /** 已授权记录及总数。 */
    public record Listing(long total, List<CooperationVO> list) {}

    /** 受控操作摘要，禁止附带操作者主键、价格、备注及变更前后原文。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 加工用料审核时的可领量。物料和类别来自授权范围下的原始档案。 */
    public record Raw(String sourceLineId, String kind, String materialId, String materialLabel, String spec,
                      String quantity) {}

    /** 本次审核实际需要的输入和后续动作，不能由客户端回传为策略。 */
    public record ApprovalPlan(String inKind, List<Raw> raws, boolean approveIn, boolean postIn,
                               boolean approveOut, boolean postOut, boolean rawFromIn, String planFingerprint) {}

    /**
     * 已审核物料加工单的整单产出核对。仅用业务单号和行序展示，原行键不对外返回。
     * @param number 加工单号
     * @param lines 按加工单行序排列的产出，排除领用原料
     */
    public record MaterialReceipts(String number, List<Output> lines) {}

    /**
     * 每条加工产出分开累计。同物料同规格的不同原行不合并，数量保留原行精度。
     * @param seq 加工原行序号
     * @param material 经授权的物料编码及名称
     * @param spec 加工单原规格
     * @param accessoryFlag 来源是否辅料
     * @param quantity 加工产出计划数量
     * @param receivedQty 已过账入库数量
     * @param pendingQty 已保存但未过账的入库占用
     * @param remainingQty 计划扣除有效入库后的余量，不代表库存或应付数量
     * @param receipts 与该原行绑定的有效入库明细
     */
    public record Output(Integer seq, String material, String spec, boolean accessoryFlag, String quantity,
                         String receivedQty, String pendingQty, String remainingQty, List<Receipt> receipts) {}

    /**
     * 加工入库单的一条明细。
     * @param number 入库单号
     * @param date 入库单业务日期
     * @param seq 入库行序号
     * @param warehouse 经授权的入库仓名称
     * @param status 入库状态，沿用收货核对的 {@link BuyReceiptState}，作废单排除
     * @param quantity 本行按原计量登记的入库数量
     * @param current 以原始主键核对，是否从本张入库单打开
     */
    public record Receipt(String number, LocalDate date, Integer seq, String warehouse,
                          BuyReceiptState status, String quantity, boolean current) {}
}
