package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.material;
import static java.math.BigDecimal.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用料转采购校验。覆盖重复行、净领料、来源权限、互斥占用及计量单位。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class ProcessingServiceTest {
    /** 真实范围组件组合部门条件 -> 服务端追加共享锁 -> 面辅料转单均成功。 */
    @Test
    void scopedMaterialQueriesAppendSharedLockAfterAccessChecks() {
        // 建立实际的 MP 实体列映射，避免模拟范围组件漏检原始 SQL 片段。
        for (var type : List.of(MaterialItemEntity.class, CooperationLine.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
        // 菜单授权放行，档案始终限定部门 12。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 9L, List.of(12L)));
            // 加工单已审核，关联原料行容量足够，关联单据当前无占用。
            var cooperation = mock(CooperationService.class);
            when(cooperation.authorized(any(), anyString())).thenReturn(true);
            var head = new CooperationDocument();
            head.status = "APPROVED";
            when(cooperation.read(material, 10L, true, false)).thenReturn(head);
            var source = new CooperationLine();
            source.id = 1L;
            source.documentId = 10L;
            source.lineType = "BOM";
            source.materialId = 91L;
            source.spec = "150cm";
            source.quantity = TEN;
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            // 查到的单位必须与采购单录入一致。
            var dictionaries = mock(DictDataDao.class);
            when(dictionaries.lockActiveLabel("product_unit", 27L)).thenReturn("米");
            var materialItem = new MaterialItemEntity();
            materialItem.setId(91L);
            materialItem.setPurchaseUnitId(27L);
            var materials = mock(MaterialItemDao.class);
            when(materials.selectList(any())).thenAnswer(invocation -> {
                // 既验证部门限制保留，也验证共享锁位于查询末尾。
                LambdaQueryWrapper<MaterialItemEntity> query = invocation.getArgument(0);
                assertTrue(query.getSqlSegment().contains("department_id"));
                assertTrue(query.getSqlSegment().endsWith("FOR SHARE"));
                return List.of(materialItem);
            });
            for (var kind : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
                // 查归属、锁后查原料，最后一次查询领料子单返回空。
                var lines = mock(CooperationLineDao.class);
                when(lines.selectList(any())).thenReturn(List.of(source)).thenReturn(List.of(source)).thenReturn(List.of());
                var processing = new ProcessingService(cooperation, mock(CooperationDocumentDao.class), lines,
                        null, fields, null, new DataScopeOperations(resolver), materials, dictionaries, mock(NoticeService.class), null, null);
                processing.reserve(kind, null, List.of(raw(1L, ONE)), List.of());
            }
            verify(materials, times(2)).selectList(any());
        } finally {
            // 防止测试账户泄漏给其他用例。
            RequestUtil.remove();
        }
    }

    /** 以加工原料行绑定采购明细 -> 填写未换算的采购单位和规格。 */
    private static OrderLineEntity raw(Long key, BigDecimal quantity) {
        // 两条同料同规格原料仍按各自加工行主键追溯。
        var row = new OrderLineEntity();
        row.setProcessingLineId(key);
        row.setItemId(91L);
        row.setSpec("150cm");
        row.setUnitName("米");
        row.setQuantity(quantity);
        return row;
    }

    /** 同行拆分采购 -> 合并草稿 -> 扣净领用和已购 -> 不足时可用量归零。 */
    @Test
    void sumsSplitRowsAndSubtractsNetIssues() {
        // 同一来源两次采购合并，另一行不应混入。
        var totals = ProcessingService.totals(List.of(raw(1L, ONE), raw(1L, TWO), raw(2L, TEN)));
        assertEquals(BigDecimal.valueOf(3), totals.get(1L));
        assertEquals(TEN, totals.get(2L));
        // 计划十米，领四退一已购三，剩余四米。
        assertEquals(BigDecimal.valueOf(4), ProcessingService.available(TEN, BigDecimal.valueOf(4), ZERO, ONE, totals.get(1L)));
        assertEquals(TWO, ProcessingService.available(TEN, BigDecimal.valueOf(4), TWO, ONE, totals.get(1L)));
        assertEquals(ZERO, ProcessingService.available(TEN, TWO, ZERO, ZERO, totals.get(2L)));
        assertEquals(TEN, ProcessingService.available(TEN, ZERO, ZERO, ONE, ZERO));
    }

    /** 正常转单 -> 依次篡改来源、单位、规格、物料及行类型 -> 所有错误组合均拒绝。 */
    @Test
    void rejectsOtherSourcesAndSubstitutions() {
        // 审核原料快照保留规格和档案主键。
        var source = new CooperationLine();
        source.materialId = 91L;
        source.spec = "150cm";
        source.lineType = "BOM";
        // 对同一条采购逐项篡改字段，验证每个校验独立生效。
        var row = raw(1L, ONE);
        ProcessingService.validateBinding(row, source, "米");
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "码"));
        row.setRequisitionLineId(77L);
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "米"));
        row.setRequisitionLineId(null);
        row.setSourceOrderId(11L);
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "米"));
        row.setSourceOrderId(null);
        row.setSpec("140cm");
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "米"));
        source.spec = "140cm";
        row.setItemId(92L);
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "米"));
        row.setItemId(91L);
        source.lineType = "OUTPUT";
        assertThrows(BusinessException.class, () -> ProcessingService.validateBinding(row, source, "米"));
    }

    /** 采购作废 -> 原加工单反审 -> 不允许换料或删除已绑定行。 */
    @Test
    void preservesRowsBoundToCancelledPurchases() {
        // 锁定的原料行为历史采购的追溯依据。
        var before = new CooperationLine();
        before.id = 80L;
        before.materialId = 91L;
        before.lineType = "BOM";
        ProcessingService.protectSources(List.of(before), List.of(before));
        assertThrows(BusinessException.class, () -> ProcessingService.protectSources(List.of(before), List.of()));
        // 替换物料，即使行号相同也必须拒绝。
        var after = new CooperationLine();
        after.id = before.id;
        after.lineType = before.lineType;
        after.materialId = 92L;
        assertThrows(BusinessException.class, () -> ProcessingService.protectSources(List.of(before), List.of(after)));
    }

    /** 无来源字段查看权 -> 明细清除来源键和单号 -> 非采购入口不能构造转单。 */
    @Test
    void hiddenSourceHasNoIdentifierOrLabel() {
        // 默认无字段权限，若继续访问来源会导致测试失败。
        var service = new ProcessingService(null, null, null, null, mock(FieldAccess.class), null, null, null, null, null, null, null);
        // 客户端不应拿到未经复核的单号和来源键。
        var row = new OrderLineVO();
        row.setProcessingLineId(91L);
        row.setProcessingNo("旧缓存");
        service.decorate(Map.of(87L, List.of(row)));
        assertNull(row.getProcessingLineId());
        assertNull(row.getProcessingNo());
        // 强行向申购、生产订单发起转单，必须在读任何来源前失败。
        for (var kind : List.of(OrderKind.FABRIC_REQUISITION, OrderKind.ACCESSORY_REQUISITION, OrderKind.PRODUCTION_ORDER)) {
            assertThrows(BusinessException.class, () -> service.reserve(kind, null, List.of(raw(1L, ONE)), List.of()));
        }
    }

    /** 只有转单权限 -> 缺失进度授权 -> 直接采购及恢复均拒绝。 */
    @Test
    void progressPermissionAlsoAppliesToDirectPurchases() {
        // 保留独立转单权限，但不授予查看进度。
        var service = mock(CooperationService.class);
        doThrow(BusinessException.class).when(service).require(material, "progress");
        // 直接 API 和作废恢复使用相同的权限交集。
        var processing = new ProcessingService(service, null, null, null, null, null, null, null, null, null, null, null);
        assertThrows(BusinessException.class, () -> processing.reserve(OrderKind.FABRIC_PURCHASE, null, List.of(raw(1L, ONE)), List.of()));
        assertThrows(BusinessException.class, () -> processing.reserve(OrderKind.FABRIC_PURCHASE, 8L, List.of(raw(1L, ONE)), List.of()));
        verify(service, times(2)).require(material, "purchase");
    }

    /** 隐藏物料 -> 不推断面辅料 -> 不查询采购或库存。 */
    @Test
    void progressDoesNotRestoreHiddenMaterials() {
        // 详情仅保留主键，来源被档案范围裁剪。
        var service = mock(CooperationService.class);
        var row = new HashMap<String, Object>();
        row.put("id", "1");
        when(service.detail(material, 1L)).thenReturn(Map.of("status", "APPROVED", "lines", List.of(row)));
        // 没有合法物料时，其他业务的用量不应读取。
        var documents = mock(CooperationDocumentDao.class);
        new ProcessingService(service, documents, null, null, null, null, null, null, null, null, null, null).progress(1L);
        verify(service).require(material, "progress");
        verifyNoInteractions(documents);
        assertEquals(Map.of("id", "1"), row);
    }

    /** 先按状态和明细权限裁剪 -> 草稿、作废和失权均不提供进度。 */
    @Test
    void progressRequiresApprovedSourceAndVisibleDetails() {
        // 只有查询与进度动作，不代表任意状态都可查询。
        var service = mock(CooperationService.class);
        when(service.detail(material, 1L)).thenReturn(Map.of("status", "DRAFT", "lines", List.of()));
        when(service.detail(material, 2L)).thenReturn(Map.of("status", "VOID", "lines", List.of()));
        when(service.detail(material, 3L)).thenReturn(Map.of("status", "APPROVED"));
        // 逐项核验直接 API 调用。
        var processing = new ProcessingService(service, null, null, null, null, null, null, null, null, null, null, null);
        for (long id : List.of(1L, 2L, 3L)) assertThrows(BusinessException.class, () -> processing.progress(id));
    }

    /** 通知与领料合并 -> 转出后数量接管 -> 任一隐藏均不能反推剩余量。 */
    @Test
    void pendingNoticeAndDraftAreCountedOnce() {
        assertEquals(Map.of(7L, TEN), ProcessingService.reservations(Map.of(7L, TWO), Map.of(7L, BigDecimal.valueOf(8))));
        assertEquals(Map.of(7L, TEN), ProcessingService.reservations(Map.of(7L, TEN), Map.of()));
        assertNull(ProcessingService.reservations(Map.of(7L, TEN), null));
        assertNull(ProcessingService.reservations(null, Map.of()));
    }

    /** 整单已绑定加工 -> 混入无来源的采购或替换全部加工行 -> 均拒绝。 */
    @Test
    void cannotDetachOrMixProcessingOrders() {
        // 保留全部查看权，确保命中来源互斥约束。
        var cooperation = mock(CooperationService.class);
        when(cooperation.authorized(eq(material), anyString())).thenReturn(true);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 调用尚未访问数据库就应被拦截。
        var processing = new ProcessingService(cooperation, null, null, null, fields, null, null, null, null, null, null, null);
        var bound = raw(1L, ONE);
        var independent = raw(null, ONE);
        assertThrows(BusinessException.class, () -> processing.reserve(OrderKind.FABRIC_PURCHASE, null,
                List.of(bound, independent), List.of()));
        assertThrows(BusinessException.class, () -> processing.reserve(OrderKind.FABRIC_PURCHASE, 8L,
                List.of(independent), List.of(bound)));
    }
}
