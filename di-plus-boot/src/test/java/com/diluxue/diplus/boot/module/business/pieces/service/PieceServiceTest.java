package com.diluxue.diplus.boot.module.business.pieces.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.pieces.domain.dto.PieceQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.pieces.dao.PieceDao;
import com.diluxue.diplus.boot.module.business.pieces.dao.PieceFlowDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.pieces.constant.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.entity.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceVO;
import com.diluxue.diplus.boot.module.business.pieces.domain.dto.PieceAddDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.pieces.constant.PieceStatus.*;
import static com.diluxue.diplus.boot.module.business.pieces.constant.PieceKind.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 检验工票两本账与每仓的正反向约束。
 * @author DiPlus
 * @since 2026/12/29
 */
class PieceServiceTest {
    /** 页面和库存读取的授权单据。 */
    private PieceDao heads;
    /** 真实流水事件与原单分别定位。 */
    private PieceFlowDao events;
    /** 工票号和计划的可见范围独立模拟。 */
    private CuttingService tickets;
    /** 配码行至历史制单的授权映射。 */
    private MpsService production;
    /** 齐套行的款号取自制单配码。 */
    private MpsLineDao parts;
    /** 冻结套装组成按订单校验。 */
    private TradeOrderDao orders;
    /** 按测试场景分别撤销专账和来源字段。 */
    private FieldAccess permissions;

