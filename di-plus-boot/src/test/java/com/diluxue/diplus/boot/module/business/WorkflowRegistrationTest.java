package com.diluxue.diplus.boot.module.business;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMaterialMonthVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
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
                "noticeAccessory", "quantity", "financePrepayment", "matchAmount");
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
                        "totalAmount", "matchRemaining", "remaining", "allocatedQuantity")) {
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

    /** 读取全部资源 -> 核对报表、追溯和日历的可写白名单，配置过的日期不得改键。 */
    @Test
    void reportAndCalendarCapabilities() {
        // 空白名单表示整个资源只读，不能用修改权代替独立复核或月结动作。
        Map<String, Set<String>> expected = Map.of(
                "purchaseProgress", Set.of("remark1", "remark2", "remark3", "remark4", "remark5"),
                "purchaseTrace", Set.of(), "stockMaterialMonth", Set.of(),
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
        // 期间信息列与批次明细分开，固定表头通过统一目录校验。
        var sheets = Map.of(new StockMaterialMonthExcelVO(page), "2026-12", calendar, "补班", progress, "PO-001");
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
                DataScopeTypeEnum.NOTICE_FABRIC, 770, DataScopeTypeEnum.NOTICE_ACCESSORY, 771);
        // 比对明细所属单头的编号，不能沿用来源生产单、领料单或付款单。
        var prefixes = Map.of(BizOrderTypeEnum.FINANCE_PREPAYMENT, "YF", BizOrderTypeEnum.MPS_ORDER, "ZD",
                BizOrderTypeEnum.NOTICE_FABRIC, "NF", BizOrderTypeEnum.NOTICE_ACCESSORY, "NA");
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
