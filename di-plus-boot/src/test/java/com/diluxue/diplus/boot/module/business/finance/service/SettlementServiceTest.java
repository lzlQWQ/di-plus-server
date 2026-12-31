package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAllocation;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.dao.SettlementLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.SettlementLine;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.SettlementUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.SettlementVO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 结算行状态、精度和反向占用。 */
class SettlementServiceTest {
    private static final SettlementUpdateDTO INPUT = new SettlementUpdateDTO(1L, 3, List.of(2L), null, null, null);

    /** 走完整服务入口，使用两条不同批次的出库行，DAO 仅在内存中保留当前快照。 */
    @Nested
    class Batch {
        /** 故意倒序勾选以验证按原单行键处理，不按请求下标匹配金额。 */
        private final SettlementUpdateDTO both = new SettlementUpdateDTO(1L, 3, List.of(3L, 2L), null, null, null);
        /** 当前版本随状态流转更新，历史版本不再参加占用判断。 */
        private final List<SettlementLine> current = new ArrayList<>();
        private final StockService stock = mock(StockService.class);
        private final StockReferences stockRefs = mock(StockReferences.class);
        private final StockDocumentDao stockDocs = mock(StockDocumentDao.class);
        private final StockLineDao stockRows = mock(StockLineDao.class);
        private final SettlementLineDao states = mock(SettlementLineDao.class);
        private final FinanceLineDao finance = mock(FinanceLineDao.class);
        private final BizNoUtil numbers = mock(BizNoUtil.class);
        private final CooperationService cooperation = mock(CooperationService.class);
        private final CooperationReferences refs = mock(CooperationReferences.class);
        private final CooperationAllocation allocation = mock(CooperationAllocation.class);
        private final CooperationDocumentDao docs = mock(CooperationDocumentDao.class);
        private final CooperationLineDao lines = mock(CooperationLineDao.class);
        private final FieldAccess fields = mock(FieldAccess.class);
        private SettlementService service;

