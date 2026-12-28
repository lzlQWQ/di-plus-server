package com.diluxue.diplus.boot.module.business.cost.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostResultBO;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 成本按真实业务净额和确认版本核算，缺项不允许当作零。
 * @author DiPlus
 * @since 2026/12/29
 */
class MpsCostServiceTest {
    /** 构造来源 -> 设置可空的原币价格及计量数量。 */
    private static CostSourceBO source(String kind, String qty, String price) {
        // 测试提供的是来源真实值，正负方向由核算计算
        var source = new CostSourceBO();
        source.setKind(kind);
        source.setQuantity(qty == null ? null : new BigDecimal(qty));
        source.setPrice(price == null ? null : new BigDecimal(price));
        source.setMaterialId(1L);
        source.setRootId(88L);
        source.setId(88L);
        return source;
    }

    /** 试算 -> 返回带提示的金额。 */
    private static MpsCostVO trial(String laborPrice, CostSourceBO... rows) {
        // 制单件数与演示数据一致
        var row = new MpsCostVO();
        MpsCostService.calculate(new CostResultBO("2", laborPrice, List.of(rows)), row, Set.of(1L));
        return row;
    }

    /** 面料领退、辅料补料及报工合并 -> 复核总额和单件。 */
    @Test
    void combinesOnlyNetCost() {
        // 不合格报工不套用工价
        var report = source("Progress", "3", null);
        report.setRejected(BigDecimal.ONE);
        var extra = source("Extra", "4", "0.30");
        extra.setAccessoryFlag(true);
        extra.setMaterialId(2L);
        var result = trial("1.2", source("Issue", "2.5", "22"), source("Refund", "0.5", "22"), extra, report);
        assertTrue(result.getIssues().isEmpty());
        assertEquals("44", result.getFabricAmount());
        assertEquals("1.2", result.getAccessoryAmount());
        assertEquals("2.4", result.getLaborAmount());
        assertEquals("47.6", result.getTotalAmount());
        assertEquals("23.8", result.getUnitCost());
    }

    /** 缺料价或未维护制单工价 -> 留空类别及整单金额。 */
    @Test
    void incompleteTrialNeverReportsZero() {
        var result = trial(null, source("Issue", "1", null), source("Progress", "2", null));
        assertNull(result.getFabricAmount());
        assertNull(result.getLaborAmount());
        assertNull(result.getTotalAmount());
        assertNull(result.getUnitCost());
        assertEquals(2, result.getIssues().size());
    }

    /** 采购汇率缺失 -> 禁止原币直接计入；补全后按实际汇率折算。 */
    @Test
    void appliesOriginalExchangeRate() {
        var issue = source("Issue", "2", "2.125");
        issue.setCurrencyId(2L);
        var progress = source("Progress", "2", null);
        assertNull(trial("1", issue, progress).getTotalAmount());
        issue.setExchangeRate(new BigDecimal("7.1"));
        assertEquals("32.175", trial("1", issue, progress).getTotalAmount());
    }

    /** 外协实耗含损耗，退货和次品退厂冲回原成本，额外费用只计一次。 */
    @Test
    void externalCostsUsePostedRowsAndOriginalReturnPrice() {
        var order = source("process", null, null);
        order.setExtraFee(new BigDecimal("3"));
        order.setRequiredMaterialIds(List.of(1L));
        order.setHasMaterials(true);
        var consume = source("consume", "1.5", "10");
        consume.setLossQuantity(new BigDecimal("0.25"));
        var result = trial(null, order, consume, source("processin", "4", "5"),
                source("processreturn", "1", "5"), source("factoryreject", "1", "5"));
        assertEquals("17.5", result.getFabricAmount());
        assertEquals("10", result.getCooperationAmount());
        assertEquals("3", result.getOtherAmount());
        assertEquals("30.5", result.getTotalAmount());
    }

