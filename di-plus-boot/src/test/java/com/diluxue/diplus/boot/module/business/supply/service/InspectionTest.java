package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import java.util.stream.LongStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 检验单独立授权、抽检限额和新旧来源兼容。
 * @author Codex
 * @since 2026/12/28
 */
class InspectionTest {
    /** 前一百条来源有一条不可见 -> 仅复核本段候选的上游 -> 再读下一段补齐并保持原有顺序。 */
    @Test
    void linkedInspectionsApplySourceScopeBeforeCountingOneHundredVisibleRows() {
        // 用真实 lambda 字段映射和数据权限包装器，持久层按段返回候选。
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "inspectionLinkPage");
        builder.setCurrentNamespace("inspectionLinkPage");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
        // 让入口和字段检查通过，只在获取来源授权时排除第一条。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 本人额外关联范围只用于目标检验单，原收货和采购仍须使用各自操作范围。
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
            when(resolver.read(any())).thenReturn(all);
            when(resolver.resolve(any())).thenReturn(all);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            // 每段仅能使用已收敛的候选主键。空集合在来源接口中另有全量含义。
            var dao = mock(SupplyDao.class);
            var first = LongStream.rangeClosed(1, 100).boxed().toList();
            var second = List.of(101L, 102L);
            doAnswer(call -> {
                // 按原排序分两段返回，第三段不应触发。
                Page<SupplyRecord> page = call.getArgument(0);
                assertFalse(page.searchCount());
                assertEquals(100, page.getSize());
                var ids = page.getCurrent() == 1 ? first : second;
                return page.setRecords(ids.stream().map(id -> claim(id, SupplyKind.FabricQuality, "1")).toList());
            }).when(dao).selectPage(any(), any());
            // 第一段的首条不可查，第二段以相反顺序返回授权集合，不能据此重排原始记录。
            when(dao.inspectionReferences(false, all, all, all, first)).thenReturn(first.subList(1, first.size()));
            when(dao.inspectionReferences(false, all, all, all, second)).thenReturn(second.reversed());
            // 执行真实入口，避免只测试无权限约束的私有集合运算。
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                    null, null, null, null, null, null, null, null, null);
            var result = service.inspections(SupplyKind.FabricQuality, 7L, null);
            assertEquals(100, result.size());
            assertEquals("2", result.getFirst().id());
            assertEquals("101", result.getLast().id());
            verify(dao, times(2)).selectPage(any(), any());
            verify(dao).independentInspections(eq(false), anyMap(), eq(first));
            verify(dao, never()).inspectionReferences(anyBoolean(), any(), any(), any(), eq(List.of()));
            verify(resolver).read(DataScopeTypeEnum.SUPPLY_FABRIC_QUALITY);
            verify(resolver, never()).read(DataScopeTypeEnum.SUPPLY_RECEIPT);
        } finally {
            // 后续用例必须按各自身份重新核权。
            RequestUtil.remove();
        }
    }

    /** 当前收货与两张入库引用同一物料 -> 空检验方向不扫描来源 -> 重开撤权后仅隐藏入库的检验入口。 */
    @Test
    void emptyTraceBranchesDoNotScanSourcesOrBorrowAnotherRowsMaterialGrant() {
        // 批量选列需要供给单及物料的字段映射。
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "inspectionTrace");
        builder.setCurrentNamespace("inspectionTrace");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
        TableInfoHelper.initTableInfo(builder, MaterialItemEntity.class);
        // 当前用户有入口操作权限，独立撤销入库单物料字段。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 单据和档案分别经相同的真实权限包装器。
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
            when(resolver.read(any())).thenReturn(all);
            when(resolver.resolve(any())).thenReturn(all);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            // 三张单据使用同一个面料档案，追溯不应逐张查询档案。
            var receipt = claim(1, SupplyKind.Receipt, "5");
            receipt.materialId = 7L;
            var inbound = List.of(claim(2, SupplyKind.Inbound, "2"), claim(3, SupplyKind.Inbound, "3"));
            inbound.forEach(row -> row.materialId = receipt.materialId);
            var items = mock(MaterialItemDao.class);
            var item = new MaterialItemEntity();
            item.setId(receipt.materialId);
            item.setAccessoryFlag(false);
            when(items.selectList(any())).thenReturn(List.of(item));
            // 三种检验入口均无直接关联，仅最后一个入库方向有数据。
            var dao = mock(SupplyDao.class);
            var origin = new Page<SupplyRecord>(1, 1, false).setRecords(List.of(receipt));
            var empty = new Page<SupplyRecord>(1, 100, false);
            var children = new Page<SupplyRecord>(1, 100, false).setRecords(inbound);
            doReturn(origin, empty, empty, empty, children, origin, empty, empty, empty, children)
                    .when(dao).selectPage(any(), any());
            // 两次调用必须复核档案，不能使用上次调用的结果。
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                    null, null, null, null, null, items, null, null, null);
            var full = service.links(SupplyKind.Receipt, receipt.id);
            assertEquals(3, full.size());
            full.forEach(row -> assertEquals(SupplyKind.FabricQuality.name(), row.inspectionKind()));
            verify(items).selectList(any());
            // 原单物料仍有权，但入库表的物料查看权被撤销。
            when(fields.canView(SupplyKind.Inbound.resource, "materialId")).thenReturn(false);
            var limited = service.links(SupplyKind.Receipt, receipt.id);
            assertEquals(SupplyKind.FabricQuality.name(), limited.getFirst().inspectionKind());
            assertNull(limited.get(1).inspectionKind());
            assertNull(limited.getLast().inspectionKind());
            verify(items, times(2)).selectList(any());
            verify(dao, never()).inspectionReferences(anyBoolean(), any(), any(), any(), any());
            verify(dao, never()).independentInspections(anyBoolean(), anyMap(), any());
        } finally {
            // 避免保留高权限身份。
            RequestUtil.remove();
        }
    }

    /** 批量审核只能使用唯一的主键和现有版本，不能借审核改写字段或动态列。 */
    @Test
    void approvalBatchChecksIdentityAndPayloadBeforeExecution() {
        var valid = new SupplyService.Command(9007199254740993L, 0, null, null);
        SupplyService.validateInspectionApprovals(List.of(valid, new SupplyService.Command(2L, 1, null, null)));
        for (var invalid : List.of(valid,
                new SupplyService.Command(null, 1, null, null),
                new SupplyService.Command(3L, -1, null, null),
                new SupplyService.Command(4L, null, null, null),
                new SupplyService.Command(5L, 1, Map.of("rejected", "0"), null),
                new SupplyService.Command(6L, 1, null, Map.of("lot", List.of("x"))))) {
            assertThrows(BusinessException.class, () -> SupplyService.validateInspectionApprovals(List.of(valid, invalid)));
        }
        assertThrows(BusinessException.class, () -> SupplyService.validateInspectionApprovals(List.of()));
        assertThrows(BusinessException.class, () -> SupplyService.validateInspectionApprovals(
                java.util.stream.LongStream.rangeClosed(1, 51)
                        .mapToObj(id -> new SupplyService.Command(id, 0, null, null)).toList()));
    }

    /** 构造同一批次的质检占用，默认全检 -> 初始化不良数为零。 */
    private static SupplyRecord claim(long id, SupplyKind kind, String quantity) {
        // 金额精度无关，按收货单位原精度测试。
        var row = new SupplyRecord();
        row.id = id;
        // 用业务枚举对应存量类型。
        row.kind = kind.name();
        row.status = "DRAFT";
        row.inspectionType = "FULL";
        // 不将十进制数量转换成浮点数。
        row.quantity = new BigDecimal(quantity);
        row.rejected = BigDecimal.ZERO;
        return row;
    }

    /** 三入口共同占用 -> 剔除本单、冲销及非检验类型 -> 确认入库和不良退货可承接全部类型。 */
    @Test
    void sharesReceiptLimitAndPreservesOldQuality() {
        // 假设历史批次曾被冲销。
        var reversed = claim(4, SupplyKind.Quality, "100");
        reversed.status = "REVERSED";
        // 保留三种类型的有效草稿与一张无关单。
        var claims = List.of(claim(1, SupplyKind.Quality, "1.3"), claim(2, SupplyKind.FabricQuality, "2.65"),
                claim(3, SupplyKind.AccessoryQuality, "4.5"), reversed, claim(5, SupplyKind.Return, "2.2"));
        // 新增必须扣减所有旧占用。
        assertEquals(new BigDecimal("8.45"), SupplyService.inspected(claims, null));
        // 编辑仅排除自身。
        assertEquals(new BigDecimal("5.8"), SupplyService.inspected(claims, 2L));
        // 合格及不良品分流均使用相同检验来源。
        assertEquals(List.of("Quality", "FabricQuality", "AccessoryQuality"), SupplyKind.Inbound.sources);
        // 不良品也能退回新旧的三类质检。
        assertEquals(SupplyKind.Inbound.sources, SupplyKind.Reject.sources);
    }

    /** 全检成功 -> 非法方式和多填抽检量拒绝 -> 抽检的实检量和不良量均守边界。 */
    @Test
    void checksActualSamplesAndRejectsInvalidMode() {
        // 最小实测样例允许十位小数。
        var row = claim(1, SupplyKind.FabricQuality, "5");
        // 全检无抽检数。
        assertDoesNotThrow(() -> SupplyService.checkInspection(row));
        // 未登记类型不能静默按全检处理。
        row.inspectionType = "UNREGISTERED";
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
        row.inspectionType = "SAMPLE";
        // 抽检不能漏填。
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
        for (String value : List.of("0", "-1", "5.0000000001")) {
            // 实抽必须为正且不超过覆盖量。
            row.sampleQuantity = new BigDecimal(value);
            // 非法抽检数不得进入审批。
            assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
        }
        // 不良数刚好超过实抽量，仍不得保存。
        row.sampleQuantity = new BigDecimal("1.25");
        row.rejected = new BigDecimal("1.2500000001");
        row.defect = "色差";
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
        // 抽样全不合格允许记录。
        row.rejected = row.sampleQuantity;
        assertDoesNotThrow(() -> SupplyService.checkInspection(row));
        // 超过零时原因不可清空。
        row.defect = "  ";
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
        row.rejected = BigDecimal.ZERO;
        row.inspectionType = "FULL";
        // 全检不能夹带实抽量。
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(row));
    }

    /** 注册实际继承目录 -> 核验只读计算列及独立新增、修改权限。 */
    @Test
    void independentCatalogsWithReadOnlyResult() {
        // 复现同一应用中三个质检入口同时注册。
        var fields = new FieldAccess(SupplyFields.Quality.class, SupplyFields.QualityCreate.class,
                SupplyFields.FabricQuality.class, SupplyFields.FabricQualityCreate.class,
                SupplyFields.AccessoryQuality.class, SupplyFields.AccessoryQualityCreate.class);
        // 两个新入口的字段授权相互隔离。
        for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
            // 原单输入和新增输入仅共享字段标识。
            for (var key : kind.inputs) {
                // 更新入口有独立可修改授权。
                assertTrue(fields.definition(kind.resource, key).editable());
                // 新增入口不复用编辑授权。
                assertTrue(fields.definition(kind.resource + "Create", key).editable());
            }
            // 所有计算值和状态列禁止客户端写入。
            for (var key : List.of("number", "status", "result", "accepted", "createTime", "updateTime")) {
                // 只读字段注册独立查看权。
                assertFalse(fields.definition(kind.resource, key).editable());
                // 请求白名单中不得包含只读字段。
                assertFalse(kind.inputs.contains(key));
            }
        }
        // 旧入口没有跨模块的检验员可见权。
        assertNull(fields.definition(SupplyKind.Quality.resource, "inspectorId"));
    }

    /** 已持久化员工在读取时被裁剪 -> 拒绝带该映射的通知 -> 仅查询使用固定人员列。 */
    @Test
    void inspectorPermissionsAreCheckedAfterProjection() {
        // 已关联员工但无权显示姓名。
        var row = claim(1, SupplyKind.AccessoryQuality, "10");
        row.inspectorId = 9007199254740993L;
        // 禁止隐藏字段通过关联映射发送。
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), Set.of("inspectorId")));
        // 授权的主键按字符串保留精度。
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of("inspectorId", "9007199254740993"), Set.of("inspectorId")));
        // 人员条件列由服务端决定。
        assertEquals("inspector_id IN ({0})", DataScopeOperations.personCondition("inspectorId", "{0}"));
    }

    /** 模拟来源撤权 -> 检查关联属性被逐项裁剪及来源主键交集为空 -> 禁止工作簿发现记录。 */
    @Test
    void lostReceiptAndInspectorGrantsAreNotBorrowedFromTarget() {
        // 身份只让操作权限通过，以便独立验证字段权限。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        // 物料前检允许独立查询，用显式交互断言确保不会触发收货分支。
        var dao = mock(SupplyDao.class);
        var resolver = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 从真实收货字段撤回批次查看。
        when(fields.canView("supplyReceipt", "batch")).thenReturn(false);
        // 当前入口自己的数量未被撤回。
        var service = new SupplyService(dao, null, fields, null, null, resolver, null, null, null,
                null, null, null, null, null, null);
        // 在当前线程放入测试账户，结束后清除。
        RequestUtil.setRequestUser(user);
        try {
            for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
                // 收货批次授权独立，检验量仍由本单控制。
                assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "view", kind, "batch"));
                assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "view", kind, "quantity"));
                // 撤销来源物料权限后不应继续查询收到的主键。
                when(fields.canView("supplyReceipt", "materialId")).thenReturn(false);
                assertTrue(service.inspectionIds(kind, List.of(15L)).isEmpty());
                // 物料直检与收货来源权限完全分离，不能用独立入口偷偷查收货。
                verify(dao, never()).inspectionReferences(anyBoolean(), any(), any(), any(), any());
                verify(dao).independentInspections(eq(kind == SupplyKind.AccessoryQuality), anyMap(), eq(List.of(15L)));
                // 员工姓名未授权，候选也不得返回主键。
                when(fields.canView("systemUser", "realName")).thenReturn(false);
                assertTrue(service.options(kind, "inspectorId", null, null).isEmpty());
            }
        } finally {
            // 不污染其他用例的身份。
            RequestUtil.remove();
        }
    }

    /** 收货转入检验也返回授权卷号。拒绝借收货查询权获知受限送货卷号。 */
    @Test
    void receiptCarriesOnlyVisibleRolls() throws IOException {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var dao = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of());
        when(resolver.resolve(any())).thenReturn(self);
        var service = new SupplyService(dao, null, fields, null, null, resolver, null, null, null,
                null, null, null, null, null, null);
        var filter = new InspectionSearchDTO();
        filter.setSourceType(InspectionSource.RECEIPT);
        var source = claim(8, SupplyKind.Receipt, "12.50");
        source.materialId = 9L;
        source.number = "R-8";
        source.rollNumber = "ROLL-12";
        var sql = mapper().getMappedStatement(SupplyDao.class.getName() + ".inspectionSources");
        when(dao.inspectionSources(eq(false), anyMap(), eq(filter), eq(true))).thenAnswer(args -> {
            Map<String, ResolvedDataScope> access = args.getArgument(1);
            var bound = sql.getBoundSql(Map.of("accessory", false, "filter", filter, "access", access, "showName", true))
                    .getSql().replaceAll("\\s+", " ");
            if (access.containsKey("deliveryRoll")) {
                assertTrue(bound.contains("LEFT JOIN supply_record d ON d.id=r.source_id"));
                assertTrue(bound.contains("d.purchase_id=l.id") && bound.contains("d.batch=r.batch"));
                assertTrue(bound.contains("d.kind= 'FabricDelivery'") && bound.contains("d.create_by = ?"));
            } else assertFalse(bound.contains("d.roll_number"));
            return List.of(source);
        });
        RequestUtil.setRequestUser(user);
        try {
            var kind = SupplyKind.FabricQuality;
            assertEquals("ROLL-12", service.inspectionSources(kind, filter).getFirst().rollNumber());
            for (var key : Map.of("supplyReceipt", "sourceId", "supplyFabricDelivery", "rollNumber",
                    "supplyFabricQuality", "rollNo").entrySet()) {
                when(fields.canView(key.getKey(), key.getValue())).thenReturn(false);
                assertNull(service.inspectionSources(kind, filter).getFirst().rollNumber());
                when(fields.canView(key.getKey(), key.getValue())).thenReturn(true);
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 采购检验保留行键，物料、采购和实际供货单据的主键按授权独立返回。 */
    @Test
    void inspectionChoicesResolveOnlyAuthorizedSourceHeaders() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var dao = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of()));
        var service = new SupplyService(dao, null, fields, null, null, resolver, null, null, null, null, null, null, null, null, null);
        var filter = new InspectionSearchDTO();
        var source = claim(8, SupplyKind.Receipt, "12.50");
        source.materialId = 9L;
        source.purchaseOrderId = 9007199254740993L;
        source.number = "P-8";
        source.name = "辅料";
        when(dao.inspectionSources(eq(true), anyMap(), eq(filter), anyBoolean())).thenReturn(List.of(source));
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            var kind = SupplyKind.AccessoryQuality;
            filter.setSourceType(InspectionSource.PURCHASE);
            var option = service.inspectionSources(kind, filter).getFirst();
            assertEquals("8", option.value());
            var order = new SupplyFields.Reference("accessoryPurchase", "9007199254740993");
            var item = new SupplyFields.Reference("materialAccessory", "9");
            assertEquals(Map.of("sourceId", order, "materialId", item), option.referenceKeys());
            // 物料无权时不能从引用映射回填物料键。缺少采购头也不能把第 8 行当作第 8 张采购单。
            when(fields.canView(kind.resource, "materialId")).thenReturn(false);
            assertEquals(Map.of("sourceId", order), service.inspectionSources(kind, filter).getFirst().referenceKeys());
            source.purchaseOrderId = null;
            assertNull(service.inspectionSources(kind, filter).getFirst().referenceKeys());
            when(fields.canView(kind.resource, "materialId")).thenReturn(true);
            // 不同来源即使有相同主键也只能返回该分支中已校验的归属。
            for (var branch : Map.of(InspectionSource.DELIVERY, "supplyAccessoryDelivery",
                    InspectionSource.RECEIPT, "supplyReceipt", InspectionSource.INBOUND, "supplyInbound").entrySet()) {
                filter.setSourceType(branch.getKey());
                assertEquals(Map.of("sourceId", new SupplyFields.Reference(branch.getValue(), "8"), "materialId", item),
                        service.inspectionSources(kind, filter).getFirst().referenceKeys());
            }
            filter.setSourceType(InspectionSource.MATERIAL);
            source.id = source.materialId;
            assertEquals(Map.of("sourceId", item, "materialId", item), service.inspectionSources(kind, filter).getFirst().referenceKeys());
            // 默认收货可保留原标签，不能让未授权来源类型通过新增字段外泄。
            filter.setSourceType(InspectionSource.RECEIPT);
            when(fields.canView(kind.resource, "sourceType")).thenReturn(false);
            assertEquals(Map.of("materialId", item), service.inspectionSources(kind, filter).getFirst().referenceKeys());
            // 应用代办即使保留管理端标记也不得获取管理端引用。
            RequestUtil.setOpenAccount(371L);
            assertNull(service.inspectionSources(kind, filter).getFirst().referenceKeys());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 模板、候选、批量建单及写入都必须校验采购行物流字段和供应商姓名。 */
    @Test
    void missingPurchaseLogisticsGrantsBlockTemplatesAndCandidates() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new SupplyService(null, null, fields, null, null, null, null, null, null,
                null, null, null, null, null, null);
        var workbook = new DeliveryWorkbookService(null, null, null, null, service, fields, null);
        RequestUtil.setRequestUser(user);
        try {
            for (var kind : List.of(SupplyKind.FabricDelivery, SupplyKind.AccessoryDelivery)) {
                var order = kind == SupplyKind.FabricDelivery ? OrderKind.FABRIC_PURCHASE : OrderKind.ACCESSORY_PURCHASE;
                workbook.requireImport(kind);
                for (var key : List.of("unitName", "colorCode", "color", "spec", "partyId", "name")) {
                    String resource = switch (key) {
                        case "partyId" -> order.resource;
                        case "name" -> "partnerSupplier";
                        default -> order.resource + "Line";
                    };
                    when(fields.canView(resource, key)).thenReturn(false);
                    assertThrows(BusinessException.class, () -> workbook.requireImport(kind));
                    assertThrows(BusinessException.class, () -> service.options(kind, "purchaseId", null, null));
                    when(fields.canView(resource, key)).thenReturn(true);
                }
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 加载实际映射 -> 仅解析 SQL 模板，不创建数据库会话。 */
    private Configuration mapper() throws IOException {
        // 加载生产 XML，验证静态 include 和参数绑定后的结果。
        var configuration = new Configuration();
        // 仅使用类路径映射，不创建数据库会话。
        for (String path : List.of("mapper/business/notice/NoticeClaimDao.xml", "mapper/business/supply/SupplyDao.xml")) {
            // 使用实际的供货查询及其配库片段，不连接数据库。
            try (var input = Resources.getResourceAsStream(path)) {
                // 注册查询供离线渲染。
                new XMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        return configuration;
    }

    /** 真实映射逐类渲染 -> 校验不同来源只受实际业务范围约束，复检不得走收货占用。 */
    @Test
    void candidatesFilterEachSourceBeforeApplyingLimit() throws IOException {
        // 仅解析参数化语句，不使用共享库。
        var mapper = mapper();
        var candidates = mapper.getMappedStatement(SupplyDao.class.getName() + ".inspectionSources");
        // 控制各单据仅本人，且仓库查询与操作必须同时命中。
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of());
        var warehouse = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(3L));
        var access = Map.of("material", self, "purchase", self, "receipt", self, "inbound", self,
                "warehouse", warehouse, "operate", warehouse);
        // 同一组条件分别核对四种来源。
        var filter = new InspectionSearchDTO();
        filter.setMaterialId(12L);
        filter.setKeyword("样例");
        for (var type : InspectionSource.values()) {
            // 强制走对应动态 SQL 分支。
            filter.setSourceType(type);
            var sql = candidates.getBoundSql(Map.of("accessory", false, "filter", filter, "access", access, "showName", true))
                    .getSql().replaceAll("\\s+", " ");
            // 物料始终有范围，只有实际采购相关来源需要采购范围。
            assertTrue(sql.contains("m.create_by = ?") && sql.contains("m.id=?"));
            assertEquals(type != InspectionSource.MATERIAL, sql.contains("p.create_by = ?"));
            assertEquals(type == InspectionSource.PURCHASE, sql.contains("p.id AS purchase_order_id"));
            // 收货与复检分别只认已审收货和已过账入库。
            assertEquals(type == InspectionSource.RECEIPT, sql.contains("SUM(c.quantity)"));
            assertEquals(type == InspectionSource.INBOUND, sql.contains("r.status='POSTED'"));
            if (type == InspectionSource.RECEIPT || type == InspectionSource.INBOUND) {
                // 仓库双重授权均出现在候选中。
                assertTrue(sql.contains("r.create_by = ?"));
                assertNotEquals(sql.indexOf("r.warehouse_id IN"), sql.lastIndexOf("r.warehouse_id IN"));
            }
            // 先按范围和可用量计算，再截断候选。
            assertTrue(sql.contains("result.quantity > 0") && sql.endsWith("LIMIT 100"));
        }
        // 无采购和仓库权限的用户只能查可见物料独立检验。
        var history = mapper.getMappedStatement(SupplyDao.class.getName() + ".independentInspections")
                .getBoundSql(Map.of("accessory", true, "access", Map.of("material", self), "documents", List.of(5L)))
                .getSql().replaceAll("\\s+", " ");
        assertTrue(history.contains("q.source_type='MATERIAL'") && history.contains("m.create_by = ?"));
        assertNotEquals(history.indexOf("AND 1=0"), history.lastIndexOf("AND 1=0"));
    }

    /** 先核对历史收货与新单共同占用 -> 三类独立检验均不增加合格额度 -> 免检只接受零不良收货。 */
    @Test
    void independentInspectionsNeverConsumeReceiptsOrQualifyForExemption() {
        // 免检只生成一次合格量，不记录实抽数。
        var receipt = claim(1, SupplyKind.FabricQuality, "1.225");
        receipt.sourceType = "RECEIPT";
        receipt.inspectionType = "EXEMPT";
        assertDoesNotThrow(() -> SupplyService.checkInspection(receipt));
        receipt.rejected = BigDecimal.ONE;
        receipt.defect = "污渍";
        assertThrows(BusinessException.class, () -> SupplyService.checkInspection(receipt));
        receipt.rejected = BigDecimal.ZERO;
        // 其他来源即使使用相同编号也不产生收货占用。
        for (var type : List.of("PURCHASE", "MATERIAL", "INBOUND")) {
            var independent = claim(2, SupplyKind.FabricQuality, "3.75");
            independent.sourceType = type;
            independent.inspectionType = "EXEMPT";
            assertThrows(BusinessException.class, () -> SupplyService.checkInspection(independent));
            assertEquals(receipt.quantity, SupplyService.inspected(List.of(receipt, independent), null));
        }
    }

    /** 主键按输入顺序无损解析 -> 无效、重复和过量引用拒绝 -> 外发不得漏图。 */
    @Test
    void imageReferencesRequireExactKeysAndAuthorizedPreviews() {
        // 主键可以超过 JavaScript 安全整数上限。
        assertEquals(List.of(9007199254740993L, 7L), SupplyService.imageIds("9007199254740993,7"));
        for (String value : List.of("0", "1,1", "01", "1,", "1,,3", "9223372036854775808", "1,2,3,4,5,6,7,8,9,10")) {
            assertThrows(BusinessException.class, () -> SupplyService.imageIds(value));
        }
        // 任何缺失的预览都不允许静默漏发。
        var row = claim(1, SupplyKind.AccessoryQuality, "5");
        row.defectImages = "2,3";
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row,
                Map.of("defectImages", "2,3", "defectFiles", List.of("2")), Set.of("defectImages")));
    }

    /** 筛选及改免检均通过业务入口检查，不可借已保存的免检绕过撤权。 */
    @Test
    void pageFiltersAndExemptWithdrawalRequireIndependentGrants() {
        // 隐藏检验方式、来源类型，但保留查询。
        var user = mock(RequestUser.class);
        var fields = mock(FieldAccess.class);
        var permission = new UserPermission();
        permission.setPermissionList(List.of("supply:fabricquality:query", "supply:fabricquality:update"));
        var service = new SupplyService(null, null, fields, null, null, null, null, null, null,
                null, null, null, null, null, null);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permission);
        try {
            // 激活任一隐藏条件，均须在查询数据库之前拒绝。
            var filter = new SupplyQueryDTO();
            filter.setPageNum(1L);
            filter.setPageSize(20L);
            filter.setSourceType(InspectionSource.MATERIAL);
            assertThrows(BusinessException.class, () -> service.page(SupplyKind.FabricQuality, filter, null));
            filter.setSourceType(null);
            filter.setInspectionType(InspectionType.EXEMPT);
            assertThrows(BusinessException.class, () -> service.page(SupplyKind.FabricQuality, filter, null));
            // 改回全检不能借普通修改权取消免检。
            var previous = claim(1, SupplyKind.FabricQuality, "1");
            previous.inspectionType = InspectionType.EXEMPT.name();
            var current = claim(1, SupplyKind.FabricQuality, "1");
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                    "validateInspectionPatch", SupplyKind.FabricQuality, current, previous, Map.of("inspectionType", "FULL")));
        } finally {
            // 释放模拟身份，避免污染其他测试。
            RequestUtil.remove();
        }
    }

    /** 解析真实映射 -> 渲染三层来源范围 -> 验证收货、历史检验和无权分支，整个测试不连接数据库。 */
    @Test
    void mapperScopesBeforeCountingAndSeparatesArchive() throws IOException {
        // 精确定位新查询。
        var query = mapper().getMappedStatement(SupplyDao.class.getName() + ".inspectionReferences");
        // 同时覆盖本人、指定部门与混合范围。
        var params = new HashMap<String, Object>();
        params.put("accessory", true);
        // 收货限本人。
        params.put("receipt", new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of()));
        // 采购只取指定部门。
        params.put("purchase", new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 1L, List.of(2L)));
        // 物料允许本人加部门。
        params.put("material", new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 1L, List.of(2L)));
        // 收货候选不能包含已占满或未审核的来源。
        var receipt = query.getBoundSql(params);
        // 校验静态参数名已展开，真实数值采用参数绑定。
        assertTrue(receipt.getParameterMappings().stream().anyMatch(p -> p.getProperty().equals("receipt.userId")));
        // 三层范围各自限制对应的表别名。
        for (String part : List.of("r.create_by = ?", "p.department_id IN", "m.department_id IN",
                "OR m.create_by = ?", "'ACCESSORY_PURCHASE'", "SUM(c.quantity)", "r.status='APPROVED'")) {
            // 任一来源范围缺失都会导致下拉越界。
            assertTrue(receipt.getSql().contains(part), part);
        }
        // 已有检验不能因本单耗尽可检量而被隐藏。
        params.put("documents", List.of(31L));
        params.put("accessory", false);
        params.put("receipt", new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        // 缺失收货权限时收敛为空。
        var history = query.getBoundSql(params).getSql();
        assertTrue(history.contains("q.id IN") && history.contains("'FabricQuality'") && history.contains("AND 1=0"));
        // 历史回显不要求来源尚有余量。
        assertFalse(history.contains("SUM(c.quantity)"));
    }

    /** 缺转单权时拒绝 -> 缺操作仓时无候选 -> 有权时仅显示对应方向净余量。 */
    @Test
    void requiresDestinationTransferAndWarehouseBeforeOfferingQuantities() {
        // 测试普通员工，分别调整目标授权和可操作仓库。
        var user = mock(RequestUser.class);
        var permission = new UserPermission();
        var fields = mock(FieldAccess.class);
        // 保持字段可见，独立验证操作和仓库范围。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 只对仓库操作权设置限制。
        var resolver = mock(DataScopeResolver.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        var none = new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of());
        var warehouse = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(3L));
        when(resolver.resolve(any())).thenReturn(all);
        // 旧质检来源的标签需使用服务端已扣量的 quantity。
        var dao = mock(SupplyDao.class);
        var service = new SupplyService(dao, null, fields, null, null, resolver, null, null, null,
                null, null, null, null, null, null);
        RequestUtil.setRequestUser(user);
        try {
            for (var target : List.of(SupplyKind.Inbound, SupplyKind.Reject)) {
                // 未授转单，只看得到本人目标单据。
                permission.setPermissionList(List.of(target.permission + "query", "supply:quality:query", "basic:warehouse:query"));
                RequestUtil.setPermissionSource(() -> permission);
                assertThrows(BusinessException.class, () -> service.options(target, "sourceId", null, null));
                // 库位接口也不能通过质检主键反查仓库。
                if (target == SupplyKind.Inbound) {
                    assertThrows(BusinessException.class, () -> service.options(target, "binId", 11L, null));
                }
                // 仅有仓库查询权的用户没有可转来源。
                permission.setPermissionList(List.of(target.permission + "query", target.permission + "transfer",
                        "supply:quality:query", "basic:warehouse:query"));
                RequestUtil.setPermissionSource(() -> permission);
                when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(none);
                assertTrue(service.options(target, "sourceId", null, null).isEmpty());
                // 恢复仓库操作权，模拟两种方向下分别剩余的数量。
                when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(warehouse);
                var row = claim(11L, SupplyKind.Quality, target == SupplyKind.Inbound ? "8.10" : "0.20");
                row.number = "IQ11";
                when(dao.qualityOptions(target.name(), null, Map.of("Quality", all), List.of(all, warehouse), List.of()))
                        .thenReturn(List.of(row));
                // 后端标签明确为净余量，不会再次减去不良数。
                String suffix = target == SupplyKind.Inbound ? "可入库 8.1" : "可退货 0.2";
                assertEquals(List.of(new SupplyService.Option("11", "IQ11 · " + suffix)),
                        service.options(target, "sourceId", null, null));
            }
        } finally {
            // 权限不跨测试共享。
            RequestUtil.remove();
        }
    }

    /** 实际渲染两种目标的查询 -> 检查有效占用、双仓范围和净量过滤先于排序、截断。 */
    @Test
    void remainingQuantityFiltersBeforeLimitForBothTargets() throws IOException {
        // 从业务 Mapper 生成参数化 SQL。
        var query = mapper().getMappedStatement(SupplyDao.class.getName() + ".qualityOptions");
        // 原质检只限本人，新检验单追加上游主键交集。
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of());
        var warehouse = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(3L));
        for (String target : List.of("Inbound", "Reject")) {
            // 保持两种仓库范围独立传入。
            var bound = query.getBoundSql(Map.of("target", target, "keyword", "IQ", "warehouses", List.of(warehouse, warehouse),
                    "documents", List.of(11L, 12L), "sources", Map.of("Quality", self, "FabricQuality", self)));
            // 只压缩空白，保留业务表达式。
            String sql = bound.getSql().replaceAll("\\s+", " ");
            // 合格和不合格分别扣减本方向已占量。
            assertEquals(target.equals("Inbound"), sql.contains("q.quantity - COALESCE(q.rejected,0)"));
            assertTrue(sql.contains("COALESCE(q.rejected,0) - (SELECT COALESCE(SUM(c.quantity),0)"));
            assertTrue(sql.contains("c.deleted=0 AND c.status IN ('DRAFT','APPROVED','POSTED')"));
            // 两个池各自包含不同的入库方式，不得将所有入库量直接扣在同一个方向上。
            assertEquals(target.equals("Inbound"), sql.contains("c.kind='Inbound' AND (c.inbound_mode IS NULL OR c.inbound_mode='FRAME')"));
            assertEquals(target.equals("Reject"), sql.contains("c.kind='Reject' OR (c.kind='Inbound' AND c.inbound_mode='DEVIATION')"));
            // 不得出现未授权的辅料检验分支。
            assertTrue(sql.contains("q.kind='Quality'") && sql.contains("q.kind='FabricQuality'") && !sql.contains("AccessoryQuality"));
            // 两个仓库集合必须共同限制目标范围。
            assertNotEquals(sql.indexOf("q.warehouse_id IN"), sql.lastIndexOf("q.warehouse_id IN"));
            assertTrue(sql.contains("WHERE t.remaining>0 ORDER BY t.create_time DESC,t.id DESC LIMIT 100"));
            // 绑定参数名必须已展开到静态映射。
            assertTrue(bound.getParameterMappings().stream().anyMatch(p -> p.getProperty().equals("sources.Quality.userId")));
        }
    }

    /** 锁定真实员工 -> 并发删除、停用和专用账号均拒绝 -> 仅有效员工可通过。 */
    @Test
    void saveLocksInspectorAndRejectsAnAccountThatDisappeared() {
        // 采购和物料均满足面料要求，单独改变员工锁定结果。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var orders = mock(TradeOrderDao.class);
        var purchase = new TradeOrderEntity();
        purchase.setKind("FABRIC_PURCHASE");
        when(orders.selectById(9L)).thenReturn(purchase);
        var items = mock(MaterialItemDao.class);
        when(items.accessory(4L)).thenReturn(false);
        // 本人范围只能选择当前员工。
        var resolver = mock(DataScopeResolver.class);
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.USER)).thenReturn(self);
        var users = mock(UserDao.class);
        var service = new SupplyService(null, null, fields, null, null, resolver, orders, null, null,
                null, null, items, null, null, null);
        ReflectionTestUtils.setField(service, "users", users);
        var row = claim(12L, SupplyKind.FabricQuality, "2");
        row.purchaseOrderId = 9L;
        row.materialId = 4L;
        row.inspectorId = 1L;
        RequestUtil.setRequestUser(user);
        try {
            // 模拟候选加载后该员工被删除，锁定返回空。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyInspection", SupplyKind.FabricQuality, row));
            var inspector = new UserEntity();
            inspector.setRealName("检验员");
            inspector.setDisabledFlag(true);
            inspector.setUserUid("staff");
            when(users.lockTarget(1L, self)).thenReturn(inspector);
            // 锁定到停用员工和开放账户时均不能保存。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyInspection", SupplyKind.FabricQuality, row));
            inspector.setDisabledFlag(false);
            inspector.setUserUid("OPEN:service");
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyInspection", SupplyKind.FabricQuality, row));
            // 仅真实有效的员工可参与审批。
            inspector.setUserUid("staff");
            ReflectionTestUtils.invokeMethod(service, "verifyInspection", SupplyKind.FabricQuality, row);
            verify(users, times(4)).lockTarget(1L, self);
        } finally {
            RequestUtil.remove();
        }
    }
}
