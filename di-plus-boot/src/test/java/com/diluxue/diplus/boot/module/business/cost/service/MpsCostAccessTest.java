package com.diluxue.diplus.boot.module.business.cost.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostLineVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 核算字段互相制约，防止通过其他列反推出敏感金额和状态。
 * @author DiPlus
 * @since 2026/12/29
 */
@ExtendWith(MockitoExtension.class)
class MpsCostAccessTest {
    @Mock
    private FieldAccess fields;
    @Mock
    private MpsService mps;
    @InjectMocks
    private MpsCostService service;

    /**
     * 开放两类采购入口 -> 分别撤回一项必要来源字段 -> 验证计价来源在查询前已被排除。
     * @param hidden 单独撤回的采购字段
     */
    @ParameterizedTest
    @ValueSource(strings = {"orderNo", "itemName", "quantity", "price"})
    void purchaseCostRequiresReadablePurchaseLine(String hidden) {
        // 模拟有采购查询权且仅缺少指定字段的普通账号。
        var rights = new UserPermission();
        rights.setPermissionList(List.of("order:fabricpurchase:query", "order:accessorypurchase:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            // 每个场景保留其他所有查看权，以验证单独撤权的效果。
            RequestUtil.setPermissionSource(() -> rights);
            when(fields.canView(anyString(), anyString())).thenAnswer(call -> !hidden.equals(call.getArgument(1)));
            // 面辅料分别使用自己的采购入口，均不得在拒绝后查询价格来源。
            for (var kind : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
                assertEquals(Set.of(), ReflectionTestUtils.invokeMethod(service, "visibleIds", kind.name(), Set.of(1L), null));
            }
        } finally {
            // 清除测试登录态，防止串到其他授权场景。
            RequestUtil.remove();
        }
    }

    /** 外协用料尚未发生核销，仍不能透过缺料提示窥探无权物料。 */
    @Test
    void requiresBothMaterialsBeforeDisclosingConsumption() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var process = new CostSourceBO();
        process.setId(1L);
        process.setKind("process");
        process.setRootId(1L);
        process.setRootKind("process");
        process.setRequiredMaterialIds(List.of(2L, 3L));
        assertFalse(service.readable(process, Map.of("process", Set.of(1L), "materialItem", Set.of(2L))));
        assertTrue(service.readable(process, Map.of("process", Set.of(1L), "materialItem", Set.of(2L),
                "materialAccessory", Set.of(3L))));
    }

    /** 多次调拨后退厂，任何中途调拨失权都必须整行拒绝。 */
    @Test
    void factoryRejectNeedsWholeTransferPath() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var reject = new CostSourceBO();
        reject.setId(3L);
        reject.setKind("factoryreject");
        reject.setRootId(1L);
        reject.setRootKind("process");
        reject.setSourceId(2L);
        reject.setOriginId(2L);
        reject.setOriginKind("processin");
        reject.setTransferIds(List.of(5L, 7L));
        assertFalse(service.readable(reject, Map.of("process", Set.of(1L), "processin", Set.of(2L),
                "factoryreject", Set.of(3L), "transfer", Set.of(7L))));
        assertTrue(service.readable(reject, Map.of("process", Set.of(1L), "processin", Set.of(2L),
                "factoryreject", Set.of(3L), "transfer", Set.of(5L, 7L))));
    }

    /** 制单信息可见，确认状态不可见 -> 不暴露修订号、确认人或操作时间。 */
    @Test
    void protectsEventMetadata() {
        when(fields.canView(anyString(), anyString())).thenAnswer(call -> !"confirmed".equals(call.getArgument(1)));
        when(mps.authorized(anyString())).thenReturn(true);
        var event = new MpsCostEntity();
        event.setConfirmed(true);
        event.setRevision(1);
        event.setCreateBy(12L);
        event.setCreateTime(LocalDateTime.of(2026, 12, 29, 10, 10));
        var order = new MpsOrder();
        order.number = "MPS-A";
        var row = service.header(order, event, Map.of(12L, "示例员工"));
        assertEquals("MPS-A", row.getNumber());
        assertNull(row.getRevision());
        assertNull(row.getConfirmed());
        assertNull(row.getOperatorName());
        assertNull(row.getOperationTime());
    }

    /** 只有核算行的单价不可见 -> 不显示其他可反算该单价的维度。 */
    @Test
    void protectsLinePriceAndTotals() {
        when(fields.canView(anyString(), anyString())).thenAnswer(call -> !"price".equals(call.getArgument(1)));
        when(mps.authorized("totalQuantity")).thenReturn(true);
        var line = new MpsCostLineVO();
        line.setKind("面料");
        line.setPrice("22");
        line.setQuantity("2");
        line.setAmount("44");
        var row = new MpsCostVO();
        row.setLines(List.of(line));
        row.setFabricAmount("44");
        row.setTotalQuantity("2");
        row.setUnitCost("22");
        row.setTotalAmount("44");
        service.protect(row, true);
        assertEquals("2", row.getLines().getFirst().getQuantity());
        assertNull(line.getPrice());
        assertNull(line.getAmount());
        assertNull(row.getFabricAmount());
        assertNull(row.getTotalAmount());
        assertNull(row.getUnitCost());
    }

    /** 制单原始数量受限 -> 不允许反推数量。 */
    @Test
    void originalQuantityControlsUnitCost() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(mps.authorized("totalQuantity")).thenReturn(false);
        var row = new MpsCostVO();
        row.setTotalQuantity("2");
        row.setUnitCost("22");
        row.setTotalAmount("44");
        service.protect(row, false);
        assertEquals("44", row.getTotalAmount());
        assertNull(row.getTotalQuantity());
        assertNull(row.getUnitCost());
    }
}
