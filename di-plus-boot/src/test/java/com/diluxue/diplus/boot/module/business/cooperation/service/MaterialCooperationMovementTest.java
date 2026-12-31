package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 物料台账的外协领退料、触发单与加工入库实存来源。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class MaterialCooperationMovementTest {
    /** 单头及其原始明细。 */
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    private final CooperationLineDao lines = mock(CooperationLineDao.class);
    /** 原始领料链与仓库档案独立判权。 */
    private final CooperationAllocation allocation = mock(CooperationAllocation.class);
    private final CooperationReferences references = mock(CooperationReferences.class);
    /** 真实的外协单据服务。 */
    private CooperationService service;
    /** 本次仓库范围与原单范围独立解析。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 按测试用例单独撤回原单字段授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 本次台账已定位的原物料批次。 */
    private final SupplyRecord lot = new SupplyRecord();

    /** 释放请求级授权和开放账号。 */
    @AfterEach
    void clearSession() {
        RequestUtil.remove();
    }

    /** 执行流程：初始化字段映射 -> 准备独立的管理员请求 -> 设置可见的物料批次。 */
    @BeforeEach
    void initialize() {
        // 所有查询均由模拟 DAO 接收，单独运行也能构造真实的 MyBatis 查询条件。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "material-movement");
        TableInfoHelper.initTableInfo(mapper, CooperationDocument.class);
        TableInfoHelper.initTableInfo(mapper, CooperationLine.class);
        // 默认登录管理端，授权撤回和代办在各用例单独构造。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 批次、物料、原仓使用不同的主键，以便辨认错用维度的情况。
        lot.id = lot.lotId = 21L;
        lot.kind = "Inbound";
        lot.materialId = 31L;
        lot.warehouseId = 41L;
        var stock = mock(CooperationStock.class);
        service = new CooperationService(documents, null, lines, fields, null, new DataScopeOperations(resolver), resolver,
                null, references, allocation, stock, null, null, null, null, null);
        when(stock.visible(any())).thenReturn(true);
        when(references.visible(any(), anyString())).thenReturn(true);
        when(references.canSeeWarehouse(41L)).thenReturn(true);
        when(references.label(any(), eq("materialId"), eq(31L))).thenReturn("实际物料");
        when(allocation.visible(any(), anyString())).thenReturn(true);
        when(allocation.label(any(), eq("sourceId"), eq(51L))).thenReturn("原料单");
        when(allocation.label(any(), eq("sourceLineId"), eq(52L))).thenReturn("原料第 1 行");
        when(allocation.dimension(any(), eq(51L), anyString())).thenReturn(true);
        // 单号、原加工单和领料行拥有独立主键。
        var doc = new CooperationDocument();
        doc.id = 61L;
        doc.number = "00123";
        doc.warehouseId = 41L;
        doc.sourceId = 51L;
        var line = new CooperationLine();
        line.id = 62L;
        line.materialId = 31L;
        line.documentId = 61L;
        line.sourceLineId = 52L;
        line.stockId = 21L;
        when(documents.selectList(any())).thenReturn(List.of(doc));
        when(lines.selectList(any())).thenReturn(List.of(line));
    }

    /** 外协退料须对实际领料类别重验，核销没有仓内实存变动。 */
    @Test
    void refundUsesActualPickingScopeAndNeverConsume() {
        var kind = CooperationKind.refund;
        var ids = List.of(62L);
        assertEquals(Map.of(62L, "外协退料单 · 00123"), service.materialMovementNumbers(kind, lot, ids));
        when(allocation.dimension(kind, 51L, "stockId")).thenReturn(false);
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
        assertTrue(service.materialMovementNumbers(CooperationKind.consume, lot, ids).isEmpty());
    }

    /** 加工入库的持久化来源为原行，禁止按采购单号或批次文字推断关联。 */
    @Test
    void processedLotMustBelongToTheActualReceiptLine() {
        var kind = CooperationKind.fabricin;
        var ids = List.of(62L);
        lot.kind = SupplyRecord.PROCESSED_LOT;
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
        lot.sourceId = 63L;
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
        lot.sourceId = 62L;
        assertEquals(Map.of(62L, "加工面料入库单 · 00123"), service.materialMovementNumbers(kind, lot, ids));
        when(allocation.label(kind, "sourceLineId", 52L)).thenReturn(null);
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
    }

    /** 自动领料须通过原触发入库单的批量复核，缺权时不出示单号。 */
    @Test
    void appliesTriggerVisibilityBeforeUsingIssueNumber() {
        var kind = CooperationKind.fabricissue;
        when(allocation.readableIssues(eq(kind), anyList())).thenReturn(List.of());
        assertTrue(service.materialMovementNumbers(kind, lot, List.of(62L)).isEmpty());
        verify(allocation).readableIssues(eq(kind), anyList());
    }
}
