package com.diluxue.diplus.boot.module.business;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 销售、送货和往来单据按各自资源注册，兼顾继承字段及计算列。 */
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
