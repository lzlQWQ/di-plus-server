package com.diluxue.diplus.boot.module.business.stock.incoming.service;

import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEventEntity;
import java.util.ArrayList;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingEventDao;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.sql.SQLIntegrityConstraintViolationException;
import org.springframework.dao.DuplicateKeyException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEntity;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.*;
import java.math.BigDecimal;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingDao;
import com.diluxue.diplus.boot.module.business.stock.incoming.controller.admin.IncomingController;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.stock.incoming.constant.IncomingKind.*;
import static com.diluxue.diplus.boot.module.business.stock.incoming.constant.IncomingAction.*;
import static com.diluxue.diplus.boot.module.business.stock.incoming.constant.IncomingStatus.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 客供收发及结算的数量守恒、方向和授权边界。
 * @author DiPlus
 * @since 2026/12/29
 */
class IncomingServiceTest {
    /** 仅按做板归属和可见仓库查单 -> 撤销工序权排除带工序单 -> 撤销客户字段权拒绝空请求。 */
    @Test
    void referenceUsesBusinessOwnerWarehouseAndProcessAccess() {
        // 保留实际列映射和数据范围拼接。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "incoming-ref"), IncomingEntity.class);
        // 仅允许本人做板的收发记录，仓库限定到 41。
        var resolver = mock(DataScopeResolver.class);
        // 部门与仓库限制分别由业务范围服务解析。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_INCOMING)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 7L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L)));
        // 只授予客户与仓库名称，不授予外协工序名称。
        var fields = mock(FieldAccess.class);
        // 必需档案的最小可见字段。
        when(fields.canView("customer", "name")).thenReturn(true);
        when(fields.canView("basicWarehouse", "name")).thenReturn(true);
        // 模拟只命中指定两单中的第一单。
        var mapper = mock(IncomingDao.class);
        // 捕获正式 SQL 条件，确认未退回按当前收发单创建人判断。
        when(mapper.selectList(any())).thenAnswer(call -> {
            // 本次原单查询经过正式部门及本人范围约束。
            LambdaQueryWrapper<IncomingEntity> query = call.getArgument(0);
            // 查询片段先求值以生成参数引用。
            var sql = query.getSqlSegment().replaceAll("\\s+", "");
            // 做板责任人、仓库、工序缺权和原单键在同一次查询生效。
            assertTrue(sql.contains("owner_id=") && sql.contains("warehouse_idIN") && sql.contains("process_idISNULL"));
            assertFalse(sql.contains("create_by="));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, 41L, 101L, 102L)));
            // 仅返回允许传递给扩展读取的真实主表键。
            var row = new IncomingEntity();
            // 该单与做板号具有不同身份。
            row.setId(101L);
            return List.of(row);
        });
        // 真实 ServiceImpl 以原有 mapper 字段取数。
        var service = new IncomingService(null, null, null, null, new DataScopeOperations(resolver), resolver, fields,
                null, null, null, null, mock(IncomingProcesses.class));
        // 不创建 Spring 或数据库连接。
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        // 管理员的菜单权限不代替来源字段权。
        var user = mock(RequestUser.class);
        // 绑定测试请求身份。
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 空键、错误资源均不得读取客供单据。
            assertEquals(Set.of(PageModule.stockIncoming), service.referenceModules());
            assertTrue(service.referenceIds(PageModule.stockIncoming, List.of()).isEmpty());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.stockReportNote, List.of(101L)));
            verifyNoInteractions(mapper);
            // 正常请求只发送一次受限查询。
            assertEquals(List.of(101L), service.referenceIds(PageModule.stockIncoming, List.of(101L, 102L)));
            when(fields.canView("customer", "name")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.stockIncoming, List.of()));
            verify(mapper).selectList(any());
        } finally {
            // 不影响后续用例的代办人身份。
            RequestUtil.remove();
        }
    }

    /** 普通待结按剩余可结量 -> 可退按原发货量独立筛选 -> 退货与结算各自约束，不互相挤占。 */
    @Test
    void returnableAndPendingUseDifferentBalancesBeforePaging() {
        // 初始化真实列映射，确保退货预占列名没有拼错。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "incoming-balances"), IncomingEntity.class);
        // 同一发货类型下比较新旧筛选。
        var query = new IncomingQueryDTO();
        query.setKind(SHIPMENT);
        query.setPending(true);
        // 普通待结必须保留旧可转量表达式。
        var settle = query.toWrapper().getSqlSegment().replaceAll("\\s+", "");
        assertTrue(settle.contains("available>"));
        assertFalse(settle.contains("return_reserved"));
        // 即使不指定类型，可退也只能选出已过账发货。
        query.setKind(null);
        query.setPending(false);
        query.setReturnable(true);
        // 先渲染条件再核对类型和值，确保使用绑定枚举。
        var wrapper = query.toWrapper();
        var sql = wrapper.getSqlSegment().replaceAll("\\s+", "");
        assertTrue(sql.contains("quantity>(returned+return_reserved)"));
        assertFalse(sql.contains("available"));
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(SHIPMENT, POSTED)));
    }

    /** 核可退授权和有效仓交集 -> 核冲突参数 -> 收回字段与退货操作，列表及导出均不得探测余额。 */
    @Test
    void returnableChecksFieldsActionsAndBothWarehouseScopes() {
        // 数据范围使用真实查询包装器，不接数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "incoming-options"), IncomingEntity.class);
        // 查询仓和操作仓各有一个不重叠的仓，以免被误作任一项通过即放行。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.STOCK_INCOMING)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 7L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L, 42L)));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(42L, 43L)));
        // 初始允许查看来源字段，后面逐项收回。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 传递原包装器，保留全部前置筛选。
        var design = mock(PageDesignService.class);
        when(design.restrict(any(), eq("stockIncoming"), isNull())).thenAnswer(call -> call.getArgument(0));
        // 非管理员，依靠逐项显式授权。没有工序权限的订单不能入选。
        var rights = new UserPermission();
        rights.setPermissionList(List.of("stock:incoming:query", "stock:incoming:return", "stock:incoming:export",
                "customer:archive:query", "basic:warehouse:query"));
        var service = new IncomingService(null, null, null, null, new DataScopeOperations(resolver), resolver, fields,
                design, null, null, null, mock(IncomingProcesses.class));
        // 所有负向分支都须在真正的分页或导出前被拒绝。
        var mapper = mock(IncomingDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        // 保留板号，以便确认退货筛选没有覆盖追溯条件。
        var query = new IncomingQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setBoardId(199L);
        query.setReturnable(true);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> rights);
        try {
            // 同时核对板号、本人仓、操作仓、来源工序与可退表达式。
            LambdaQueryWrapper<IncomingEntity> wrapper = ReflectionTestUtils.invokeMethod(service, "filter", query);
            assertNotNull(wrapper);
            var sql = wrapper.getSqlSegment().replaceAll("\\s+", "");
            assertTrue(sql.contains("quantity>(returned+return_reserved)") && sql.contains("board_id="));
            assertTrue(sql.contains("owner_id=") && sql.contains("process_idISNULL"));
            assertEquals(2, sql.split("warehouse_idIN", -1).length - 1);
            assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(7L, 41L, 42L, 43L, 199L)));
            // 排斥不同来源类型和普通余量队列。
            query.setKind(RETURN);
            assertThrows(BusinessException.class, () -> service.queryPage(query));
            query.setKind(SHIPMENT);
            query.setPending(true);
            assertThrows(BusinessException.class, () -> service.exportRows(query));
            query.setPending(false);
            // 列表与导出使用同一个受控条件，隐藏任一来源字段均不可侧推。
            for (var key : List.of("quantity", "returnReserved", "returned", "available", "warehouseId", "number")) {
                when(fields.canView("stockIncoming", key)).thenReturn(false);
                assertThrows(BusinessException.class, () -> service.queryPage(query));
                assertThrows(BusinessException.class, () -> service.exportRows(query));
                when(fields.canView("stockIncoming", key)).thenReturn(true);
            }
            // 只有通用查询和导出不能代替实际退货授权。
            rights.setPermissionList(List.of("stock:incoming:query", "stock:incoming:export", "customer:archive:query", "basic:warehouse:query"));
            assertThrows(BusinessException.class, () -> service.queryPage(query));
            assertThrows(BusinessException.class, () -> service.exportRows(query));
            verifyNoInteractions(mapper);
        } finally {
            // 清理测试身份及权限来源。
            RequestUtil.remove();
        }
    }

    /** 创建未占用批次，后续场景按单据类别计算。 */
    private IncomingEntity batch(IncomingKind kind) {
        var row = new IncomingEntity();
        row.setKind(kind);
        row.setPrice(new BigDecimal("2.100001"));
        row.setQuantity(BigDecimal.TEN);
        row.setReserved(BigDecimal.ZERO);
        row.setUsed(BigDecimal.ZERO);
        row.setReturned(BigDecimal.ZERO);
        row.setReturnReserved(BigDecimal.ZERO);
        IncomingService.calculate(row);
        return row;
    }

    /** 复现 MySQL 重复条码异常，直收、按板收货和改码共用同一提示，其他冲突必须原样抛出。 */
    @Test
    void duplicateReceiptOnlyTranslatesTheActiveBarcodeIndex() {
        // 驱动可能返回带表名或不带表名的索引名。
        for (String index : List.of("stock_incoming.uk_incoming_receipt", "uk_incoming_receipt")) {
            var duplicate = new DuplicateKeyException("insert or update", new SQLIntegrityConstraintViolationException(
                    "Duplicate entry 'TEST-000018' for key '" + index + "'", "23000", 1062));
            var failure = assertInstanceOf(BusinessException.class, IncomingService.writeConflict(RECEIPT, duplicate));
            assertEquals(UserErrorCode.ALREADY_EXIST, failure.getErrorCode());
            assertTrue(failure.getMessage().contains("收货条码已被占用"));
            assertFalse(failure.getMessage().contains("TEST-000018"));
            assertSame(duplicate, IncomingService.writeConflict(BOARD, duplicate));
        }
        // 即便重复值含同名文字，也不能将其他约束误判为条码冲突。
        for (String index : List.of("PRIMARY", "stock_incoming.uk_incoming_number", "other.uk_incoming_receipt")) {
            var unrelated = new DuplicateKeyException("Duplicate entry 'uk_incoming_receipt' for key '" + index + "'");
            assertSame(unrelated, IncomingService.writeConflict(RECEIPT, unrelated));
        }
        var unknown = new DuplicateKeyException(null);
        assertSame(unknown, IncomingService.writeConflict(RECEIPT, unknown));
    }

    /** 先占再实发 -> 退货放量 -> 再次占用阻止退货冲销。 */
    @Test
    void returnAndReshipProtectsReceipt() {
        var receipt = batch(RECEIPT);
        IncomingService.adjust(receipt, false, BigDecimal.TEN, BigDecimal.ZERO);
        assertEquals(BigDecimal.ZERO, receipt.getAvailable());
        IncomingService.adjust(receipt, false, BigDecimal.TEN.negate(), BigDecimal.TEN);
        IncomingService.adjust(receipt, false, BigDecimal.ZERO, BigDecimal.ONE.negate());
        assertEquals(BigDecimal.ONE, receipt.getAvailable());
        IncomingService.adjust(receipt, false, BigDecimal.ONE, BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> IncomingService.adjust(receipt, false, BigDecimal.ZERO, BigDecimal.ONE));
    }

    /** 退货与结算分别有数量上限，发货结清后允许抵减，禁止超退。 */
    @Test
    void independentReturnAndSettlement() {
        var shipment = batch(SHIPMENT);
        IncomingService.adjust(shipment, false, BigDecimal.ZERO, BigDecimal.TEN);
        IncomingService.adjust(shipment, true, BigDecimal.TEN, BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> IncomingService.adjust(shipment, true, BigDecimal.ONE, BigDecimal.ZERO));
        assertEquals(CREDIT, IncomingService.target(RETURN, SETTLEMENT));
        assertThrows(BusinessException.class, () -> IncomingService.target(BOARD, SHIPMENT));
        assertThrows(BusinessException.class, () -> IncomingService.target(RETURN, RETURN));
    }

    /** 构造同客户、同仓的原批及其下游 -> 设定来源和初始版本 -> 按类别计算可用量及金额。 */
    private IncomingEntity linked(long id, Long sourceId, IncomingKind kind, IncomingStatus status, String quantity) {
        // 与其他守恒测试共用价格和空占用，ID 只指向本用例构造的原单。
        var row = batch(kind);
        row.setId(id);
        row.setSourceId(sourceId);
        row.setStatus(status);
        row.setOwnerId(7L);
        row.setCustomerId(8L);
        row.setWarehouseId(41L);
        row.setDate(LocalDate.of(2026, 12, 20));
        row.setVersion(0);
        row.setQuantity(new BigDecimal(quantity));
        // 保持件数、可转量和负向抵减金额一致。
        IncomingService.calculate(row);
        return row;
    }

    /** 核对退货撤审及过账 -> 先冲抵减再冲退货 -> 作废另一草稿，仅释放它的实际占用。 */
    @Test
    void settledShipmentReturnMustReverseCreditFirstAndRestoreOriginalReceipt() {
        // 使用正式列映射，来源及下游查询按原主键定位。
        for (var type : List.of(IncomingEntity.class, BasicWarehouseEntity.class, CustomerArchiveEntity.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
        // 直收批次发完，原正结算已经结清。
        var receipt = linked(101L, null, RECEIPT, POSTED, "10");
        var shipped = linked(102L, 101L, SHIPMENT, POSTED, "10");
        IncomingService.adjust(receipt, false, BigDecimal.ZERO, BigDecimal.TEN);
        IncomingService.adjust(shipped, false, BigDecimal.ZERO, BigDecimal.TEN);
        // 两张独立草稿共同占用，第一张调减一件后保持第二张的占用。
        var returned = linked(103L, 102L, RETURN, DRAFT, "3");
        var other = linked(104L, 102L, RETURN, DRAFT, "2");
        IncomingService.adjust(shipped, true, new BigDecimal("6"), BigDecimal.ZERO);
        IncomingService.adjust(shipped, true, BigDecimal.ONE.negate(), BigDecimal.ZERO);
        // 抵减只在退货过账之后加入活动单据。
        var credit = linked(105L, 103L, CREDIT, APPROVED, "3");
        var rows = new ArrayList<>(List.of(receipt, shipped, returned, other));
        // 本用例仅考察可见原单的状态流转，范围交集另测。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any(DataScopeTypeEnum.class))).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 来源锁的档案均存在，过账期间由 guard 复核。
        var warehouses = mock(BasicWarehouseDao.class);
        when(warehouses.selectOne(any())).thenReturn(new BasicWarehouseEntity());
        var customers = mock(CustomerArchiveDao.class);
        when(customers.selectOne(any())).thenReturn(new CustomerArchiveEntity());
        var periods = mock(StockPeriodGuard.class);
        // 模拟原主键复读、有效下游检查与版本递增，所有状态判断都走正式服务方法。
        var mapper = mock(IncomingDao.class);
        when(mapper.selectOne(any(), eq(true))).thenAnswer(call -> {
            // 每次必须按原主键重新取数，不能改用条码或最近记录。
            LambdaQueryWrapper<IncomingEntity> lookup = call.getArgument(0);
            assertTrue(lookup.getSqlSegment().replaceAll("\\s+", "").contains("id="));
            return rows.stream().filter(doc -> lookup.getParamNameValuePairs().containsValue(doc.getId())).findFirst().orElseThrow();
        });
        when(mapper.selectCount(any())).thenAnswer(call -> {
            // 草稿、待过账及已过账的活动抵减均须阻断上游冲销。
            LambdaQueryWrapper<IncomingEntity> downstream = call.getArgument(0);
            assertTrue(downstream.getSqlSegment().replaceAll("\\s+", "").contains("source_id="));
            var values = downstream.getParamNameValuePairs().values();
            assertTrue(values.containsAll(List.of(DRAFT, APPROVED, POSTED)));
            assertFalse(values.contains(REVERSED));
            return rows.stream().filter(doc -> doc.getSourceId() != null && values.contains(doc.getSourceId())
                    && values.contains(doc.getStatus())).count();
        });
        when(mapper.update(any(IncomingEntity.class), any())).thenAnswer(call -> {
            // 替代持久化插件的版本回填，不把旧版本误作下一次提交依据。
            IncomingEntity patch = call.getArgument(0);
            patch.setVersion(patch.getVersion() + 1);
            return 1;
        });
        // 收集真实服务生成的库存与结算流水。
        var journal = new ArrayList<IncomingEventEntity>();
        var events = mock(IncomingEventDao.class);
        when(events.insert(any(IncomingEventEntity.class))).thenAnswer(call -> {
            journal.add(call.getArgument(0));
            return 1;
        });
        var service = new IncomingService(events, warehouses, customers, null, new DataScopeOperations(resolver), resolver,
                fields, null, null, null, periods, mock(IncomingProcesses.class));
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        // 只启用事务回调登记，测试不提交、不发布外部事件。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(user);
        TransactionSynchronizationManager.initSynchronization();
        try {
            // 过期来源版本不得创建第二笔退货。
            var stale = new IncomingAddDTO.Transfer();
            stale.setSourceId(shipped.getId());
            stale.setSourceVersion(1);
            assertThrows(BusinessException.class, () -> service.transfer(stale, RETURN));
            // 审核、撤审、再审都不释放两张草稿的占用。
            service.transition(new IncomingUpdateDTO.Transition(103L, 0), APPROVE);
            service.transition(new IncomingUpdateDTO.Transition(103L, 1), UNAPPROVE);
            service.transition(new IncomingUpdateDTO.Transition(103L, 2), APPROVE);
            assertEquals(new BigDecimal("5"), shipped.getReturnReserved());
            assertTrue(journal.isEmpty());
            // 只有过账才恢复原收货保管量。正结算保持结清。
            service.transition(new IncomingUpdateDTO.Transition(103L, 3), POST);
            assertEquals(other.getQuantity(), shipped.getReturnReserved());
            assertEquals(returned.getQuantity(), shipped.getReturned());
            assertEquals(returned.getQuantity(), receipt.getAvailable());
            assertEquals(BigDecimal.ZERO, shipped.getAvailable());
            // 已审核抵减、已入账抵减分别阻断退货冲销。
            rows.add(credit);
            IncomingService.adjust(returned, false, credit.getQuantity(), BigDecimal.ZERO);
            assertThrows(BusinessException.class, () -> service.transition(new IncomingUpdateDTO.Transition(103L, 4), REVERSE));
            service.transition(new IncomingUpdateDTO.Transition(105L, 0), POST);
            // 抵减过账同步更新退货版本，必须使用新版本以证明是活动下游阻断。
            assertThrows(BusinessException.class, () -> service.transition(new IncomingUpdateDTO.Transition(103L, returned.getVersion()), REVERSE));
            assertEquals(POSTED, returned.getStatus());
            assertEquals(2, journal.size());
            assertEquals(new BigDecimal("-6.300003"), journal.get(1).getFeeDelta());
            // 依原主键逆序冲销，再作废另一张退货草稿。
            service.transition(new IncomingUpdateDTO.Transition(105L, credit.getVersion()), REVERSE);
            service.transition(new IncomingUpdateDTO.Transition(103L, returned.getVersion()), REVERSE);
            assertEquals(other.getQuantity(), shipped.getReturnReserved());
            service.transition(new IncomingUpdateDTO.Transition(104L, 0), CANCEL);
            assertEquals(BigDecimal.ZERO, receipt.getAvailable());
            assertEquals(BigDecimal.ZERO, shipped.getReturned());
            assertEquals(BigDecimal.ZERO, shipped.getReturnReserved());
            assertEquals(BigDecimal.TEN, shipped.getUsed());
            // 两次过账、两次被阻断的冲销和两次实际冲销都要先核原仓期间。
            verify(periods, times(6)).requireMaterialOpen(41L, null, receipt.getDate());
            assertEquals(4, journal.size());
            assertEquals(0, journal.stream().map(IncomingEventEntity::getStockDelta).reduce(BigDecimal.ZERO, BigDecimal::add).signum());
            assertEquals(0, journal.stream().map(IncomingEventEntity::getFeeDelta).reduce(BigDecimal.ZERO, BigDecimal::add).signum());
        } finally {
            // 不执行 afterCommit 回调，不残留上下文。
            TransactionSynchronizationManager.clearSynchronization();
            RequestUtil.remove();
        }
    }

    /** 结算、抵扣和收发每笔冲销严格对冲。 */
    @Test
    void ledgerIsReversible() {
        for (var kind : IncomingKind.values()) {
            var row = batch(kind);
            var normal = IncomingService.event(row, false);
            var opposite = IncomingService.event(row, true);
            assertEquals(0, normal.getStockDelta().add(opposite.getStockDelta()).signum());
            assertEquals(0, normal.getFeeDelta().add(opposite.getFeeDelta()).signum());
        }
        assertEquals(new BigDecimal("-21.000010"), IncomingService.event(batch(CREDIT), false).getFeeDelta());
        assertEquals(BigDecimal.TEN.negate(), IncomingService.event(batch(SHIPMENT), false).getStockDelta());
    }

    /** 审核、过账和冲销不能越级或重放。 */
    @Test
    void transitionsRejectReplay() {
        assertEquals(APPROVED, IncomingService.next(DRAFT, APPROVE));
        assertEquals(DRAFT, IncomingService.next(APPROVED, UNAPPROVE));
        assertEquals(POSTED, IncomingService.next(APPROVED, POST));
        assertEquals(REVERSED, IncomingService.next(POSTED, REVERSE));
        assertThrows(BusinessException.class, () -> IncomingService.next(POSTED, POST));
        assertThrows(BusinessException.class, () -> IncomingService.next(REVERSED, REVERSE));
        assertThrows(BusinessException.class, () -> IncomingService.next(APPROVED, CANCEL));
    }

    /** 核对启动时字段登记及计算权限。 */
    @Test
    void fieldCatalogSeparatesCreateAndEdit() {
        var fields = new FieldAccess(IncomingVO.class, IncomingVO.Create.class, IncomingExcelVO.class,
                IncomingAddDTO.class, IncomingAddDTO.Transfer.class, IncomingAddDTO.DirectReceipt.class, IncomingUpdateDTO.class);
        assertFalse(fields.definition("stockIncoming", "amount").editable());
        assertFalse(fields.definition("stockIncoming", "status").editable());
        assertTrue(fields.definition("stockIncomingCreate", "quantity").editable());
        assertTrue(fields.definition("stockIncoming", "quantity").editable());
        assertFalse(fields.definition("stockIncoming", "settledFee").editable());
        assertFalse(fields.definition("stockIncoming", "sourceId").editable());
        // 主单和专用工序新增填写分别授权，关联文字只映射原工序字段。
        assertTrue(fields.definition("stockIncoming", "incomingProcessIds").editable());
        assertTrue(fields.definition("stockIncomingCreate", "incomingProcessIds").editable());
        assertNull(fields.definition("stockIncoming", "incomingProcessLabels"));
    }

    /** 直收必须同时填写客户工艺、本厂工序和条码，且不能从外部指定板号或来源。 */
    @Test
    void directReceiptRequiresItsOwnBatchAndProcess() throws Exception {
        // 复用真实 Bean Validation 和字段映射，检查父类与子类校验同时生效。
        var input = new IncomingAddDTO.DirectReceipt();
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var missing = validator.validate(input).stream().map(error -> error.getPropertyPath().toString()).toList();
            assertTrue(missing.containsAll(List.of("processId", "processRemark", "barcode", "customerId", "quantity")));
            input.setCustomerId(1L);
            input.setWarehouseId(2L);
            input.setCustomerItem("Q01");
            input.setUnit("件");
            input.setPrice(BigDecimal.ZERO);
            input.setQuantity(BigDecimal.ONE);
            input.setDate(LocalDate.of(2026, 12, 29));
            input.setBarcode("000018");
            input.setProcessId(3L);
            input.setProcessRemark("锁边");
            assertTrue(validator.validate(input).isEmpty());
            var receipt = com.diluxue.diplus.base.common.util.BeanUtil.copy(input, IncomingEntity.class);
            assertEquals("000018", receipt.getBarcode());
            assertEquals("锁边", receipt.getProcessRemark());
            assertNull(receipt.getSourceId());
            assertNull(receipt.getBoardId());
        }
        // 直接收货不能借用普通做板或按板收货权限。
        var endpoint = IncomingController.class.getMethod("createDirectReceipt", IncomingAddDTO.DirectReceipt.class);
        assertArrayEquals(new String[]{"stock:incoming:query", "stock:incoming:directReceive"},
                endpoint.getAnnotation(SaCheckPermission.class).value());
    }

    /** 直收仅允许根单改资料，转单任一来源尚存均须锁定。 */
    @Test
    void onlyUnlinkedReceiptsAreDirect() {
        var receipt = batch(RECEIPT);
        assertTrue(IncomingService.directReceipt(receipt));
        assertEquals(SHIPMENT, IncomingService.target(receipt.getKind(), SHIPMENT));
        assertEquals(BigDecimal.TEN, IncomingService.event(receipt, false).getStockDelta());
        receipt.setSourceId(1L);
        assertFalse(IncomingService.directReceipt(receipt));
        receipt.setSourceId(null);
        receipt.setBoardId(2L);
        assertFalse(IncomingService.directReceipt(receipt));
        assertFalse(IncomingService.directReceipt(batch(BOARD)));
    }

    /** 主表授权布局 -> 排除停用、明细和未入列表字段 -> 逐行翻译且不泄漏人员主键。 */
    @Test
    void exportAppendsOnlyVisibleHeadColumnsAndPreservesGaps() {
        var text = new PageDesignService.Field("ext_note", "标记", PageDesignService.Kind.TEXT, null, "record", false, true, true, false, true);
        var staff = new PageDesignService.Field("ext_user", "跟单", PageDesignService.Kind.USER, null, "record", false, true, true, false, true);
        var detail = new PageDesignService.Field("ext_line", "明细", PageDesignService.Kind.TEXT, null, "rows.lines", false, true, true, false, true);
        var inactive = new PageDesignService.Field("ext_off", "停用", PageDesignService.Kind.TEXT, null, "record", false, true, false, false, true);
        var hidden = new PageDesignService.Field("ext_hidden", "仅详情", PageDesignService.Kind.TEXT, null, "record", false, false, true, false, true);
        var schema = new PageDesignService.Schema(1, List.of(
                new PageDesignService.Visible(text, false, false, List.of()),
                new PageDesignService.Visible(staff, false, false, List.of(new Choice("81", "示例跟单", "A"))),
                new PageDesignService.Visible(detail, false, false, List.of()),
                new PageDesignService.Visible(inactive, false, false, List.of()),
                new PageDesignService.Visible(hidden, false, false, List.of())), List.of(), null);
        var rows = List.of(new IncomingVO(), new IncomingVO(), new IncomingVO());
        for (var row : rows) {
            row.setKind(RECEIPT);
            row.setStatus(POSTED);
            row.setDate(LocalDate.of(2026, 12, 29));
            row.setCreateTime(LocalDateTime.of(2026, 12, 29, 9, 25));
        }
        rows.getFirst().setExtensions(Map.of("ext_note", List.of("#001"), "ext_user", List.of("81"),
                "ext_hidden", List.of("仅详情"), "ext_no_permission", List.of("非授权字段")));
        rows.getLast().setExtensions(Map.of("ext_note", List.of("末行"), "ext_user", List.of("999")));
        var sheet = IncomingService.sheet(rows, schema);
        assertEquals(2, sheet.columns().size());
        assertEquals("标记 [ext_note]", sheet.columns().getFirst().title());
        assertEquals(List.of("#001", "", "末行"), sheet.columns().getFirst().values());
        assertEquals(List.of("示例跟单", "", "不可见"), sheet.columns().getLast().values());
        assertEquals("收货", sheet.rows().getFirst().getKind());
        assertEquals("已过账", sheet.rows().getFirst().getStatus());
        assertEquals("2026-12-29 09:25:00", sheet.rows().getFirst().getCreateTime());
        assertNull(sheet.rows().getFirst().getUpdateTime());
        assertTrue(IncomingService.sheet(rows, new PageDesignService.Schema(1, List.of(), List.of(), null)).columns().isEmpty());
    }

    /** 每个写入口同时需要业务查询权和独立操作权，不能跳过提交锁。 */
    @Test
    void writesRequireIndependentPermissions() {
        var count = 0;
        for (var method : IncomingController.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(PostMapping.class) && !method.isAnnotationPresent(PutMapping.class)) continue;
            var grants = method.getAnnotation(SaCheckPermission.class).value();
            assertEquals(2, grants.length);
            assertEquals("stock:incoming:query", grants[0]);
            assertNotEquals(grants[0], grants[1]);
            assertTrue(method.isAnnotationPresent(RepeatSubmit.class));
            count++;
        }
        assertEquals(12, count);
    }

    /** 不连接数据库，按真实映射解析汇总查询，缺失数据范围不得产生无约束的汇总。 */
    @Test
    void progressRestrictsSheetWarehouseAndOwner() throws IOException {
        var path = "mapper/business/stock/incoming/IncomingDao.xml";
        var config = new Configuration();
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(IncomingDao.class.getName() + ".progress");
        var merged = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 1L, List.of(2L, 3L));
        var sql = statement.getBoundSql(Map.of("board", batch(BOARD), "dataScope", merged)).getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("i.board_id=? AND i.warehouse_id=?"));
        assertTrue(sql.contains("i.department_id IN"));
        assertTrue(sql.contains("OR i.owner_id=?"));
        assertTrue(statement.getBoundSql(Map.of("board", batch(BOARD))).getSql().contains("AND 1=0"));
        // 直收按不可变来源逐级追踪至抵减单，不能按可能复用的条码串批。
        var direct = statement.getBoundSql(Map.of("board", batch(RECEIPT), "dataScope", merged)).getSql();
        assertTrue(direct.contains("child.source_id = parent.id"));
        assertTrue(direct.contains("parent.hops < 3"));
        assertTrue(direct.contains("child.deleted = 0"));
        assertTrue(direct.contains("i.board_id IS NULL"));
        assertTrue(direct.contains("i.department_id IN"));
        assertFalse(direct.contains("barcode"));
        assertTrue(statement.getBoundSql(Map.of("board", batch(RECEIPT))).getSql().contains("AND 1=0"));
    }
}
