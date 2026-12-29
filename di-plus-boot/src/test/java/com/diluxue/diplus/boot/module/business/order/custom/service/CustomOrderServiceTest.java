package com.diluxue.diplus.boot.module.business.order.custom.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.util.List;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService.Action;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 定制与通知的状态约束、换算精度及重复请求。 */
class CustomOrderServiceTest {
    /** 混合已解除和在途目标时不重复作废，无权目标和已审核目标逐项拒绝。 */
    @Test void reverseProtectsEveryTarget() {
        var ids = List.of(1L,2L,3L);
        var docs = ids.stream().map(id -> {
            var doc = new TradeOrderEntity();
            doc.setId(id);
            doc.setStatus(id == 2 ? "CANCELLED" : "DRAFT");
            doc.setDeleted(id == 3);
            return doc;
        }).toList();
        assertEquals(List.of(1L),CustomOrderService.pendingTargets(ids,docs));
        assertThrows(BusinessException.class,() -> CustomOrderService.pendingTargets(ids,docs.subList(0,2)));
        docs.getFirst().setStatus("APPROVED");
        assertThrows(BusinessException.class,() -> CustomOrderService.pendingTargets(ids,docs));
    }
    /** 正向流转 -> 逆向撤销 -> 草稿作废，每一步拒绝上次版本。 */
    @Test void lifecycle() {
        var doc = new CustomOrder();
        doc.kind = "NOTICE";
        doc.status = "DRAFT";
        doc.version = 1;
        for (var action : new Action[]{Action.submit,Action.approve,Action.finance,Action.produce,
                Action.reverse,Action.unfinance,Action.unapprove,Action.withdraw,Action.cancel}) {
            CustomOrderService.validate(doc,doc.version,action);
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,doc.version-1,action));
            doc.status = action.to;
            doc.version++;
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,doc.version,action));
        }
        assertEquals("VOID",doc.status);
    }

    /** 定制单即使已财审也不得绕过销售来源核对。 */
    @Test void requireNotice() {
        var doc = new CustomOrder();
        doc.status = "FINANCED";
        doc.version = 2;
        for (var kind : new String[]{"CUSTOM","PRODUCTION"}) {
            doc.kind = kind;
            assertThrows(BusinessException.class,() -> CustomOrderService.validate(doc,2,Action.produce));
        }
    }

    /** 大数与八位小数件数完整保留，无效组成禁止自动生成。 */
    @Test void parts() {
        var value = new BigDecimal("1234567890123456.12345678");
        assertEquals(new BigDecimal("3703703670370368.37037034"),CustomOrderService.multiply(value,3));
        assertThrows(BusinessException.class,() -> CustomOrderService.multiply(value,0));
        assertThrows(BusinessException.class,() -> CustomOrderService.multiply(value,null));
    }
}
