package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 外协单据跨入口的状态、金额和字段联动约束。 */
class CooperationServiceTest {
    /** 生产通知分单不依赖选中顺序，每张草稿必须属于原厂并包含全部实际生产行。 */
    @Test
    void noticeAllocationsRequireEveryOriginalRowAtTheSameFactory() {
        var first = new CooperationUpdateDTO();
        first.put("productionId", "20");
        first.put("factoryId", "5");
        var second = new CooperationUpdateDTO();
        second.put("productionId", "21");
        second.put("factoryId", "5");
        var a = productionLine("30");
        var b = productionLine("31");
        var c = productionLine("32");
        first.setLines(List.of(a, b));
        second.setLines(List.of(c));
        var drafts = List.of(second, first);
        var expected = Map.of(20L, Set.of(30L, 31L), 21L, Set.of(32L));
        CooperationService.verifyNoticeDrafts(drafts, 5L, expected);
        assertThrows(BusinessException.class, () -> CooperationService.verifyNoticeDrafts(List.of(first), 5L, expected));
        assertThrows(BusinessException.class, () -> CooperationService.verifyNoticeDrafts(List.of(first, first), 5L, expected));
        second.put("factoryId", "6");
        assertThrows(BusinessException.class, () -> CooperationService.verifyNoticeDrafts(drafts, 5L, expected));
        second.put("factoryId", "5");
        second.put("mpsId", "40");
        assertThrows(BusinessException.class, () -> CooperationService.verifyNoticeDrafts(drafts, 5L, expected));
        second.put("mpsId", "");
        for (var invalid : List.of(List.of(a), List.of(a, a), List.of(b, c))) {
            first.setLines(invalid);
            assertThrows(BusinessException.class, () -> CooperationService.verifyNoticeDrafts(drafts, 5L, expected));
        }
    }

    /** 模拟实际加工单产出明细，来源键以十进制字符串传入。 */
    private static CooperationUpdateDTO.Item productionLine(String id) {
        var row = new CooperationUpdateDTO.Item();
        row.put("lineType", "OUTPUT");
        row.put("productionLineId", id);
        return row;
    }

    /** 复用实际请求键 -> 比较跨订单及多厂排序 -> 拒绝前导零等价的重复组及缺失工序。 */
    @Test
    void groupAssignmentsByDocumentProcessAndFactory() {
        // 同生产单可分配到不同加工厂。
        var first = new CooperationUpdateDTO();
        first.put("productionId", "2");
        first.put("processId", "3");
        first.put("factoryId", "5");
        var second = new CooperationUpdateDTO();
        second.put("productionId", "2");
        second.put("processId", "3");
        second.put("factoryId", "4");
        assertEquals(List.of(1, 0), List.copyOf(CooperationService.allocationOrder(List.of(first, second))));
        // 同组用带前导零的字符串重复提交仍不能重复发单。
        second.put("factoryId", "005");
        assertThrows(BusinessException.class, () -> CooperationService.allocationOrder(List.of(first, second)));
        // 不同制单可独立占量。
        second.put("mpsId", "8");
        assertEquals(List.of(0, 1), List.copyOf(CooperationService.allocationOrder(List.of(first, second))));
        second.put("processId", "");
        assertThrows(BusinessException.class, () -> CooperationService.allocationOrder(List.of(first, second)));
    }

    /** 汇总后按百分比四舍五入 -> 固定量、比例仅一项正时取大，两项均正取小。 */
    @Test
    void materialOutputAllowanceUsesRoundedDemand() {
        // 临界点要保留四舍五入后的万分位，不能按行分别舍入。
        var demand = new BigDecimal("1.005");
        var fixed = new BigDecimal("0.0090");
        // 采购单位和工艺单位非一比一时，先对订单工艺量算出上限，再整体换算为采购量。
        assertEquals(new BigDecimal("0.33500000"), CooperationAllocation.toPurchase(demand,
                new Ratio(BigDecimal.ONE, BigDecimal.valueOf(3))));
        assertEquals(new BigDecimal("1.0151"), CooperationAllocation.outputLimit(demand, BigDecimal.ONE, BigDecimal.ZERO));
        assertEquals(new BigDecimal("1.0140"), CooperationAllocation.outputLimit(demand, BigDecimal.ONE, fixed));
        assertEquals(new BigDecimal("1.0140"), CooperationAllocation.outputLimit(demand, BigDecimal.ZERO, fixed));
        assertEquals(0, CooperationAllocation.outputLimit(demand, BigDecimal.ZERO, BigDecimal.ZERO).compareTo(demand));
    }

