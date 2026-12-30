package com.diluxue.diplus.boot.module.business.stock.incoming.service;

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
                null, null, null, null);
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