    /** 未登记费用、未核销或未收货隔离到各加工单。 */
    @Test
    void feeAndMaterialMissingBlockConfirmation() {
        var order = source("process", null, null);
        order.setHasMaterials(true);
        var result = trial(null, order, source("Issue", "2", "22"));
        assertTrue(result.getIssues().stream().anyMatch(text -> text.contains("核销")));
        assertTrue(result.getIssues().stream().anyMatch(text -> text.contains("其他费用")));
        assertTrue(result.getIssues().stream().anyMatch(text -> text.contains("净入库")));
        assertNull(result.getTotalAmount());
    }

    /** 一种原料足量不能代替另一种缺失的辅料。 */
    @Test
    void missingOneMaterialPreventsConfirmation() {
        var row = new MpsCostVO();
        var result = new CostResultBO("2", "1", List.of(source("Issue", "1", "22"), source("Progress", "2", null)));
        MpsCostService.calculate(result, row, Set.of(1L, 2L));
        assertNull(row.getTotalAmount());
        assertTrue(row.getIssues().stream().anyMatch(text -> text.contains("净耗")));
    }

    /** 加工单实耗要求按加工单及物料两个维度共同识别。 */
    @Test
    void missingOneExternalMaterialPreventsConfirmation() {
        var order = source("process", null, null);
        order.setExtraFee(BigDecimal.ZERO);
        order.setHasMaterials(true);
        order.setRequiredMaterialIds(List.of(1L, 2L));
        var result = trial(null, order, source("consume", "1", "2"), source("processin", "2", "3"));
        assertNull(result.getTotalAmount());
        assertTrue(result.getIssues().stream().anyMatch(text -> text.contains("核销")));
    }

    /** 有明确零额外费用的单据可以确认。 */
    @Test
    void explicitZeroIsNotMissing() {
        var order = source("process", null, null);
        order.setExtraFee(BigDecimal.ZERO);
        var result = trial(null, order, source("Issue", "1", "1"), source("processin", "2", "3"));
        assertTrue(result.getIssues().isEmpty());
        assertEquals("7", result.getTotalAmount());
    }

    /** 退料超过领料 -> 整单标记异常。 */
    @Test
    void rejectsNegativeMaterialUsage() {
        var result = trial("2", source("Issue", "1", "8"), source("Refund", "2", "8"), source("Progress", "2", null));
        assertNull(result.getTotalAmount());
        assertTrue(result.getIssues().stream().anyMatch(text -> text.contains("退料超过")));
    }

    /** 同价同量来源版本变化 -> 必须重新试算。 */
    @Test
    void sourceVersionChangesFingerprint() {
        var source = source("Issue", "2", "12");
        var result = new CostResultBO("2", "10", List.of(source));
        var before = MpsCostService.fingerprint(result);
        assertTrue(before.matches("[a-f0-9]{64}"));
        source.setVersion(2);
        assertNotEquals(before, MpsCostService.fingerprint(result));
    }

    /** 首次确认、重复确认、过期版本和撤销状态分别校验。 */
    @Test
    void staleConfirmationAndReplayAreRejected() {
        var input = new MpsCostUpdateDTO();
        input.setVersion(2);
        input.setRevision(0);
        assertDoesNotThrow(() -> MpsCostService.validate(input, 2, null, true));
        assertThrows(BusinessException.class, () -> MpsCostService.validate(input, 2, null, false));
        var event = new MpsCostEntity();
        event.setRevision(1);
        event.setConfirmed(true);
        assertThrows(BusinessException.class, () -> MpsCostService.validate(input, 2, event, true));
        input.setRevision(1);
        assertThrows(BusinessException.class, () -> MpsCostService.validate(input, 2, event, true));
        assertThrows(BusinessException.class, () -> MpsCostService.validate(input, 3, event, false));
        assertDoesNotThrow(() -> MpsCostService.validate(input, 2, event, false));
    }

    /** 查询已确认状态不允许把未知值当作未确认。 */
    @Test
    void hiddenStateDoesNotMatchUnconfirmed() {
        var query = new MpsCostQueryDTO();
        var row = new MpsCostVO();
        query.setConfirmed(false);
        assertFalse(MpsCostService.matches(query, row));
        row.setConfirmed(false);
        assertTrue(MpsCostService.matches(query, row));
    }
}