    /** 领料通知转外协 -> 仅改备注可通过 -> 换仓、改量、换批次、增删行均拒绝。 */
    @Test
    void transferredNoticeCannotBeDetachedFromItsLot() {
        // 原仓与来源行对应已配出的数量。
        var original = new CooperationDocument();
        original.warehouseId = 5L;
        original.sourceId = 6L;
        // 草稿从授权范围内读取原单。
        var draft = new CooperationDocument();
        draft.warehouseId = original.warehouseId;
        draft.sourceId = original.sourceId;
        // 转出时保留库存批次和十米数量。
        var before = new CooperationLine();
        before.id = 100L;
        before.stockId = 200L;
        before.quantity = BigDecimal.TEN;
        // 仅编辑备注，保留等值小数。
        var after = new CooperationLine();
        after.id = before.id;
        after.stockId = before.stockId;
        after.quantity = new BigDecimal("10.000000");
        after.lineRemark = "已查";
        // 备注可保存，不应误报占用变化。
        CooperationService.protectNotice(original, draft, List.of(before), List.of(after));
        // 增删或改变原数量均禁止。
        assertThrows(BusinessException.class, () -> CooperationService.protectNotice(original, draft, List.of(before), List.of()));
        assertThrows(BusinessException.class, () -> CooperationService.protectNotice(original, draft, List.of(before), List.of(after, after)));
        after.quantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> CooperationService.protectNotice(original, draft, List.of(before), List.of(after)));
        after.quantity = before.quantity;
        after.stockId = 201L;
        // 换批或换仓都会使历史配库失真。
        assertThrows(BusinessException.class, () -> CooperationService.protectNotice(original, draft, List.of(before), List.of(after)));
        after.stockId = before.stockId;
        draft.warehouseId = 7L;
        assertThrows(BusinessException.class, () -> CooperationService.protectNotice(original, draft, List.of(before), List.of(after)));
    }

    /** 加工单撤审和入库冲销须查对应来源，其他单种、正向状态流转不查异常费。 */
    @Test
    void activeExpenseBlocksWithdrawalOnlyForItsOwnSourceKind() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), FinanceDocument.class);
        for (var kind : List.of(process, processin)) {
            // 真实查询条件必须限制来源字段、费用类别，并排除全部已释放状态。
            var finance = mock(FinanceDocumentDao.class);
            when(finance.exists(any())).thenAnswer(invocation -> {
                LambdaQueryWrapper<FinanceDocument> query = invocation.getArgument(0);
                String sql = query.getSqlSegment();
                assertTrue(sql.contains(kind == process ? "process_id" : "process_in_id"));
                assertFalse(sql.contains(kind == process ? "process_in_id" : "process_id"));
                assertTrue(sql.contains("status NOT IN"));
                assertTrue(query.getParamNameValuePairs().values().containsAll(List.of("payableexpense", 831L, "VOID", "REVERSED")));
                return true;
            }).thenReturn(true).thenAnswer(invocation -> {
                // 第三次为删除，仍须保护已经作废和冲销的历史关联。
                LambdaQueryWrapper<FinanceDocument> query = invocation.getArgument(0);
                assertFalse(query.getSqlSegment().contains("status"));
                assertTrue(query.getParamNameValuePairs().values().containsAll(List.of("payableexpense", 831L)));
                return true;
            }).thenReturn(false);
            CooperationService.guardExpense(kind, "approve", 831L, finance);
            CooperationService.guardExpense(processreturn, "reverse", 831L, finance);
            verifyNoInteractions(finance);
            for (String action : List.of(kind == process ? "unapprove" : "reverse", "void", "delete")) {
                assertFalse(assertThrows(BusinessException.class,
                        () -> CooperationService.guardExpense(kind, action, 831L, finance)).getMessage().contains("831"));
            }
            assertDoesNotThrow(() -> CooperationService.guardExpense(kind, "delete", 831L, finance));
        }
    }

    /** 冲销、反审核后仍固定批次归属。未记账行可以追加，原行数量和备注可以重新校正。 */
    @Test void reversedReceiptsKeepHistoricalWarehouseSequenceAndDimensions() {
        var old=new CooperationDocument();
        old.warehouseId=10L;
        old.sourceId=20L;
        var doc=new CooperationDocument();
        doc.warehouseId=old.warehouseId;
        doc.sourceId=old.sourceId;
        var prior=new CooperationLine();
        prior.id=1L;
        prior.seq=1;
        prior.lineType="OUTPUT";
        prior.sourceLineId=30L;
        prior.styleId=40L;
        prior.binId=88L;
        prior.po="门店";
        prior.color="白";
        prior.size="M";
        var row=new CooperationLine();
        org.springframework.beans.BeanUtils.copyProperties(prior,row);
        row.quantity=BigDecimal.TEN;
        row.lineRemark="重新核对数量";
        var added=new CooperationLine();
        added.id=2L;
        added.seq=2;
        var history=List.of(prior);
        var rows=List.of(row,added);
        old.kind=doc.kind="processin";
        CooperationService.protectHistory(old,doc,history,rows);
        doc.warehouseId=11L;
        assertThrows(BusinessException.class,()->CooperationService.protectHistory(old,doc,history,rows));
        doc.warehouseId=old.warehouseId;
        doc.sourceId=21L;
        assertThrows(BusinessException.class,()->CooperationService.protectHistory(old,doc,history,rows));
        doc.sourceId=old.sourceId;
        assertThrows(BusinessException.class,()->CooperationService.protectHistory(old,doc,history,List.of(added)));
        // 逐列变动和清空均要拦截，不能靠新行替换原有已记账行。
        for (var field:List.of("seq","lineType","sourceLineId","styleId","binId","po","color","size")) {
            org.springframework.beans.BeanUtils.copyProperties(prior,row);
            new org.springframework.beans.BeanWrapperImpl(row).setPropertyValue(field,null);
            assertThrows(BusinessException.class,()->CooperationService.protectHistory(old,doc,history,rows),field);
        }
        // 未记账的普通草稿不受历史校验限制。
        CooperationService.protectHistory(old,doc,List.of(),rows);
    }

    @Test
    void everyKindEnforcesPostingBoundaryAndDraftDeletion() {
        for (var kind:values()) {
            assertEquals("APPROVED",CooperationService.next(kind,"DRAFT","approve"));
            assertEquals("DRAFT",CooperationService.next(kind,"APPROVED","unapprove"));
            assertEquals("VOID",CooperationService.next(kind,"APPROVED","void"));
            assertEquals("DRAFT",CooperationService.next(kind,"DRAFT","delete"));
            assertEquals("VOID",CooperationService.next(kind,"VOID","delete"));
            for (String action:List.of("post","approve","unapprove","delete","void")) {
                assertThrows(BusinessException.class,()->CooperationService.next(kind,"POSTED",action));
            }
            if (kind.posting) {
                assertEquals("POSTED",CooperationService.next(kind,"APPROVED","post"));
                assertEquals("APPROVED",CooperationService.next(kind,"POSTED","reverse"));
            } else assertThrows(BusinessException.class,()->CooperationService.next(kind,"APPROVED","post"));
        }
    }

    @Test
    void noImplicitCarryOfHiddenSubfields() {
        var row=new CooperationLine();
        row.styleId=1L;
        row.color="蓝";
        row.size="M";
        assertThrows(BusinessException.class,()->CooperationService.checkReplacement(row,Map.of("styleId","2","size","L")));
        CooperationService.checkReplacement(row,Map.of("styleId","2","size","L","color",""));
        CooperationService.checkReplacement(row,Map.of("styleId","1"));
        row.materialId=3L;
        row.spec="30cm";
        assertThrows(BusinessException.class,()->CooperationService.checkReplacement(row,Map.of("materialId","4")));
        // 允许改同一来源的实耗，禁止把旧损耗静默转到不同领料行。
        row.sourceLineId=5L;
        row.lossQuantity=BigDecimal.ONE;
        CooperationService.checkReplacement(row,Map.of("sourceLineId","5","quantity","2"));
        assertThrows(BusinessException.class,()->CooperationService.checkReplacement(row,Map.of("sourceLineId","6")));
        CooperationService.checkReplacement(row,Map.of("sourceLineId","6","lossQuantity",""));
    }

    @Test
    void totalsExcludeBomAndNeverImplyFreeWhenIncomplete() {
        var head=new CooperationDocument();
        head.date=LocalDate.of(2026,12,28);
        head.dueDate=head.date;
        head.factoryId=1L;
        head.extraFee=BigDecimal.TEN;
        var output=new CooperationLine();
        output.lineType="OUTPUT";
        output.styleId=2L;
        output.quantity=new BigDecimal("1.5");
        output.price=new BigDecimal("0.00000011");
        var bom=new CooperationLine();
        bom.lineType="BOM";
        bom.quantity=BigDecimal.TEN;
        bom.materialId=3L;
        bom.price=BigDecimal.TEN;
        var rows=List.of(output,bom);
        CooperationService.calculate(process,head,rows);
        assertEquals(new BigDecimal("10.00000017"),head.totalAmount);
        assertEquals(output.quantity,head.totalQuantity);
        output.price=null;
        CooperationService.calculate(process,head,rows);
        assertNull(head.totalAmount);
        assertNull(output.amount);
        assertThrows(BusinessException.class,()->CooperationService.calculate(process,head,List.of(bom)));
        head.dueDate=head.date.minusDays(1);
        assertThrows(BusinessException.class,()->CooperationService.calculate(process,head,rows));
    }

    /** 核销允许纯损耗 -> 零合计、负数和向普通退料提交损耗均拒绝。 */
    @Test
    void lossOnlyDoesNotBecomeQuantityOrPrice() {
        var head = new CooperationDocument();
        head.sourceId=1L;
        head.date=LocalDate.of(2026,12,28);
        head.warehouseId=3L;
        var row = new CooperationLine();
        row.materialId=4L;
        row.sourceLineId=5L;
        row.quantity=BigDecimal.ZERO;
        row.lineType="OUTPUT";
        row.lossQuantity=new BigDecimal("0.00000011");
        CooperationService.calculate(consume,head,List.of(row));
        assertEquals(row.lossQuantity,head.totalQuantity);
        assertNull(head.totalAmount);
        assertThrows(BusinessException.class,()->CooperationService.calculate(refund,head,List.of(row)));
        row.lossQuantity=BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->CooperationService.calculate(consume,head,List.of(row)));
        row.quantity=BigDecimal.TEN;
        row.lossQuantity=BigDecimal.ONE.negate();
        assertThrows(BusinessException.class,()->CooperationService.calculate(consume,head,List.of(row)));
    }

    @Test
    void rejectUnsupportedScaleAndForgedReferences() {
        assertThrows(BusinessException.class,()->CooperationService.parse(BigDecimal.class,"1.234567891","price"));
        assertThrows(BusinessException.class,()->CooperationService.parse(Long.class,"0","sourceId"));
        assertThrows(BusinessException.class,()->CooperationService.parse(LocalDate.class,"2026-02-29","date"));
    }
}