        /** 执行流程：初始化实体元数据 -> 配置本人范围和出库单 -> 模拟当前行更新及快照写入。 */
        @BeforeEach
        void sources() {
            // 使用真实范围增强器和条件构造器，避免绕过 SQL 权限列检测。
            var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "settlement-batch");
            for (var type : List.of(StockDocument.class, StockLine.class, SettlementLine.class,
                    CooperationDocument.class, CooperationLine.class)) {
                TableInfoHelper.initTableInfo(metadata, type);
            }
            // 只授权当前人及本项依赖的外协来源。
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of()));
            RequestUtil.setRequestUser(mock(RequestUser.class));
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("cooperation:settle:query", "cooperation:process:query", "cooperation:processin:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            // 锁定单头后返回两条可以独立复核权限的批次。
            var head = new StockDocument();
            head.id = 1L;
            head.version = 3;
            head.status = "POSTED";
            head.number = "SALE01";
            head.customerId = 4L;
            head.warehouseId = 5L;
            when(stockDocs.selectOne(any())).thenReturn(head);
            when(stock.authorized(any(), anyString())).thenReturn(true);
            when(stockRefs.canSeeWarehouse(5L)).thenReturn(true);
            when(stockRefs.label(any(), eq("customerId"), eq(4L))).thenReturn("客户");
            when(stockRefs.canSeeLot(anyLong())).thenReturn(true);
            when(stockRows.selectList(any())).thenReturn(List.of(shippingLine(2L, "10.005"), shippingLine(3L, "8.334")));
            // 两次查询当前行时返回同一组快照，替换后再查询能看到新状态。
            when(states.selectList(any())).thenAnswer(call -> List.copyOf(current));
            when(states.selectCount(any())).thenAnswer(call -> (long) current.size());
            when(states.update(any(SettlementLine.class), any())).thenReturn(1);
            when(states.insert(any(SettlementLine.class))).thenAnswer(call -> {
                // 按稳定原行替换当前记录，模拟快照索引。
                SettlementLine next = call.getArgument(0);
                next.id = next.lineId + 100;
                current.removeIf(old -> old.lineId.equals(next.lineId));
                current.add(next);
                return 1;
            });
            // 仅模拟业务编号生成，不访问 Redis。
            when(numbers.generateOrderNo(BizOrderTypeEnum.FINANCE_DISPATCH_SETTLE)).thenReturn("CJ01");
            service = new SettlementService(states, finance, stock, stockRefs, stockDocs, stockRows, cooperation,
                    refs, allocation, docs, lines, fields, new DataScopeOperations(resolver), numbers);
        }

        /** 测试结束 -> 移除当前线程的用户和权限，防止污染其他用例。 */
        @AfterEach
        void release() {
            RequestUtil.remove();
        }

        /** 按行创建独立批次 -> 保留分以下的出库精度，交给服务折算。 */
        private StockLine shippingLine(Long id, String amount) {
            // 测试用行键和批次一一对应，便于单独撤权。
            var item = new StockLine();
            item.id = id;
            item.documentId = 1L;
            item.lotId = id + 10;
            item.sequence = id.intValue() - 1;
            item.amount = new BigDecimal(amount);
            return item;
        }

        /** 批转 -> 拒绝漏选与跨号 -> 整批财审 -> 对账占用拦截 -> 释放并撤审取消。 */
        @Test
        void transferThenReviewAndReleaseAsOneNumber() {
            // 同一结算号下两条有效行分别按分入账，不能串行或合并舍入。
            assertEquals("1", service.update(true, "transferSettlement", both));
            assertEquals(List.of("CJ01", "CJ01"), current.stream().map(SettlementLine::getNumber).toList());
            assertEquals(List.of("10.01", "8.33"), current.stream().map(row -> row.amount.toPlainString()).toList());
            verify(numbers).generateOrderNo(BizOrderTypeEnum.FINANCE_DISPATCH_SETTLE);
            // 漏选和跨结算号均不能财审，已转行也禁止原单冲销。
            assertThrows(BusinessException.class, () -> service.update(true, "reviewSettlement", INPUT));
            current.getLast().number = "CJ02";
            assertThrows(BusinessException.class, () -> service.update(true, "reviewSettlement", both));
            current.getLast().number = "CJ01";
            assertThrows(BusinessException.class, () -> service.guard("SALE", both.lineIds(), false));
            verify(states, never()).update(any(SettlementLine.class), any());
            // 财审后才允许对账，一条被占用就阻止整张结算单撤审。
            service.update(true, "reviewSettlement", both);
            assertTrue(current.stream().allMatch(SettlementService::available));
            when(finance.allocations("SALE", both.lineIds(), null)).thenReturn(List.of(new FinanceLine())).thenReturn(List.of());
            assertThrows(BusinessException.class, () -> service.update(true, "unreviewSettlement", both));
            assertTrue(current.stream().allMatch(row -> "REVIEWED".equals(row.status)));
            // 释放对账后反向操作，原单可冲销但仍须保留稳定历史行。
            service.update(true, "unreviewSettlement", both);
            service.update(true, "cancelSettlement", both);
            service.guard("SALE", both.lineIds(), false);
            assertThrows(BusinessException.class, () -> service.guard("SALE", both.lineIds(), true));
            verify(stock, times(4)).recordSettlement(any(), anyString());
        }

        /** 出库批次可见仍须核对制单和规格。最后一行权限变化时不发号、不写首行。 */
        @Test
        void shipmentCannotSettleHiddenMpsOrSku() {
            // 两笔真实来源，末行额外关联制单和规格。
            var linked = shippingLine(3L, "8.334");
            linked.skuId = 73L;
            linked.mpsLineId = 74L;
            when(stockRows.selectList(any())).thenReturn(List.of(shippingLine(2L, "10.005"), linked));
            when(stockRefs.label(any(), eq("skuId"), eq(73L))).thenReturn("授权规格");
            when(stockRefs.label(any(), eq("mpsLineId"), eq(74L))).thenReturn("授权制单");
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            when(stockRefs.canSeeDimension(any(), eq(linked), eq("skuId"))).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            when(stockRefs.canSeeDimension(any(), eq(linked), eq("mpsLineId"))).thenReturn(true);
            when(stockRefs.label(any(), eq("mpsLineId"), eq(74L))).thenReturn(null);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            verifyNoInteractions(numbers);
            verify(states, never()).insert(any(SettlementLine.class));
            verify(stock, never()).recordSettlement(any(), anyString());
        }

        /** 正常首行 + 末行无权、已关闭或金额溢出 -> 逐次拒绝，均不应发号和写库。 */
        @Test
        void invalidSecondLineNeverIssuesNumberOrWritesFirstLine() {
            // 原批次失权使选择不完整。
            when(stockRefs.canSeeLot(13L)).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            when(stockRefs.canSeeLot(13L)).thenReturn(true);
            // 整批最后一行已经关闭，不能先占用一个新号或先写第一行。
            var closed = new SettlementLine();
            closed.lineId = 3L;
            closed.sourceType = "SALE";
            closed.status = "CLOSED";
            closed.amount = BigDecimal.ONE;
            current.add(closed);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            current.clear();
            // 末行金额超过快照精度，也应在占号前发现。
            when(stockRows.selectList(any())).thenReturn(List.of(shippingLine(2L, "5"), shippingLine(3L, "1000000000000000000")));
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", both));
            verifyNoInteractions(numbers);
            verify(states, never()).insert(any(SettlementLine.class));
            verify(stock, never()).recordSettlement(any(), anyString());
        }

        /** 锁内最后一个批次仍可读，但此时会话失效，整批不得先占号或写首行。 */
        @Test
        void expiredSessionAfterReadingLastLotStopsBeforeNumberAndSnapshots() {
            var expired = new BusinessException("会话失效");
            when(stockRefs.canSeeLot(13L)).thenAnswer(call -> {
                // 只在读取末行后失效，避免仅靠入口校验通过测试。
                RequestUtil.setSessionVerifier(() -> { throw expired; });
                return true;
            });
            assertSame(expired, assertThrows(BusinessException.class,
                    () -> service.update(true, "transferSettlement", both)));
            verify(finance).allocations("SALE", both.lineIds(), null);
            verifyNoInteractions(numbers);
            verify(states, never()).update(any(SettlementLine.class), any());
            verify(states, never()).insert(any(SettlementLine.class));
            verify(stock, never()).recordSettlement(any(), anyString());
        }

        /** 通过真实事务拦截器 -> 首行插入成功、末行写失败 -> 同一事务必须回滚且不推进原单。 */
        @Test
        void failedSecondSnapshotRollsBackOuterSettlementTransaction() {
            // 模拟事务管理器，不连接数据库。检验代理实际使用的事务声明和回滚分支。
            var tx = mock(PlatformTransactionManager.class);
            var status = mock(TransactionStatus.class);
            when(tx.getTransaction(any())).thenReturn(status);
            var factory = new ProxyFactory(service);
            factory.addAdvice(new TransactionInterceptor(tx, new AnnotationTransactionAttributeSource()));
            var proxy = (SettlementService) factory.getProxy();
            doReturn(1, 0).when(states).insert(any(SettlementLine.class));
            assertThrows(BusinessException.class, () -> proxy.update(true, "transferSettlement", both));
            var order = inOrder(tx, numbers, states);
            order.verify(tx).getTransaction(any());
            order.verify(numbers).generateOrderNo(BizOrderTypeEnum.FINANCE_DISPATCH_SETTLE);
            order.verify(states, times(2)).insert(any(SettlementLine.class));
            order.verify(tx).rollback(status);
            verify(tx, never()).commit(any());
            verify(stock, never()).recordSettlement(any(), anyString());
        }

        /** 锁定原单并检查版本 -> 模拟快照更新未命中 -> 拒绝替换并停止原单审计。 */
        @Test
        void staleSnapshotCannotBeReplaced() {
            // 尚未落库的旧版本请求在发号前拒绝。
            var stale = new SettlementUpdateDTO(1L, 2, both.lineIds(), null, null, null);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", stale));
            verifyNoInteractions(numbers);
            // 批转之后再模拟首行旧状态已失效，替换条件应限定单据、来源、状态和当前行。
            service.update(true, "transferSettlement", both);
            when(states.update(any(SettlementLine.class), any())).thenReturn(0);
            assertThrows(BusinessException.class, () -> service.update(true, "reviewSettlement", both));
            verify(states).update(argThat(snapshot -> Integer.valueOf(0).equals(snapshot.version)), argThat(where -> {
                // 版本条件由 MP 拦截器在真实执行时追加，此处只核对业务条件。
                var sql = where.getSqlSegment();
                return sql.contains("source_type") && sql.contains("status") && sql.contains("current_flag")
                        && sql.contains("document_id") && sql.contains("line_id");
            }));
            // 只有前一次批转的两条快照保留，财审动作未写入。
            verify(states, times(2)).insert(any(SettlementLine.class));
            verify(stock, never()).recordSettlement(any(), eq("reviewSettlement"));
        }

        /** 已财审 -> 登记内部支付 -> 冲销 -> 撤审 -> 取消，核销占用仅在取消时释放。 */
        @Test
        void paymentReversalDoesNotFreeConsumptionOrReleaseSourceEarly() {
            // 构造完整链路中的同一外协原行，反向操作须逐次保留原扣费。
            var state = SettlementService.transition(false, "generateFee", new SettlementVO.Row(2L, 1, "30.00", "OPEN", null,
                    "30.00", null, null, null, null, null), new SettlementUpdateDTO(1L, 3, List.of(2L), 9L, 4, null), BigDecimal.TEN);
            state.id = 91L;
            current.add(state);
            // 除取消动作外，每个新快照都应继续占用同一核销单。
            for (String action : List.of("reviewSettlement", "paySettlement", "reversePayment", "unreviewSettlement", "cancelSettlement")) {
                // 按上一版本的金额和状态生成转移，调用真实快照保存逻辑。
                var prior = current.getFirst();
                var visible = new SettlementVO.Row(2L, 1, "30.00", prior.status, "WX01", prior.amount.toPlainString(),
                        prior.fee.toPlainString(), prior.delta.toPlainString(), prior.payment.toPlainString(), "核销", "9");
                var next = SettlementService.transition(false, action, visible, INPUT, null);
                ReflectionTestUtils.invokeMethod(service, "save", prior, next);
                // 冲销登记只清支付额，不能同时移除实耗扣费。
                boolean cancelled = "cancelSettlement".equals(action);
                assertEquals(cancelled ? null : Long.valueOf(9L), next.consumptionId);
                assertEquals(cancelled ? "30.00" : "20.00", next.amount.toPlainString());
                assertEquals("paySettlement".equals(action) ? "20.00" : "0", next.payment.toPlainString());
                when(states.exists(any())).thenReturn(next.consumptionId != null);
                if (cancelled) service.guardConsumption(9L);
                else assertThrows(BusinessException.class, () -> service.guardConsumption(9L));
            }
        }

        /**
         * 结算历史单键不能直接取快照。执行流程：复核加工单、领料和核销行 -> 管理端回显真实键 ->
         * 开放应用只保留旧标签，核销仓库撤权后整行隐藏。
         */
        @Test
        void consumptionIdentityComesFromTheAuthorizedChargeOnly() {
            // 只开领面料和核销权限，不给生成扣费权限，候选为空时也应显示已产生的核销行。
            var grants = new UserPermission();
            grants.setPermissionList(List.of("cooperation:settle:query", "cooperation:processin:query", "cooperation:process:query",
                    "cooperation:consume:query", "cooperation:fabricpick:query"));
            RequestUtil.setPermissionSource(() -> grants);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            when(cooperation.authorized(any(), anyString())).thenReturn(true);
            when(refs.canSeeWarehouse(7L)).thenReturn(true);
            when(refs.canSeeWarehouse(8L)).thenReturn(true);
            when(refs.label(any(), eq("factoryId"), eq(5L))).thenReturn("工厂");
            when(allocation.label(any(), anyString(), anyLong())).thenReturn("原行");
            // 分离结算、入库和加工单的主键。
            var doc = new CooperationDocument();
            doc.id = 1L;
            doc.status = "POSTED";
            doc.sourceId = 2L;
            var receipt = new CooperationDocument();
            receipt.id = 2L;
            receipt.status = "POSTED";
            receipt.sourceId = 3L;
            receipt.warehouseId = 7L;
            var order = new CooperationDocument();
            order.id = 3L;
            order.factoryId = 5L;
            when(docs.selectOne(any())).thenReturn(doc, receipt, order, doc, receipt, order, doc, receipt, order);
            // 领料与核销使用另一仓库，第三次只撤销该仓权限。
            var pick = new CooperationDocument();
            pick.id = 90L;
            pick.warehouseId = 8L;
            var used = new CooperationDocument();
            used.id = 9007199254740993123L;
            used.number = "HX01";
            used.sourceId = pick.id;
            used.warehouseId = 8L;
            when(docs.selectList(any())).thenReturn(List.of(used), List.of(pick), List.of(used), List.of(pick), List.of(used));
            // 实际核销费只能由已授权领料原行的价格计算。
            var item = new CooperationLine();
            item.id = 11L;
            item.documentId = doc.id;
            item.sourceLineId = 12L;
            item.amount = BigDecimal.TEN;
            var material = new CooperationLine();
            material.id = 19L;
            material.documentId = pick.id;
            material.price = BigDecimal.ONE;
            var consumption = new CooperationLine();
            consumption.documentId = used.id;
            consumption.sourceLineId = material.id;
            consumption.quantity = BigDecimal.ONE;
            when(lines.selectList(any())).thenReturn(List.of(item), List.of(material), List.of(consumption),
                    List.of(item), List.of(material), List.of(consumption), List.of(item));
            // 历史快照的单号与核销单号不同，不能据此查找来源。
            var state = new SettlementLine();
            state.documentId = doc.id;
            state.lineId = item.id;
            state.sourceType = "COOP";
            state.status = "REVIEWED";
            state.number = "JS01";
            state.consumptionId = used.id;
            state.fee = BigDecimal.ONE;
            state.delta = BigDecimal.ZERO;
            state.amount = new BigDecimal("9.00");
            current.add(state);
            // 主键精确回显，核销候选仍为空。
            var detail = service.detail(false, doc.id);
            assertTrue(detail.consumptions().isEmpty());
            assertEquals("HX01", detail.rows().getFirst().consumption());
            assertEquals("9007199254740993123", detail.rows().getFirst().consumptionId());
            // 应用不增加主键，撤销上游范围后历史快照也不再回显。
            RequestUtil.setOpenAccount(7L);
            var existing = service.detail(false, doc.id).rows().getFirst();
            assertEquals("HX01", existing.consumption());
            assertNull(existing.consumptionId());
            RequestUtil.setOpenAccount(null);
            when(refs.canSeeWarehouse(8L)).thenReturn(false);
            assertTrue(service.detail(false, doc.id).rows().isEmpty());
        }

        /** 已财审两行 -> 零净额行阻止整批登记 -> 正额登记 -> 对账占用和支付列撤权均禁止冲销。 */
        @Test
        void internalRegistrationChecksEveryLineAndRechecksAuthorityOnReversal() {
            // 已过账的外协结算、入库与原加工单只沿同一工厂链路投影。
            var settlement = new CooperationDocument();
            settlement.id = 1L;
            settlement.status = "POSTED";
            settlement.number = "WX01";
            settlement.version = 3;
            settlement.sourceId = 5L;
            var receipt = new CooperationDocument();
            receipt.id = 5L;
            receipt.status = "POSTED";
            receipt.sourceId = 6L;
            receipt.warehouseId = 7L;
            var order = new CooperationDocument();
            order.id = 6L;
            order.factoryId = 8L;
            when(cooperation.authorized(any(), anyString())).thenReturn(true);
            when(refs.canSeeWarehouse(7L)).thenReturn(true);
            when(refs.label(any(), eq("factoryId"), eq(8L))).thenReturn("加工厂");
            when(allocation.label(any(), anyString(), anyLong())).thenReturn("授权来源");
            when(fields.canView("cooperationSettle", "settlementPayment")).thenReturn(true);
            // 第二行先模拟结算净额为零，支付时不能仅登记第一行。
            var rows = new ArrayList<CooperationLine>();
            for (Long id : both.lineIds()) {
                // 每行有独立入库来源，原金额与当前快照一致。
                var item = new CooperationLine();
                item.id = id;
                item.documentId = 1L;
                item.sourceLineId = id + 20;
                item.amount = rows.isEmpty() ? BigDecimal.TEN : BigDecimal.ZERO;
                rows.add(item);
                // 测试从原单已财审状态开始。
                var reviewed = SettlementService.transition(false, "reviewSettlement",
                        new SettlementVO.Row(id, 1, item.amount.toPlainString(), "OPEN", null, item.amount.toPlainString(),
                                null, null, null, null, null), both, null);
                reviewed.id = id + 100;
                current.add(reviewed);
            }
            when(lines.selectList(any())).thenReturn(rows);
            // 每个操作均依次读取同一结算、入库和加工单，不从上一请求沿用授权。
            when(docs.selectOne(any())).thenReturn(settlement, receipt, order, settlement, receipt, order,
                    settlement, receipt, order, settlement, receipt, order, settlement, receipt, order);
            assertThrows(BusinessException.class, () -> service.update(false, "paySettlement", both));
            verify(states, never()).insert(any(SettlementLine.class));
            // 重建正额来源，支付后无法重复用于应付对账。
            rows.getLast().amount = BigDecimal.ONE;
            current.getLast().amount = BigDecimal.ONE;
            service.update(false, "paySettlement", both);
            assertEquals(List.of("10.00", "1.00"), current.stream().map(row -> row.payment.toPlainString()).toList());
            assertTrue(current.stream().noneMatch(SettlementService::available));
            // 对账占用或字段权限缺失时，支付仍保留，原单不得冲销。
            when(finance.allocations("COOP", both.lineIds(), null)).thenReturn(List.of(new FinanceLine())).thenReturn(List.of());
            assertThrows(BusinessException.class, () -> service.update(false, "reversePayment", both));
            when(fields.canView("cooperationSettle", "settlementPayment")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.update(false, "reversePayment", both));
            assertThrows(BusinessException.class, () -> service.guard("COOP", both.lineIds(), false));
            // 恢复授权后冲销内部登记，保留已财审状态。
            when(fields.canView("cooperationSettle", "settlementPayment")).thenReturn(true);
            service.update(false, "reversePayment", both);
            assertTrue(current.stream().allMatch(row -> "REVIEWED".equals(row.status) && row.payment.signum() == 0));
            verify(cooperation, times(2)).recordSettlement(any(), anyString());
        }
    }

    /** 真实范围增强器必须允许来源查询通过，且在数据库无匹配行时仍不允许动作继续。 */
    @Test
    void sourceLocksPreserveSelfScopeForTransferReviewAndConsumption() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "settlement");
        TableInfoHelper.initTableInfo(metadata, StockDocument.class);
        TableInfoHelper.initTableInfo(metadata, CooperationDocument.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of()));
        var stock = mock(StockService.class);
        var cooperation = mock(CooperationService.class);
        var stockDocs = mock(StockDocumentDao.class);
        var docs = mock(CooperationDocumentDao.class);
        when(stock.authorized(any(), anyString())).thenReturn(true);
        when(cooperation.authorized(any(), anyString())).thenReturn(true);
        var service = new SettlementService(null, null, stock, null, stockDocs, null, cooperation, null,
                null, docs, null, null, new DataScopeOperations(resolver), null);
        try {
            RequestUtil.setRequestUser(mock(RequestUser.class));
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("cooperation:settle:query", "cooperation:consume:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", INPUT));
            assertThrows(BusinessException.class, () -> service.update(false, "reviewSettlement", INPUT));
            assertEquals(Map.of(), ReflectionTestUtils.invokeMethod(service, "consumptions", List.of(4L), 1L, true));
            verify(stockDocs).selectOne(argThat(q -> lockedSelf(q.getSqlSegment())));
            verify(docs).selectOne(argThat(q -> lockedSelf(q.getSqlSegment())));
            verify(docs).selectList(argThat(q -> lockedSelf(q.getSqlSegment())));
            verifyNoInteractionsExceptQueries(stock, cooperation);
        } finally {
            RequestUtil.remove();
        }
    }

    private static boolean lockedSelf(String sql) {
        return sql.contains("create_by") && sql.contains("kind") && sql.endsWith("FOR UPDATE");
    }

    private static void verifyNoInteractionsExceptQueries(StockService stock, CooperationService cooperation) {
        verify(stock, never()).recordSettlement(any(), any());
        verify(cooperation, never()).recordSettlement(any(), any());
    }

    /** 原始金额、上次扣费和上次差额保持独立。 */
    private SettlementVO.Row row(String status) {
        return new SettlementVO.Row(2L, 1, "100.00", status, "CJ", "88.00", "10.00", "-2.00", "0", "核销", null);
    }

    @Test
    void usesActualConsumptionWithoutLossAtExactIssuePrice() {
        var source = new CooperationLine();
        source.documentId = 9L;
        source.price = new BigDecimal("3.335");
        var item = new CooperationLine();
        item.sourceLineId = 5L;
        item.quantity = new BigDecimal("3");
        item.lossQuantity = new BigDecimal("17");
        var rows = Map.of(item.sourceLineId, source);
        assertEquals(new BigDecimal("10.01"), SettlementService.charge(List.of(item), rows, 9L));
        assertNull(SettlementService.charge(List.of(item), rows, 8L));
        source.price = null;
        assertNull(SettlementService.charge(List.of(item), rows, 9L));
    }

    @Test
    void shippingBlocksClosedAndUnreviewedThenAllowsReview() {
        var closed = SettlementService.transition(true, "closeSettlement", row("OPEN"), INPUT, null);
        assertFalse(SettlementService.available(closed));
        assertThrows(BusinessException.class, () -> SettlementService.transition(true, "transferSettlement", row("CLOSED"), INPUT, null));
        assertThrows(BusinessException.class, () -> SettlementService.transition(true, "reviewSettlement", row("OPEN"), INPUT, null));
        assertTrue(SettlementService.available(SettlementService.transition(true, "reviewSettlement", row("PENDING"), INPUT, null)));
        assertFalse(SettlementService.available(SettlementService.transition(true, "unreviewSettlement", row("REVIEWED"), INPUT, null)));
    }

    @Test
    void adjustmentReopensReviewWithoutChangingBase() {
        var adjust = new SettlementUpdateDTO(1L, 3, List.of(2L), null, null, new BigDecimal("-1.35"));
        var current = SettlementService.transition(false, "adjustSettlement", row("REVIEWED"), adjust, null);
        assertEquals("88.65", current.amount.toPlainString());
        assertFalse(SettlementService.available(current));
        var released = SettlementService.transition(false, "cancelSettlement", row("PENDING"), INPUT, null);
        assertEquals("100.00", released.amount.toPlainString());
        assertEquals(BigDecimal.TEN, SettlementService.effective(released, BigDecimal.TEN));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "adjustSettlement", row("PAID"), adjust, null));
    }

    @Test
    void internalPaymentIsExclusiveAndReversible() {
        var paid = SettlementService.transition(false, "paySettlement", row("REVIEWED"), INPUT, null);
        assertEquals(new BigDecimal("88.00"), paid.payment);
        assertFalse(SettlementService.available(paid));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "paySettlement", row("PAID"), INPUT, null));
        var reversed = SettlementService.transition(false, "reversePayment", row("PAID"), INPUT, null);
        assertEquals(0, reversed.payment.signum());
        assertTrue(SettlementService.available(reversed));
    }

    @Test
    void rejectsMixedPayloadAndDuplicateCharges() {
        var fee = new SettlementUpdateDTO(1L, 3, List.of(2L), 9L, 4, null);
        var repeated = new SettlementUpdateDTO(1L, 3, List.of(2L, 2L), null, null, null);
        assertThrows(BusinessException.class, () -> SettlementService.validate(false, "generateFee",
                new SettlementUpdateDTO(1L, 3, List.of(2L), 9L, null, null)));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "reviewSettlement", fee));
        assertThrows(BusinessException.class, () -> SettlementService.validate(false, "generateFee", INPUT));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "paySettlement", INPUT));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "transferSettlement", repeated));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "generateFee", row("PENDING"), fee, BigDecimal.TEN));
        var original = new SettlementVO.Row(2L, 1, "30.00", "OPEN", null, "30.00", null, null, null, null, null);
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "generateFee", original, fee, new BigDecimal("30.01")));
        assertEquals("20.00", SettlementService.transition(false, "generateFee", original, fee, BigDecimal.TEN).amount.toPlainString());
    }
}