    /**
     * 注册测试表字段 -> 设置可见单据与工票、仓库 -> 构造真实服务并绑定管理端请求。
     * @return 保留服务内原始权限判断的测试对象，调用方在 finally 清理线程
     */
    private PieceService referenceService() {
        // 使用 MP 真实投影和范围条件，测试不连接数据库。
        for (var type : List.of(PieceEntity.class, PieceFlowEntity.class, BasicWarehouseEntity.class,
                MpsLine.class, TradeOrderEntity.class)) {
            // 在独立配置中注册所需字段和类型处理器。
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
        // 模拟各领域批量读取，允许逐次核对调用参数和次数。
        heads = mock(PieceDao.class);
        events = mock(PieceFlowDao.class);
        tickets = mock(CuttingService.class);
        production = mock(MpsService.class);
        parts = mock(MpsLineDao.class);
        orders = mock(TradeOrderDao.class);
        permissions = mock(FieldAccess.class);
        // 默认授权所有既有字段，测试中逐一撤销。
        when(permissions.canView(anyString(), anyString())).thenReturn(true);
        when(tickets.ticketIds(null)).thenReturn(List.of(12L, 13L));
        when(tickets.ticketNumbers(List.of(12L))).thenReturn(Map.of(12L, "T12"));
        // 只提供一个真实仓库，保证工票、仓库和专账主键不同。
        var storage = new BasicWarehouseEntity();
        // 专账测试单的仓库键均为 1。
        storage.setId(1L);
        storage.setCode("A");
        storage.setName("裁片仓");
        // 保留批量查询仓库的真实调用边界。
        var warehouses = mock(BasicWarehouseDao.class);
        // 原仓可见且档案未移除。
        when(warehouses.selectList(any())).thenReturn(List.of(storage));
        // 这里验证关联键，专账和仓库范围的受限路径由独立测试覆盖。
        var resolver = mock(DataScopeResolver.class);
        // 管理端测试账号的专账和仓库均可读。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of());
        // 数据范围使用真实包装器。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(scope);
        when(resolver.read(DataScopeTypeEnum.PIECE_STOCK)).thenReturn(scope);
        // 关闭附加动态筛选，保留原始查询条件。
        var design = mock(PageDesignService.class);
        // 仅返回传入包装器。
        when(design.restrict(any(), eq("pieceStock"), isNull())).thenAnswer(call -> call.getArgument(0));
        // 初始身份为没有开放应用上下文的管理端。
        var user = mock(RequestUser.class);
        // 管理员仍必须遵守字段和来源可见性。
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        // 保留原有身份校验、范围处理和来源投影。
        return new PieceService(heads, events, tickets, production, parts, orders, warehouses,
                mock(PartnerArchiveService.class), resolver, new DataScopeOperations(resolver), permissions, design,
                null, mock(UserService.class), null);
    }

    /** 批量追溯工票及配码 -> 缺失的来源留空 -> 撤权及开放请求不再查管理端引用。 */
    @Test
    void documentReferencesUseVisibleParentsAndDistinctLines() {
        try {
            // 两张单共用一张工票，第三张的计划与制单均已不可见。
            var service = referenceService();
            // 真实单据、工票、配码、计划及制单均使用独立主键。
            var first = doc(101L, cutIn, POSTED, 1);
            // 重复工票对应原配码，批查时应去重。
            var again = doc(102L, cutIn, POSTED, 2);
            // 第二张工票可查看票号，但无父档访问权。
            var missing = doc(103L, cutIn, POSTED, 3);
            // 逐单保存入账时的配码身份。
            first.setMpsLineId(22L);
            again.setMpsLineId(22L);
            missing.setTicketId(13L);
            missing.setMpsLineId(23L);
            // 返回固定页，保持原单顺序。
            var page = new Page<PieceEntity>(1, 10, 3);
            // 页面和详情复用同一单据。
            page.setRecords(List.of(first, again, missing));
            when(heads.<Page<PieceEntity>>selectPage(any(), any())).thenReturn(page);
            when(heads.selectOne(any())).thenReturn(first);
            // 仅第一张工票能追溯到计划和制单主键。
            when(tickets.ticketNumbers(List.of(12L, 13L))).thenReturn(Map.of(12L, "T12", 13L, "T13"));
            when(tickets.ticketPlanIds(Set.of(12L, 13L))).thenReturn(Map.of(12L, 32L));
            when(production.historyLines(Set.of(22L, 23L))).thenReturn(
                    Map.of(22L, new MpsService.Source(42L, "M42", 52L, List.of())));
            // 查询首个完整页面。
            var query = new PieceQueryDTO();
            // 确认每个来源只批查一次。
            query.setPageNum(1L);
            query.setPageSize(10L);
            // 三行均使用自己的真实来源，不按结果顺序拼接。
            var rows = service.page(query).getList();
            // 两行共用同一计划与制单，第三行仍保留可见的工票号。
            assertEquals(32L, rows.getFirst().getPlanId());
            assertEquals(42L, rows.get(1).getMpsId());
            assertNull(rows.getLast().getPlanId());
            assertNull(rows.getLast().getMpsId());
            assertEquals("T13", rows.getLast().getTicketNo());
            // 核验本页去重后的参数。
            verify(tickets).ticketPlanIds(Set.of(12L, 13L));
            verify(production).historyLines(Set.of(22L, 23L));
            // 撤销专账工票查看权后不再追加引用，原单仍可查询。
            when(permissions.canView("pieceStock", "ticketId")).thenReturn(false);
            assertNull(service.detail(101L).getPlanId());
            // 激活开放应用身份，即便入口被错误标记为管理端也不返回管理端键。
            when(permissions.canView("pieceStock", "ticketId")).thenReturn(true);
            RequestUtil.setOpenAccount(9L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(route.startsWith("GET /openapi/")));
            assertNull(service.detail(101L).getMpsId());
            // 两次详情均不发起任何计划或制单批读。
            verify(tickets, times(1)).ticketPlanIds(anyCollection());
            verify(production, times(1)).historyLines(anySet());
        } finally {
            // 清理本次测试的权限和开放应用身份。
            RequestUtil.remove();
        }
    }

    /** 读取工票余额及事件 -> 区分流水与单据 -> 单号撤权和开放应用访问均不回显单据键。 */
    @Test
    void stockReferencesOnlyVisibleEventDocuments() {
        try {
            // 一张单关联一条独立事件和一行仓库余额。
            var service = referenceService();
            // 单据主键与事件主键不同，避免按流水读错原单。
            var document = doc(101L, cutIn, POSTED, 2);
            // 完整工票仅有此单。
            document.setNumber("D101");
            when(heads.selectList(any())).thenReturn(List.of(document));
            when(heads.selectCount(any())).thenReturn(1L);
            // 原单只通过流水的 documentId 关联。
            var event = new PieceFlowEntity();
            // 绑定实际发生仓和原向变动。
            event.setId(901L);
            event.setDocumentId(101L);
            event.setTicketId(12L);
            event.setWarehouseId(1L);
            event.setDeltaQty(2);
            event.setReversal(false);
            when(events.selectList(any())).thenReturn(List.of(event));
            // 按事件回显原单，仓级汇总不携带来源。
            var rows = service.stock(12L);
            // 复核两个主键互不混用。
            assertNull(rows.getFirst().getDocumentId());
            assertEquals(901L, rows.getLast().getId());
            assertEquals(101L, rows.getLast().getDocumentId());
            // 撤销单号查看权后隐藏关联。
            when(permissions.canView("pieceStock", "number")).thenReturn(false);
            assertNull(service.stock(12L).getLast().getDocumentId());
            // 已通过原开放路径授权也不能取得新增的管理端键。
            when(permissions.canView("pieceStock", "number")).thenReturn(true);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            RequestUtil.setOpenAccount(9L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(route.startsWith("GET /openapi/")));
            assertNull(service.stock(12L).getLast().getDocumentId());
            // 无原单的流水仍按原规则拒绝，禁止以事件键填补。
            event.setDocumentId(999L);
            assertThrows(BusinessException.class, () -> service.stock(12L));
            // 余额和流水无需查询计划、制单。
            verify(tickets, never()).ticketPlanIds(anyCollection());
            verifyNoInteractions(production);
        } finally {
            // 清除测试请求。
            RequestUtil.remove();
        }
    }

    /** 复核订单快照及已授权制单子件 -> 展示子款键 -> 撤权、来源缺失和开放访问各自裁剪。 */
    @Test
    void kitReferencesOnlyVisibleChildItems() {
        try {
            // 使用一件套装验证父款、子款和配码主键各自独立。
            var service = referenceService();
            // 工票定位真实制单配码行。
            var ticket = mock(CuttingService.Ticket.class);
            // 仅提供本工票所需的来源。
            when(ticket.mpsLineId()).thenReturn(22L);
            when(tickets.ticket(12L, false)).thenReturn(ticket);
            // 齐套行绑定套装父款 62 及实际生产子款 72。
            var part = new MpsLine();
            // 不允许将配码行、生产订单或套装父款作为子件主键。
            part.setId(22L);
            part.setProductionLineId(32L);
            part.setOrderId(42L);
            part.setSetItemId(62L);
            part.setItemId(72L);
            part.setItemCode("CHILD");
            part.setPiecesPerSet(2);
            // 批量复核全部子件的制单来源和生产订单。
            when(parts.selectOne(any())).thenReturn(part);
            when(parts.selectList(any())).thenReturn(List.of(part));
            when(production.authorized(anyString())).thenReturn(true);
            when(production.historyLines(Set.of(22L))).thenReturn(
                    Map.of(22L, new MpsService.Source(42L, "M42", 52L, List.of())));
            when(production.execution(42L, 52L, false)).thenReturn(List.of(part));
            // 生产订单冻结的组成必须和制单快照相符。
            var order = new TradeOrderEntity();
            // 每套两件，当前无入库记录。
            order.setSuitData(new TradeOrderEntity.SuitData(List.of(
                    new TradeOrderEntity.SuitPart(82L, 62L, 72L, 2, true, 0, List.of()))));
            when(orders.selectOne(any())).thenReturn(order);
            when(heads.selectList(any())).thenReturn(List.of());
            when(heads.selectCount(any())).thenReturn(0L);
            // 每个子件只复用既有制单执行校验。
            assertEquals(72L, service.kits(12L).getFirst().getItemId());
            verify(production).execution(42L, 52L, false);
            // 缺少制单款号键权限时不追加主键。
            when(production.authorized("itemId")).thenReturn(false);
            assertNull(service.kits(12L).getFirst().getItemId());
            // 专账款号本身不可见时，仍拒绝原齐套入口。
            when(permissions.canView("pieceStock", "itemCode")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.kits(12L));
            // 即便开放应用具备所有旧来源权限，也不返回管理端专用键。
            when(permissions.canView("pieceStock", "itemCode")).thenReturn(true);
            when(production.authorized("itemId")).thenReturn(true);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            RequestUtil.setOpenAccount(9L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(route.startsWith("GET /openapi/")));
            assertNull(service.kits(12L).getFirst().getItemId());
            // 来源制单已失权，拒绝部分子件结果。
            when(production.historyLines(Set.of(22L))).thenReturn(Map.of());
            assertThrows(BusinessException.class, () -> service.kits(12L));
        } finally {
            // 清除测试请求。
            RequestUtil.remove();
        }
    }

    /**
     * 核对字段别名与开放模型 -> 验证无值时省略 -> 验证长主键按字符串序列化。
     * @throws NoSuchFieldException 关联属性移除时测试应失败
     */
    @Test
    void referenceKeysReuseFieldPoliciesAndStayOutOfOpenModels() throws NoSuchFieldException {
        // 仅允许四个只读别名映射到原字段，不能新增独立授权。
        var keys = Map.of("documentId", "number", "itemId", "itemCode", "planId", "ticketId", "mpsId", "ticketId");
        // 空投影用于验证未获授权的键完全省略。
        var mapper = new ObjectMapper();
        // 不加载时间字段，仅验证四个新增属性的序列化契约。
        var empty = mapper.valueToTree(new PieceVO());
        for (var entry : keys.entrySet()) {
            // 同时检查映射和开放模型隐藏标记。
            var field = PieceVO.class.getDeclaredField(entry.getKey());
            // 属性必须指向既有查看权。
            var property = field.getAnnotation(FieldProperty.class);
            // 缺值时整个 JSON 键都应省略。
            assertEquals(FieldProperty.Kind.MAP, property.kind());
            assertEquals(entry.getValue(), property.value());
            assertTrue(field.getAnnotation(Schema.class).hidden());
            assertFalse(empty.has(entry.getKey()));
        }
        // 验证浏览器安全整数范围外的关联主键不损失精度。
        var row = new PieceVO();
        // 四个字段均应以字符串发送。
        row.setDocumentId(999999999999999999L);
        row.setPlanId(999999999999999999L);
        row.setMpsId(999999999999999999L);
        row.setItemId(999999999999999999L);
        // 避免仅检查字段注解而遗漏实际 JSON 值。
        var json = mapper.valueToTree(row);
        // 每个值都保留完整十进制文本。
        keys.keySet().forEach(key -> assertEquals("999999999999999999", json.path(key).textValue()));
    }

    /** 绑定工票与出入仓 -> 验证原查询范围 -> 缺工票或仓库的单据被排除 -> 撤权后空请求也拒绝。 */
    @Test
    void referenceUsesVisibleTicketsAndBothWarehousesInBatches() {
        // 保留实际 MP 列映射，核对本人、工厂及调入仓的限制。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "piece-ref"), PieceEntity.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "piece-warehouse-ref"), BasicWarehouseEntity.class);
        // 本人专账的只读范围独立于授权仓库。
        var resolver = mock(DataScopeResolver.class);
        // 41 及 42 均在仓库范围，42 的实际档案已删除。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L, 42L)));
        when(resolver.read(DataScopeTypeEnum.PIECE_STOCK)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 7L, List.of()));
        // 单头、工票、仓库与字段访问独立模拟。
        var documents = mock(PieceDao.class);
        // 不枚举全部可见工票，仅查询本批三个来源。
        var cutting = mock(CuttingService.class);
        // 仓库档案缺失时即使范围允许也要拒绝。
        var warehouses = mock(BasicWarehouseDao.class);
        // 原入口要求仓库名称、编码及类型可见。
        var fields = mock(FieldAccess.class);
        // 只开放检查所需的仓库字段，不开放委外工厂。
        when(fields.canView(eq("basicWarehouse"), anyString())).thenReturn(true);
        // 第三条原始单据同时要求调出仓和调入仓存在。
        var heads = List.of(pieceReference(11L, 21L, null), pieceReference(12L, 22L, null), pieceReference(13L, 23L, 42L));
        // 只向 DAO 请求指定单据及核验来源所需的最小字段集合。
        when(documents.selectList(any())).thenAnswer(call -> {
            // 通过真实只读范围包装器生成条件及绑定参数。
            LambdaQueryWrapper<PieceEntity> query = call.getArgument(0);
            // 先生成 SQL 再读取 MP 绑定值。
            var sql = query.getSqlSegment().replaceAll("\\s+", "");
            // 本人、调入仓、调出仓和工厂均不可越权。
            assertTrue(sql.contains("create_by=") && sql.contains("warehouse_idIN")
                    && sql.contains("target_warehouse_idIN") && sql.contains("factory_idISNULL"));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, 11L, 12L, 13L, 41L, 42L)));
            return heads;
        });
        // 第二条单据的工票已不在当前账号范围。
        when(cutting.ticketNumbers(List.of(21L, 22L, 23L))).thenReturn(Map.of(21L, "A", 23L, "C"));
        // 只返回实际存在的 41 仓。
        var active = new BasicWarehouseEntity();
        // 仓库 DAO 仅做批量身份验证。
        active.setId(41L);
        when(warehouses.selectList(any())).thenReturn(List.of(active));
        // 使用真实服务，保留查询权限和 MP 数据范围。
        var service = new PieceService(documents, null, cutting, null, null, null, warehouses,
                mock(PartnerArchiveService.class), resolver, new DataScopeOperations(resolver), fields, null, null, null, null);
        // 管理员也必须满足来源字段查看规则。
        var user = mock(RequestUser.class);
        // 建立本次调用身份。
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 空请求不读表，非空请求只读一次专账、工票和仓库。
            assertEquals(Set.of(PageModule.pieceStock), service.referenceModules());
            assertTrue(service.referenceIds(PageModule.pieceStock, List.of()).isEmpty());
            verifyNoInteractions(documents, cutting, warehouses);
            assertEquals(List.of(11L), service.referenceIds(PageModule.pieceStock, List.of(11L, 12L, 13L)));
            verify(documents).selectList(any());
            verify(cutting).ticketNumbers(List.of(21L, 22L, 23L));
            verify(warehouses).selectList(any());
            verifyNoMoreInteractions(documents, cutting, warehouses);
            // 即使只获取列定义也不能绕过仓库权限。
            when(fields.canView("basicWarehouse", "type")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.pieceStock, List.of()));
        } finally {
            // 清理当前线程身份。
            RequestUtil.remove();
        }
    }

    /**
     * 构造同行仓库 -> 绑定工票和可选调入仓 -> 保留可验证的单据主键。
     * @param id 专账主键
     * @param ticket 工票主键
     * @param target 可为空的调入仓
     * @return 仅含授权校验所需属性的专账记录
     */
    private PieceEntity pieceReference(Long id, Long ticket, Long target) {
        // 所有记录均从可见的 41 仓发出。
        var row = new PieceEntity();
        // 主键与来源键必须分别验证。
        row.setId(id);
        row.setTicketId(ticket);
        row.setWarehouseId(41L);
        row.setTargetWarehouseId(target);
        return row;
    }

    /** 多仓只准授权交集，空范围不得视为全部。 */
    @Test
    void warehouseAuthorization() {
        var limited = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(1L));
        assertTrue(PieceService.allowed(limited, 1L));
        assertFalse(PieceService.allowed(limited, 2L));
        assertFalse(PieceService.allowed(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of()), 1L));
    }

    /** 版本条件未命中时零流水，命中后调拨两腿件数相反，冲销完整逆向。 */
    @Test
    void conditionalWriteBeforePosting() {
        var head = mock(PieceDao.class);
        var flow = mock(PieceFlowDao.class);
        var scopes = mock(DataScopeOperations.class);
        var service = new PieceService(head, flow, null, null, null, null, null, null, null, scopes, null, null, null, null, null);
        var transfer = doc(1L, cutTransfer, APPROVED, 4);
        transfer.setTargetWarehouseId(2L);
        assertThrows(BusinessException.class, () -> service.recordTransition(transfer, POSTED));
        verifyNoInteractions(flow);
        transfer.setStatus(APPROVED.name());
        when(head.update(eq(transfer), any())).thenReturn(1);
        when(flow.insert(any(PieceFlowEntity.class))).thenReturn(1);
        service.recordTransition(transfer, POSTED);
        service.recordTransition(transfer, REVERSED);
        var events = ArgumentCaptor.forClass(PieceFlowEntity.class);
        verify(flow, times(4)).insert(events.capture());
        assertEquals(List.of(-4, 4, 4, -4), events.getAllValues().stream().map(PieceFlowEntity::getDeltaQty).toList());
        assertEquals(List.of(1L, 2L, 1L, 2L), events.getAllValues().stream().map(PieceFlowEntity::getWarehouseId).toList());
        assertEquals(List.of(false, false, true, true), events.getAllValues().stream().map(PieceFlowEntity::getReversal).toList());
    }

    /** 全部单据使用同一工票和同一实物仓。 */
    private PieceEntity doc(long id, PieceKind kind, PieceStatus state, int qty) {
        var d = new PieceEntity();
        d.setId(id);
        d.setWarehouseId(1L);
        d.setTicketId(12L);
        d.setKind(kind.name());
        d.setStatus(state.name());
        d.setQuantity(qty);
        d.setDeltaQty(PieceService.movement(kind, qty, 9));
        return d;
    }

    /** 全部业务方向及无效数值。 */
    @Test
    void movementSemantics() {
        for (var kind : List.of(semiIn, cutIn, semiAdjust)) assertEquals(3, PieceService.movement(kind, 3, 0));
        for (var kind : List.of(cutOut, cutIssue, cutReturn, cutTransfer, semiOut, semiTransfer)) {
            assertEquals(-2, PieceService.movement(kind, 2, 5));
            assertThrows(BusinessException.class, () -> PieceService.movement(kind, -2, 5));
        }
        assertEquals(-9, PieceService.movement(semiCount, 0, 9));
        assertEquals(2, PieceService.movement(semiCount, 11, 9));
        assertEquals(-1, PieceService.movement(semiAdjust, -1, 9));
        assertThrows(BusinessException.class, () -> PieceService.movement(semiAdjust, 0, 9));
    }

    /** 模拟锁序与输入相反 -> 核实返回主键顺序 -> 缺工票或撤权时禁止写入。 */
    @Test
    void batchUsesSourceOrderAndRejectsMissingPermissions() {
        // 隔离工票、字段和当前请求，仅模拟已验证的单张写入边界。
        var cutting = mock(CuttingService.class);
        var fields = mock(FieldAccess.class);
        var service = spy(new PieceService(null, null, cutting, null, null, null, null, null, null, null, fields, null, null, null, null));
        var user = mock(RequestUser.class);
        // 管理员也必须逐字段复核箱码授权。
        when(user.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("pieceStockCreate", "boxCode")).thenReturn(true);
        // 输入顺序和首个锁序相反，第二次模拟一张工票撤权。
        var first = receipt(111L, "001");
        var second = receipt(222L, "002");
        when(cutting.orderedTicketIds(anyCollection())).thenReturn(List.of(222L, 111L)).thenReturn(List.of(111L));
        // 用长主键验证前端所需的字符串数组契约。
        doReturn(999999999999999999L).when(service).create(cutIn, first);
        doReturn(200L).when(service).create(cutIn, second);
        try {
            // 绑定独立请求用户，执行批量入口。
            RequestUtil.setRequestUser(user);
            assertEquals(List.of("999999999999999999", "200"), service.createReceipts(cutIn, List.of(first, second)));
            // 顺序由来源决定，返回值按原勾选顺序。
            var order = inOrder(service);
            order.verify(service).create(cutIn, second);
            order.verify(service).create(cutIn, first);
            // 缺来源、缺箱码新增权均不得再次建单。
            assertThrows(BusinessException.class, () -> service.createReceipts(cutIn, List.of(first, second)));
            when(fields.canEdit("pieceStockCreate", "boxCode")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.createReceipts(cutIn, List.of(first, second)));
            verify(service, times(2)).create(eq(cutIn), any());
            verify(cutting, times(2)).orderedTicketIds(anyCollection());
        } finally {
            // 不向同线程后续测试保留身份。
            RequestUtil.setRequestUser(null);
        }
    }

    /** 同仓收货按票去重 -> 允许同箱多票和多箱 -> 拒绝跨仓、空码或非入库类型。 */
    @Test
    void receiptBatchIsOneWarehouseAndUniqueTickets() {
        // 首个箱中有两张不同工票，第二箱单独扫码。
        var first = receipt(10L, "0001");
        var second = receipt(11L, "0001");
        var third = receipt(12L, "0002");
        // 校验两本账均可处理合法的同仓多箱工票。
        assertEquals(3, PieceService.byTicket(cutIn, List.of(first, second, third)).size());
        assertEquals(2, PieceService.byTicket(semiIn, List.of(first, second)).size());
        // 重复工票不能自动合并，非收货不能借箱码建单。
        assertThrows(BusinessException.class, () -> PieceService.byTicket(cutIn, List.of(first, first)));
        assertThrows(BusinessException.class, () -> PieceService.byTicket(semiOut, List.of(first, second)));
        // 空白箱码和跨仓输入均使整批失败。
        assertThrows(BusinessException.class, () -> PieceService.byTicket(cutIn, List.of(first, receipt(14L, "   "))));
        third.setWarehouseId(2L);
        assertThrows(BusinessException.class, () -> PieceService.byTicket(semiIn, List.of(first, third)));
    }

    /** 构造收货清单 -> 绑定同一仓库与本次测试的工票、箱码。 */
    private PieceAddDTO receipt(Long ticketId, String box) {
        // 只设置整批约束所需的业务属性。
        var item = new PieceAddDTO();
        item.setTicketId(ticketId);
        item.setWarehouseId(1L);
        item.setBoxCode(box);
        return item;
    }

    /** 模拟有剩余工票额度 -> 同箱重复拒绝 -> 换箱可收且不突破原额度。 */
    @Test
    void boxReplayFailsEvenWhenTicketHasCapacity() {
        // 已收两件，原工票共十件。
        var earlier = doc(1, cutIn, POSTED, 2);
        earlier.setBoxCode("0001");
        // 第二次同仓同箱重复扫码，即使数量未超额也应拒绝。
        var current = doc(2, cutIn, DRAFT, 2);
        current.setBoxCode("0001");
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(current, List.of(earlier), 10, false));
        // 不同箱仍必须复核工票原数量。
        current.setBoxCode("0002");
        PieceService.verifyCapacity(current, List.of(earlier), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(current, List.of(earlier), 3, false));
    }

    /** 已过账不能重复扣减，冲销和作废均为终态。 */
    @Test
    void stateTransitions() {
        assertEquals(APPROVED, PieceService.next(DRAFT, PieceAction.approve));
        assertEquals(DRAFT, PieceService.next(APPROVED, PieceAction.unapprove));
        assertEquals(POSTED, PieceService.next(APPROVED, PieceAction.post));
        assertEquals(REVERSED, PieceService.next(POSTED, PieceAction.reverse));
        assertEquals(VOID, PieceService.next(APPROVED, PieceAction.cancel));
        assertThrows(BusinessException.class, () -> PieceService.next(POSTED, PieceAction.post));
        for (var action : PieceAction.values()) {
            assertThrows(BusinessException.class, () -> PieceService.next(REVERSED, action));
            assertThrows(BusinessException.class, () -> PieceService.next(VOID, action));
        }
    }

    /** 待调出占用来源仓，待调入和已过账不占用。 */
    @Test
    void reservations() {
        var transfer = doc(2, semiTransfer, APPROVED, 3);
        transfer.setTargetWarehouseId(2L);
        var rows = List.of(transfer, doc(3, semiOut, DRAFT, 4), doc(4, semiIn, DRAFT, 10),
                doc(5, semiOut, POSTED, 1), doc(6, semiAdjust, APPROVED, -2), doc(7, semiOut, VOID, 8));
        assertEquals(9, PieceService.reserved(rows, 1L));
        assertEquals(0, PieceService.reserved(rows, 2L));
    }

    /** 仅已过账退仓释放原入库额度，超过单笔可退量或跨仓拒绝。 */
    @Test
    void returnLimit() {
        var original = doc(1, cutIn, POSTED, 10);
        var red = doc(2, cutReturn, DRAFT, 4);
        red.setSourceId(1L);
        var another = doc(3, cutReturn, APPROVED, 7);
        another.setSourceId(1L);
        PieceService.verifyCapacity(red, List.of(original), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(another, List.of(original, red), 10, false));
        var receipt = doc(4, cutIn, DRAFT, 4);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(receipt, List.of(original, red), 10, false));
        red.setStatus(POSTED.name());
        PieceService.verifyCapacity(receipt, List.of(original, red), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(red, List.of(original, receipt), 10, true));
        red.setWarehouseId(2L);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(red, List.of(original), 10, false));
    }

    /** 拒绝缺失流水、已被引用和下游尚未冲销的原单。 */
    @Test
    void reverseGuard() {
        var d = doc(1, cutIn, POSTED, 10);
        var event = new PieceFlowEntity();
        event.setId(100L);
        event.setDocumentId(1L);
        event.setWarehouseId(1L);
        event.setDeltaQty(10);
        event.setReversal(false);
        PieceService.requireReversible(d, List.of(event), List.of());
        var later = new PieceFlowEntity();
        later.setId(101L);
        later.setDocumentId(2L);
        later.setWarehouseId(1L);
        var issue = doc(2, cutIssue, POSTED, 2);
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(event, later), List.of(issue)));
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(), List.of()));
        var red = doc(3, cutReturn, DRAFT, 3);
        red.setSourceId(1L);
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(event), List.of(red)));
    }

    /** 子件分别向下取整，零库存不可齐套，用量缺失不得推测。 */
    @Test
    void kits() {
        var top = new PieceVO();
        top.setAvailable(9);
        top.setPerSet(2);
        var bottom = new PieceVO();
        bottom.setAvailable(6);
        bottom.setPerSet(1);
        assertEquals(4, PieceService.kitsAvailable(List.of(top, bottom)));
        bottom.setAvailable(0);
        assertEquals(0, PieceService.kitsAvailable(List.of(top, bottom)));
        bottom.setPerSet(null);
        assertThrows(BusinessException.class, () -> PieceService.kitsAvailable(List.of(top, bottom)));
    }
}
