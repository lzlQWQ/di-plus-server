package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 检查外协业务白名单与服务启动后可见的权限目录，避免新增类别误继承同类单据授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class CooperationRegistrationTest {
    /** 执行流程：加载真实目录 -> 按类别比对读写项 -> 排除主键、版本和计算列写入。 */
    @Test
    void fieldCatalogMatchesEveryDocumentAndOperation() {
        // 读取启动时注册的目录，覆盖来自父类的共用字段。
        var catalog = MvcConfig.fieldAccess().catalog().stream()
                .collect(Collectors.groupingBy(FieldAccess.Definition::resourceCode,
                        Collectors.toMap(FieldAccess.Definition::fieldCode, FieldAccess.Definition::editable)));
        // 审计、计算和状态列只能出现在查看目录。
        var readonly = Set.of("number", "status", "totalQuantity", "totalAmount", "amount", "available",
                "createByName", "updateByName", "createTime", "updateTime");
        for (var kind : CooperationKind.values()) {
            // 单头、行列和明细组逐项声明，检查必填项是否全部可授权。
            var writable = new HashSet<>(kind.headers);
            writable.addAll(kind.columns);
            writable.add("lines");
            assertTrue(writable.containsAll(kind.required), kind.title);
            // 新增资源只能包含表单可写项。
            var expected = writable.stream().collect(Collectors.toMap(key -> key, key -> true));
            if (kind == CooperationKind.settle) {
                // 结算原单的附属动作单独校验新增与修改填写权。
                expected.put("settlementConsumption", true);
                expected.put("settlementDelta", true);
            }
            assertEquals(expected, catalog.get(kind.resource + "Create"), kind.title);
            // 查询和修改共用主资源，计算列不得授权修改。
            readonly.forEach(key -> expected.put(key, false));
            // 样品订单只由专用转单入口绑定，不是普通外协新增或编辑字段。
            if (kind == CooperationKind.process) expected.put("sampleOrderId", false);
            // 外购和外协入库沿用独立财审动作，普通新增及修改均不允许直接写入财审标志。
            if (kind == CooperationKind.buyin || kind == CooperationKind.processin) {
                expected.put("financeApproved", false);
            }
            if (kind == CooperationKind.settle) {
                Set.of("settlementStatus", "settlementAmount", "settlementFee", "settlementPayment")
                        .forEach(key -> expected.put(key, false));
            }
            if (kind == CooperationKind.material) {
                expected.put("noNeedIn", true);
                Set.of("issuedQty", "reservedQty", "returnedQty", "receivedQty", "purchasedQty", "availablePurchaseQty")
                        .forEach(key -> expected.put(key, false));
            }
            if (kind.bom()) {
                // 已审后才能提交调整，这些列不得借原单新增通道写入。
                Set.of("adjustmentReason", "contractText", "craftName", "craftPrice", "installmentDate",
                        "installmentAmount", "installmentNote").forEach(key -> expected.put(key, true));
                Set.of("contractFiles", "feeName", "feeAmount", "feeNote", "installmentCurrencyId")
                        .forEach(key -> expected.put(key, true));
                expected.put("installmentRate", false);
                expected.put("installmentForeignAmount", false);
                expected.put("adjustmentStatus", false);
                expected.put("adjustmentTime", false);
            }
            if (kind.outside()) {
                expected.remove("amount");
                expected.remove("totalAmount");
                expected.put("stockId", false);
            }
            assertEquals(expected, catalog.get(kind.resource), kind.title);
        }
    }

    /** 执行流程：核对独立业务编号及权限范围 -> 核对转单、领料和过账约束。 */
    @Test
    void scopeAndFlowStayIndependentFromProductionOutsourcing() {
        // 检查新范围与原外发加工、验收等既有范围是否冲突。
        var scopes = DataScopeTypeEnum.values();
        assertEquals(scopes.length, Arrays.stream(scopes).map(DataScopeTypeEnum::getValue).distinct().count());
        // 每个序号固定对应独立资源，已有序号不得与其他单据复用。
        assertEquals(16, CooperationKind.values().length);
        for (var kind : CooperationKind.values()) {
            assertEquals(701 + kind.ordinal(), kind.scope.getValue());
            assertEquals(kind.title, kind.scope.getName());
            assertEquals(kind.title, kind.number.getLabel());
            assertEquals(kind.columns.contains("stockId"), kind.pick());
            assertEquals(kind.columns.contains("productionLineId") || kind.columns.contains("sourceLineId"),
                    kind.requiresTransfer());
            assertEquals(kind.headers.contains("sourceId"), kind.posting);
            assertEquals(kind.posting, kind.transitions().contains("post"));
            assertEquals(kind.posting, kind.transitions().contains("reverse"));
            assertTrue(kind.transitions().contains("delete"));
        }
        // 内部结算必须有单价。
        assertTrue(CooperationKind.settle.required.contains("price"));
    }
}
