package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;

/** 面辅料检验公司设置。未启用时保留手工检验、审核和转单。 */
@Component
public final class InspectionPolicies implements AutomationService.Policies {
    private static final String GROUP = "面辅料检验";
    /** 未检入库仍须审核人员单独强批。 */
    static final Key<Boolean> UNTESTED = Key.flag("inboundUntested", GROUP, "允许未检入库申请",
            "仅可占用已审收货的未检余额，须强制审批后过账。");
    /** 特采只能占用不良退货剩余额度。 */
    static final Key<Boolean> DEVIATION = Key.flag("inboundDeviation", GROUP, "允许不合格特采申请",
            "特采与不良退货共享不合格量，须强制审批后过账。");
    /** 启用后采购入库过账须已财审，自动过账同样受控。 */
    static final Key<Boolean> FINANCE = Key.flag("inboundFinanceRequired", GROUP, "采购入库过账前须财审",
            "已审后独立财审，再过账。自动入库无财审时会整单回滚。");
    static final Key<Boolean> SUBMIT = Key.flag("wmsMateQualitySubmit", GROUP, "审核前须提交",
            "面辅料检验单提交后锁定，撤回后方可编辑。");
    static final Key<Boolean> SCORE = Key.flag("isMateEligible", GROUP, "面料自动判定",
            "保存时按卷疵扣分，提交或直接审核时复核。分类合格线优先，判定不改写实测不合格量。");
    static final Key<String> MODE = Key.choice("qualityInspectionCriteria", GROUP, "扣分标准",
            "无分类合格线时使用。平均分按织法，其余按米或码选择阈值。", List.of(
                    new Option("0", "总扣分"), new Option("1", "公式扣分"),
                    new Option("2", "平均扣分"), new Option("3", "四分制")));
    static final Key<BigDecimal> YARD = threshold("qualifiedQualityInspectionSquareCode", "平方码合格上限", 28);
    static final Key<BigDecimal> METER = threshold("qualifiedQualityInspectionSquareMeter", "平方米合格上限", 34);
    static final Key<BigDecimal> KNIT = threshold("qualifiedQualityInspectionKnit", "针织平均分上限", 25);
    static final Key<BigDecimal> WOVEN = threshold("qualifiedQualityInspectionTatting", "梭织平均分上限", 18);
    static final Key<Boolean> RETURN = Key.flag("qualityReturn", GROUP, "审核生成退货单",
            "按不合格量生成退货草稿。收货检验转不良退货，采购入库复检转采购退货。");
    static final Key<Boolean> APPROVE = Key.flag("qualityReturnApprove", GROUP, "自动审核退货单",
            "按原操作员权限审核本次生成的退货单。").requires(RETURN);
    static final Key<Boolean> POST = Key.flag("qualityReturnPost", GROUP, "自动过账采购退货",
            "采购入库复检生成的采购退货单审核后扣减实存。收货不良退货不动实存。").requires(APPROVE);
    /** 仅对入库全检的整卷实测短码生成盘点草稿。 */
    static final Key<Boolean> SHORTAGE_COUNT = Key.flag("fabricShortageCount", GROUP, "面料复检审核转短码盘点",
            "按原入库卷码及整卷实测量生成库存盘点草稿。原卷已收发或有预占时整笔回滚。");
    /** 先提交再审核的盘点仍需单独取得提交权。 */
    static final Key<Boolean> SHORTAGE_APPROVE = Key.flag("fabricShortageApprove", GROUP, "自动审核短码盘点",
            "仅审核本次复检新建的盘点单。启用盘点先提交时，按操作员权限先提交。").requires(SHORTAGE_COUNT);
    /** 自动过账仅影响由本次复检生成的盘点单。 */
    static final Key<Boolean> SHORTAGE_POST = Key.flag("fabricShortagePost", GROUP, "自动过账短码盘点",
            "按原卷实测差异调整实存。撤销复检前须先冲销并作废对应盘点单。").requires(SHORTAGE_APPROVE);

    private static Key<BigDecimal> threshold(String code, String label, int initial) {
        return Key.decimal(code, GROUP, label, "得分取整数，等于上限仍合格。", BigDecimal.valueOf(initial))
                .range("0", "999999", "0");
    }

    @Override
    public List<Key<?>> keys() {
        return List.of(SUBMIT, SCORE, MODE, YARD, METER, KNIT, WOVEN, RETURN, APPROVE, POST,
                UNTESTED, DEVIATION, FINANCE, SHORTAGE_COUNT, SHORTAGE_APPROVE, SHORTAGE_POST);
    }

    /** 扣分逐项相加，不按疵点数量二次放大。逐卷判定，平均扣分按本次同一来源的实检数累计。 */
    static String result(InspectionDetailEntity detail, BigDecimal inspected, BigDecimal width,
                         String mode, BigDecimal limit, boolean categoryLine) {
        var scores = new HashMap<String, BigDecimal>();
        BigDecimal total = BigDecimal.ZERO;
        if (detail != null) {
            for (var flaw : detail.getFlaws()) {
                if (flaw.getFlawPoints() == null || flaw.getFlawPoints().isBlank()) continue;
                var points = new BigDecimal(flaw.getFlawPoints());
                total = total.add(points);
                if (flaw.getFlawRollNo() != null) scores.merge(flaw.getFlawRollNo().strip(), points, BigDecimal::add);
            }
        }
        if (detail == null || detail.getRolls().isEmpty() || !categoryLine && "2".equals(mode)) {
            return passes(total, inspected, width, mode, limit, categoryLine) ? "合格" : "不合格";
        }
        int failed = 0;
        for (var roll : detail.getRolls()) {
            var points = scores.getOrDefault(roll.getRollNo().strip(), BigDecimal.ZERO);
            if (!passes(points, new BigDecimal(roll.getRollQuantity()), width, mode, limit, categoryLine)) failed++;
        }
        return failed == 0 ? "合格" : "不合格（" + failed + "/" + detail.getRolls().size() + " 卷）";
    }

    /** 分类正合格线达到即不合格。公司公式按旧口径截去小数，四分制将厘米换英寸、长度换码。 */
    static boolean passes(BigDecimal points, BigDecimal quantity, BigDecimal width, String mode,
                          BigDecimal limit, boolean categoryLine) {
        if (categoryLine) return points.compareTo(limit) < 0;
        if ("0".equals(mode)) return points.compareTo(limit) <= 0;
        check(quantity != null && quantity.signum() > 0, "扣分判定缺少实检数量");
        if ("2".equals(mode)) {
            return points.movePointRight(2).divide(quantity, 0, RoundingMode.DOWN).compareTo(limit) <= 0;
        }
        check("1".equals(mode) || "3".equals(mode), "请选择有效的扣分标准");
        check(width != null && width.signum() > 0, "公式扣分需要物料幅宽");
        BigDecimal numerator = points.multiply(BigDecimal.valueOf(3600));
        if ("3".equals(mode)) numerator = numerator.multiply(new BigDecimal("0.9144")).multiply(new BigDecimal("2.54"));
        return numerator.divide(width.multiply(quantity), 0, RoundingMode.DOWN).compareTo(limit) <= 0;
    }
}
