package com.diluxue.diplus.boot.module.business;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostExcelVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerExcelVO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewRetryDTO;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.IncomingAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemFactoryVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证业务单据、日历和报表的字段目录、业务编号及建档范围。 */
class WorkflowRegistrationTest {
    /** 逐项核对持久化编码，避免新增业务与原权限、审计及单号共用同一个键。 */
    @Test
    void persistedKeysAreUniqueAcrossEachCatalog() {
        var scopes = DataScopeTypeEnum.values();
        var orders = BizOrderTypeEnum.values();
        var logs = DataChangeLogBusinessTypeEnum.values();
        assertEquals(scopes.length, Arrays.stream(scopes).map(DataScopeTypeEnum::getValue).distinct().count());
        assertEquals(orders.length, Arrays.stream(orders).map(BizOrderTypeEnum::getPrefix).distinct().count());
        assertEquals(logs.length, Arrays.stream(logs).map(DataChangeLogBusinessTypeEnum::getValue).distinct().count());
        // 新增独立历史类型只通过原单授权查询，禁止进入通用日志阅读路径。
        for (var type : logs) {
            if (type.getValue() >= 1000) assertTrue(type.isDocumentHistory(), type.name());
        }
    }

    /** 注册款号明细和子款候选 -> 仅授权主款与制单款号 -> 切换到子款与数量后重新序列化。 */
    @Test
    void suitSelectorsRespectOriginalFields() {
        // 使用 MVC 实际目录，覆盖未注册导致字段注解失效的情况。
        var access = MvcConfig.fieldAccess();
        assertTrue(access.isRegistered(ProductItemFactoryVO.class));
        var json = new ObjectMapper().registerModule(access.jacksonModule());
        // 同一套装在生产 BOM 与制单界面分别使用两套字段授权。
        var choice = new TradeOrderVO.SuitChoice("1", "2", "KH2");
        var option = new MpsVO.SuitOption("3", "KH1", "KH2", "上衣", "4", true);
        var user = new UserPermission();
        try {
            // 主款授权不包含子款，制单款号授权不包含款名或用量。
            user.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant("productionOrderBom", "itemId", true, false),
                    new UserPermission.FieldGrant("mpsOrder", "itemCode", true, false)));
            RequestUtil.setPermissionSource(() -> user);
            assertEquals(json.valueToTree(Map.of("setItemId", "1")), json.valueToTree(choice));
            assertEquals(json.valueToTree(Map.of("partId", "3", "occupied", true, "setItemCode", "KH1", "itemCode", "KH2")),
                    json.valueToTree(option));
            // 替换授权后主款和制单款号都应消失，子款编码跟随子款键授权。
            user.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant("productionOrderBom", "childItemId", true, false),
                    new UserPermission.FieldGrant("mpsOrder", "quantity", true, false)));
            assertEquals(json.valueToTree(Map.of("childItemId", "2", "childItemCode", "KH2")), json.valueToTree(choice));
            assertEquals(json.valueToTree(Map.of("partId", "3", "occupied", true, "quantity", "4")), json.valueToTree(option));
        } finally {
            // 清理当前线程的用户权限。
            RequestUtil.remove();
        }
    }

    /** 配置共享产能视图 -> 单独授予产能 -> 加授工作日类型，验证占用与余量不随之开放。 */
    @Test
    void capacityUsesScheduleAndCalendarFields() {
        // 通过生产字段目录裁剪产能接口返回值。
        var json = new ObjectMapper().registerModule(MvcConfig.fieldAccess().jacksonModule());
        // 构造非空占用和余量，不允许从共享日历权限读取这些数值。
        var day = new ScheduleCapacityVO(1L, 2, null, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.valueOf(9), true);
        // 排产单产能和工作日类型属于两个不同模块。
        var capacity = new UserPermission.FieldGrant("supplySchedule", "capacity", true, false);
        var calendar = new UserPermission.FieldGrant("workday", "kind", true, false);
        try {
            // 两组身份共享同一个输出模型，逐次切换授权。
            for (var grants : List.of(List.of(capacity), List.of(capacity, calendar))) {
                // 仅将当前测试列添加到普通用户。
                var user = new UserPermission();
                user.setFieldPermissions(grants);
                // 应用本次授权后序列化已装配的同一条记录。
                RequestUtil.setPermissionSource(() -> user);
                var view = json.valueToTree(day);
                // 产能始终可见，工作日取决于来源权限，占用和余量分别受控。
                assertEquals(10, view.get("capacity").asInt());
                assertEquals(grants.contains(calendar), view.has("working"));
                assertFalse(view.has("occupied"));
                assertFalse(view.has("available"));
            }
        } finally {
            // 清除本次请求身份，避免影响其他授权测试。
            RequestUtil.remove();
        }
    }

    /** 序列化制单和配码行 -> 只授单号及配码中的颜色 -> 撤回明细组后整个子表消失。 */
    @Test
    void executionSelectorUsesMpsFields() {
        // 使用 MVC 实际注册表，能同时检测选择器模型遗漏与别名映射错误。
        var json = new ObjectMapper().registerModule(MvcConfig.fieldAccess().jacksonModule());
        // 所有受控列均有值，排除空值序列化规则造成的误通过。
        var line = new MpsVO.ExecutionLine("2", "3", "4", "KH", "款号", "渠道", "蓝", "M", "8");
        // 生产订单号与内部来源键都需生产订单字段可见，不能随制单号越权带出。
        var order = new MpsVO.Execution("1", "ZD", "5", "MO", List.of(line));
        // 普通账号未授生产行、款号及生产订单字段。
        var user = new UserPermission();
        try {
            // 分开授予制单号、明细组和一列行数据。
            user.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant("mpsOrder", "number", true, false),
                    new UserPermission.FieldGrant("mpsOrder", "lines", true, false),
                    new UserPermission.FieldGrant("mpsOrder", "color", true, false)));
            // 使用真实请求权限，验证同一层级不能串权。
            RequestUtil.setPermissionSource(() -> user);
            // 主键作为关联定位键保留，未授权列整体省略。
            assertEquals(json.valueToTree(Map.of("id", "1", "number", "ZD",
                    "lines", List.of(Map.of("id", "2", "color", "蓝")))), json.valueToTree(order));
            // 只给颜色权不能打开整个明细组。
            user.setFieldPermissions(List.of(new UserPermission.FieldGrant("mpsOrder", "color", true, false)));
            // 更换当前身份，排除之前已缓存的权限。
            RequestUtil.setPermissionSource(() -> user);
            // 相同序列化器不可缓存上一身份可读的单号或明细数据。
            assertEquals(json.valueToTree(Map.of("id", "1")), json.valueToTree(order));
        } finally {
            // 释放当前测试身份。
            RequestUtil.remove();
        }
    }

    /** 汇总制单关联目录 -> 检查可选来源分开授予新增和修改 -> 检查由报工或库存继承的来源始终不可录入。 */
    @Test
    void mpsReferencesSeparateSelectionFromInheritance() {
        // 同名字段按业务资源独立控制，现有单的修改权不能替代新单的填写权。
        var access = MvcConfig.fieldAccess();
        // 明确选用制单或配码行的业务单据允许两种写入。
        var selections = Map.of("cooperationProcess", "mpsId", "supplySchedule", "mpsLineId",
                "supplyOutsource", "mpsLineId", "supplyIssue", "mpsId", "supplyExtra", "mpsId");
        // 缺少其中任何一份目录都会导致非管理员无法独立授权。
        selections.forEach((resource, key) -> {
            // 两个目录都必须存在且允许受权填写。
            assertTrue(access.definition(resource, key).editable(), resource);
            assertTrue(access.definition(resource + "Create", key).editable(), resource);
        });
        // 锁排走独立操作，占用和剩余由系统计算，不能在排产单上直接填写。
        for (String key : List.of("scheduleLocked", "occupied", "available")) {
            // 检查修改、新增两个目录均未开放写入。
            assertFalse(access.definition("supplySchedule", key).editable(), key);
            assertNull(access.definition("supplyScheduleCreate", key), key);
        }
        // 退料继承原单，报工、外发验收和成品各单据继承原配码行，禁止另报制单。
        for (var resource : List.of("supplyRefund", "supplyProgress", "supplyAccept", "stockSelfin", "stockSale",
                "stockTransfer", "stockCount", "stockAdjust", "stockOtherout", "stockFactoryreject",
                "stockAllocate", "stockSalereturn")) {
            // 退料只涉及制单头，其余业务追溯至款色码行。
            String key = "supplyRefund".equals(resource) ? "mpsId" : "mpsLineId";
            // 已有记录必须是只读授权，新增目录不应提供覆盖入口。
            assertFalse(access.definition(resource, key).editable(), resource);
            assertNull(access.definition(resource + "Create", key), resource);
        }
    }

    /** 对照真实权限目录验证新增与编辑分开，不开放状态、单号与计算列。 */
    @Test
    void separateCreationAndEditByDocument() {
        var catalog = MvcConfig.fieldAccess().catalog().stream()
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode,
                        Collectors.toMap(FieldAccess.Definition::fieldCode, FieldAccess.Definition::editable)));
        var resources = Map.of(
                "salesOrder", "shop", "supplyFabricDelivery", "supplierNo", "supplyAccessoryDelivery", "supplierNo",
                "financeReceivablestatement", "sourceId", "financePayablestatement", "sourceId",
                "financeReceipt", "sourceId", "financePayout", "sourceId");
        var readOnly = Set.of("status", "number", "createTime", "updateTime", "settled", "sourceRemaining",
                "used", "available", "totalQuantity", "totalAmount");
        resources.forEach((resource, ordinary) -> {
            var edit = catalog.get(resource);
            var create = catalog.get(resource + "Create");
            assertEquals(Boolean.TRUE, edit.get(ordinary), resource);
            assertEquals(Boolean.TRUE, create.get(ordinary), resource);
            assertEquals(Boolean.FALSE, edit.get("status"), resource);
            assertEquals(Boolean.FALSE, edit.get("number"), resource);
            for (String key : readOnly) {
                assertFalse(create.containsKey(key), resource + "." + key);
                assertFalse(edit.getOrDefault(key, false), resource + "." + key);
            }
        });
    }

    /** 读取生产字段目录 -> 逐单检查三类授权 -> 以普通账号模拟授权，验证同名列和不同写入场景不会串权。 */
    @Test
    void independentDocumentGrants() {
        // 使用生产配置，不能仅测试未登记在 MVC 上的模型。
        var access = MvcConfig.fieldAccess();
        // 各组至少选一个实际可写的明细列验证录入和修改权限。
        var columns = Map.of("mpsOrder", "price", "noticeFabric", "quantity",
                "noticeAccessory", "quantity", "financePrepayment", "matchAmount",
                "orderTask", "assigneeId", "finishedInspection", "inspectionQty",
                "qualityPlan", "name", "materialPricing", "price");
        try {
            // 每轮只授予一个单据的查看和新增填写权。
            columns.forEach((resource, key) -> {
                // 已有记录独立声明可修改，但当前账号只读。
                assertTrue(access.definition(resource, key).editable(), resource);
                // 模拟真实登录权限快照，不赋予账户管理员身份。
                var permission = new UserPermission();
                // 尝试夹带单号写权，登记为只读的字段必须仍然受保护。
                permission.setFieldPermissions(List.of(
                        new UserPermission.FieldGrant(resource, key, true, false),
                        new UserPermission.FieldGrant(resource + "Create", key, true, true),
                        new UserPermission.FieldGrant(resource, "number", true, true)));
                // 切换账号时清除上一轮权限快照。
                RequestUtil.setPermissionSource(() -> permission);
                // 已有记录仅能查看，创建新记录才允许填写。
                assertTrue(access.canView(resource, key), resource);
                assertFalse(access.canEdit(resource, key), resource);
                assertTrue(access.canEdit(resource + "Create", key), resource);
                // 强制只读的单号、状态、审计和计算列不进入新增填写目录。
                for (String readOnly : List.of("number", "status", "createTime", "updateTime", "totalQuantity",
                        "totalAmount", "matchRemaining", "remaining", "allocatedQuantity", "published",
                        "overdue", "createBy", "updateBy")) {
                    // 业务目录不得打开已生成字段写入能力。
                    assertFalse(access.canEdit(resource, readOnly), resource + "." + readOnly);
                    // 已登记的计算列只可查看，未登记的字段也禁止写入。
                    var item = access.definition(resource, readOnly);
                    // 逐项确认不会通过字段授权解锁系统列。
                    assertTrue(item == null || !item.editable(), resource + "." + readOnly);
                    assertNull(access.definition(resource + "Create", readOnly));
                }
                // 面辅料通知即使共用同一组列声明也不能共享授权。
                columns.forEach((other, field) -> {
                    if (!other.equals(resource)) {
                        // 其余资源保持不可查、不可填。
                        assertFalse(access.canView(other, field), other);
                        assertFalse(access.canEdit(other + "Create", field), other);
                    }
                });
            });
        } finally {
            // 防止线程复用污染后续测试。
            RequestUtil.remove();
        }
    }

    /** 核对成品送检和实检分别授权 -> 确认可送检数与合格数不允许写入。 */
    @Test
    void inspectionSeparatesLotAndSampleFromCalculatedQuantities() {
        // 在新增、复检与编辑时分开核对两种数量。
        var access = MvcConfig.fieldAccess();
        for (String key : List.of("batchQty", "inspectionQty")) {
            // 送检与实检分别定义，不能因字段复用而相互放行。
            assertTrue(access.definition("finishedInspectionCreate", key).editable(), key);
            assertTrue(access.definition("finishedInspection", key).editable(), key);
        }
        for (String key : List.of("availableQty", "goodQty")) {
            // 可送检数由来源和已占用量计算，合格数由检验结果计算。
            assertNull(access.definition("finishedInspectionCreate", key), key);
            assertFalse(access.definition("finishedInspection", key).editable(), key);
        }
    }

    /** 加载实际注册表，校验组合结果、证据和选商统计不能借新增或修改权限覆写。 */
    @Test
    void supplierDecisionFieldsStayWithinTheirBusinessScope() {
        // 在 MVC 使用的真实目录上检查字段，未登记的资源不能视为只读。
        var access = MvcConfig.fieldAccess();
        for (var resource : List.of("srmEvidence", "srmSelection")) {
            // 证据来自其他业务，统计来自发生时事实，均不接受页面回写。
            var fields = access.catalog().stream().filter(field -> field.resourceCode().equals(resource)).toList();
            assertFalse(fields.isEmpty(), resource);
            assertTrue(fields.stream().noneMatch(FieldAccess.Definition::editable), resource);
        }
        for (var field : List.of("totalScore", "effectiveGrade")) {
            // 评分结果只由经审批的分值和有效规则计算。
            assertFalse(access.definition("srmScore", field).editable(), field);
            assertNull(access.definition("srmScoreCreate", field), field);
        }
        for (var field : List.of("selectionConfirmed", "selectionReason")) {
            for (var resource : List.of("fabricPurchase", "accessoryPurchase")) {
                // 采购时可确认当前选择，新增和修改仍独立授权。
                assertTrue(access.definition(resource, field).editable(), resource);
                assertTrue(access.definition(resource + "Create", field).editable(), resource);
            }
            for (var resource : List.of("productionOrder", "fabricRequisition", "accessoryRequisition")) {
                // 共用模型的非采购入口不可替代采购员确认供方。
                assertNull(access.definition(resource, field), resource);
                assertNull(access.definition(resource + "Create", field), resource);
            }
        }
    }

    /** 读取共用的订单明细目录 -> 核对加工行仅采购可在新增时指定，其他单据保留通用数量权限。 */
    @Test
    void processingSourceOnlyAppliesToPurchaseCreation() {
        // 实际生产字段目录必须同时覆盖面料、辅料采购的查看和新增场景。
        var access = MvcConfig.fieldAccess();
        for (String line : List.of("fabricPurchaseLine", "accessoryPurchaseLine")) {
            // 允许新建时指定来源，保存后不得替换。
            assertFalse(access.definition(line, "processingLineId").editable(), line);
            assertTrue(access.definition(line + "Create", "processingLineId").editable(), line);
        }
        for (String line : List.of("fabricRequisitionLine", "accessoryRequisitionLine", "productionOrderLine")) {
            // 申购、生产同样使用采购明细模型，但没有加工行来源。
            assertNull(access.definition(line, "processingLineId"), line);
            assertNull(access.definition(line + "Create", "processingLineId"), line);
            // 已有通用列不受影响。
            assertTrue(access.definition(line, "quantity").editable(), line);
            assertTrue(access.definition(line + "Create", "quantity").editable(), line);
        }
    }

    /** 读取注册表 -> 核对动作与报表模型 -> 使用同一账号切换五个入口，验证英文颜色的新增与修改。 */
    @Test
    void productionColorAndActionModelsUseOnlyTheirOwnPermissions() {
        // 使用实际 MVC 目录验证新增契约均已经过统一输入或输出处理。
        var access = MvcConfig.fieldAccess();
        assertTrue(access.isInputType(SrmReviewRetryDTO.class));
        assertTrue(access.isInputType(IncomingAddDTO.DirectReceipt.class));
        assertTrue(access.isRegistered(ScheduleCapacityVO.Macro.class));
        assertTrue(access.isRegistered(ScheduleCapacityVO.Plan.class));
        assertTrue(DataChangeLogBusinessTypeEnum.ATTENDANCE_FREEZE.isDocumentHistory());
        // 授予生产单的读写权限，不能使采购单或申购单展示英文颜色。
        var user = new UserPermission();
        user.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productionOrderLine", "colorNameEn", true, true),
                new UserPermission.FieldGrant("productionOrderLineCreate", "colorNameEn", true, false),
                new UserPermission.FieldGrant("productionOrderLine", "skuId", true, true),
                new UserPermission.FieldGrant("productionOrderLineCreate", "skuId", true, false)));
        try {
            RequestUtil.setPermissionSource(() -> user);
            for (var kind : OrderKind.values()) {
                // 业务入口由服务端设置，退出后恢复原上下文。
                kind.withTarget(() -> {
                    assertEquals(kind == OrderKind.PRODUCTION_ORDER, access.canEdit("fabricPurchaseLine", "colorNameEn"));
                    assertEquals(kind == OrderKind.PRODUCTION_ORDER, access.canView("fabricPurchaseLineCreate", "colorNameEn"));
                    assertFalse(access.canEdit("fabricPurchaseLineCreate", "colorNameEn"));
                    assertEquals(kind == OrderKind.PRODUCTION_ORDER, access.canEdit("fabricPurchaseLine", "skuId"));
                    assertEquals(kind == OrderKind.PRODUCTION_ORDER, access.canView("fabricPurchaseLineCreate", "skuId"));
                    assertFalse(access.canEdit("fabricPurchaseLineCreate", "skuId"));
                    return null;
                });
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 读取全部资源 -> 核对报表、追溯和日历的可写白名单，配置过的日期不得改键。 */
    @Test
    void reportAndCalendarCapabilities() {
        // 空白名单表示整个资源只读，不能用修改权代替独立复核或月结动作。
        Map<String, Set<String>> expected = Map.of(
                "purchaseProgress", Set.of("remark1", "remark2", "remark3", "remark4", "remark5",
                        "replyPoints", "replyOverDays", "replyReason", "lineCloseReason"),
                "purchaseTrace", Set.of(), "stockMaterialMonth", Set.of(),
                "orderTrack", Set.of(), "orderTrackMaterial", Set.of(),
                "financeLedger", Set.of(), "mpsCost", Set.of(), "mpsCostLine", Set.of(),
                "workday", Set.of("kind", "remark"), "workdayCreate", Set.of("day", "kind"));
        // 资源存在与可写列均须核实，避免未注册资源被误判为只读。
        var actual = MvcConfig.fieldAccess().catalog().stream()
                .filter(field -> expected.containsKey(field.resourceCode()))
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode,
                        Collectors.filtering(FieldAccess.Definition::editable,
                                Collectors.mapping(FieldAccess.Definition::fieldCode, Collectors.toSet()))));
        // 精确比较，不接受新增可写的审计或计算列。
        assertEquals(expected, actual);
    }

    /** 按真实导出模型生成列 -> 检查无可见列拒绝 -> 逐资源只开放一列，导出仅保留可见值。 */
    @Test
    void exportChecksOriginalFields() {
        // 未注册模型会使导出工具回退到固定列，必须使用完整 MVC 配置验证。
        var access = MvcConfig.fieldAccess();
        // 每个工作簿填入可见与不可见的值，以发现列序错位和越权输出。
        var page = new StockMaterialMonthVO.Page();
        page.month = "2026-12";
        page.closedBy = "不可见";
        // 日历只开放说明，不开放创建人。
        var calendar = new WorkdayExcelVO();
        calendar.setRemark("补班");
        calendar.setCreateByName("不可见");
        // 采购进度只开放单号，不开放供应商。
        var progress = new PurchaseProgressExcelVO();
        progress.setOrderNo("PO-001");
        progress.setSupplierName("不可见");
        // 同名的采购单号和生产单号沿用各自的授权，排除其他进度指标。
        var track = new OrderTrackExcelVO();
        track.setOrderNo("MO-001");
        track.setReportedQty("123");
        // 成本与台账均有金额，不能由单号或币种查看权打开金额列。
        var cost = new MpsCostExcelVO();
        cost.setNumber("ZD-001");
        cost.setTotalAmount("123");
        // 只授台账币种，不能通过同名字段取得来源单号。
        var ledger = new FinanceLedgerExcelVO();
        ledger.setCurrencyCode("CNY");
        ledger.setNumber("FK-001");
        ledger.setClosing("456");
        // 导出排期只授锁排状态，不开放关联制单或排产单号。
        var schedule = new ScheduleExcelVO();
        schedule.setScheduleLocked("已锁排");
        schedule.setNumber("PA-001");
        schedule.setMpsLineId("ZD-001");
        // 期间信息列与批次明细分开，固定表头通过统一目录校验。
        var sheets = Map.of(new StockMaterialMonthExcelVO(page), "2026-12", calendar, "补班", progress, "PO-001",
                track, "MO-001", cost, "ZD-001", ledger, "CNY", schedule, "已锁排");
        try {
            // 无权时禁止生成工作簿，不能回退到未裁剪的导出路径。
            RequestUtil.setPermissionSource(UserPermission::new);
            sheets.keySet().forEach(row -> assertThrows(BusinessException.class,
                    () -> access.prepareExport(row.getClass(), List.of(row))));
            // 每个资源只开放一个只读字段。
            var permission = new UserPermission();
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant("stockMaterialMonth", "month", true, false),
                    new UserPermission.FieldGrant("workday", "remark", true, false),
                    new UserPermission.FieldGrant("orderTrack", "orderNo", true, false),
                    new UserPermission.FieldGrant("mpsCost", "number", true, false),
                    new UserPermission.FieldGrant("financeLedger", "currencyCode", true, false),
                    new UserPermission.FieldGrant("supplySchedule", "scheduleLocked", true, false),
                    new UserPermission.FieldGrant("purchaseProgress", "orderNo", true, false)));
            // 模拟新的已授权请求，避免复用空权限快照。
            RequestUtil.setPermissionSource(() -> permission);
            sheets.forEach((row, expected) -> {
                // 验证表头、数据及行列数量一致。
                var filtered = access.prepareExport(row.getClass(), List.of(row));
                assertEquals(1, filtered.heads().size());
                assertEquals(List.of(List.of(expected)), filtered.rows());
            });
        } finally {
            // 清理当前测试身份。
            RequestUtil.remove();
        }
    }

    /** 枚举初始化校验全局唯一 -> 核对单号和范围与已发布场景一致。 */
    @Test
    void independentDocumentScopesAndNumbers() {
        // 数据范围键作为持久化授权标识，不随菜单排序改变。
        var ids = Map.of(DataScopeTypeEnum.FINANCE_PREPAYMENT, 768, DataScopeTypeEnum.MPS_ORDER, 769,
                DataScopeTypeEnum.NOTICE_FABRIC, 770, DataScopeTypeEnum.NOTICE_ACCESSORY, 771,
                DataScopeTypeEnum.ORDER_TASK, 772, DataScopeTypeEnum.FINISHED_INSPECTION, 773);
        // 比对明细所属单头的编号，不能沿用来源生产单、领料单或付款单。
        var prefixes = Map.of(BizOrderTypeEnum.FINANCE_PREPAYMENT, "YF", BizOrderTypeEnum.MPS_ORDER, "ZD",
                BizOrderTypeEnum.NOTICE_FABRIC, "NF", BizOrderTypeEnum.NOTICE_ACCESSORY, "NA",
                BizOrderTypeEnum.ORDER_TASK, "OT", BizOrderTypeEnum.FINISHED_INSPECTION, "QC");
        // 独立单据均按建档部门、创建人授权，不纳入仓库授权类别。
        ids.forEach((type, id) -> {
            // 同一编码只能对应一个业务类型。
            assertEquals(id, type.getValue());
            assertFalse(DataScopeTypeEnum.isWarehouse(id));
            assertEquals(1, Arrays.stream(DataScopeTypeEnum.values()).filter(other -> id.equals(other.getValue())).count());
        });
        // 复核界面展示及单据创建使用的前缀。
        prefixes.forEach((type, prefix) -> assertEquals(prefix, type.getPrefix()));
    }

    /** 与授权页面的稳定类型对应，不能与旧资源或仓库权限共用编号。 */
    @Test
    void documentScopesHaveDistinctIds() {
        var expected = Map.of(
                DataScopeTypeEnum.SALES_ORDER, 760, DataScopeTypeEnum.SUPPLY_FABRIC_DELIVERY, 761,
                DataScopeTypeEnum.SUPPLY_ACCESSORY_DELIVERY, 762, DataScopeTypeEnum.FINANCE_RECEIVABLESTATEMENT, 764,
                DataScopeTypeEnum.FINANCE_PAYABLESTATEMENT, 765, DataScopeTypeEnum.FINANCE_RECEIPT, 766,
                DataScopeTypeEnum.FINANCE_PAYOUT, 767);
        expected.forEach((type, id) -> {
            assertEquals(id, type.getValue());
            assertFalse(DataScopeTypeEnum.isWarehouse(id));
            assertTrue(Arrays.stream(DataScopeTypeEnum.values())
                    .noneMatch(other -> other != type && id.equals(other.getValue())));
        });
    }
}
