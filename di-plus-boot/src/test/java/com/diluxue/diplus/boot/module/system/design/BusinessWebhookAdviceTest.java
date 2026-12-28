package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BusinessWebhookAdviceTest {
    record Command(boolean disabledFlag,List<Target> targets) {}
    record Target(long id) {}

    @Test void registersEverySampleForLoginAndSeparatesAmountFromEdits() {
        var fields = MvcConfig.fieldAccess();
        for (var kind : SampleKind.values()) {
            String code = "sample" + Character.toUpperCase(kind.name().charAt(0))+kind.name().substring(1);
            assertFalse(fields.definition(code, "number").editable());
            assertFalse(fields.definition(code, "status").editable());
            assertTrue(fields.definition(code, "date").editable());
            assertTrue(fields.definition(code+"Create", "lines").editable());
        }
        assertFalse(fields.definition("sampleWage","amount").editable());
    }

    @Test void cooperationSharesModuleMetadataButNotTransferOrPostingRights() throws Exception {
        var fields=MvcConfig.fieldAccess();
        var cmd=new Command(false,List.of());
        for (var kind:CooperationKind.values()) {
            var module=PageModule.valueOf(kind.resource);
            assertSame(kind,module.cooperation());
            assertEquals(kind.permission,module.prefix);
            assertEquals(kind.scope,module.scope());
            assertEquals("cooperation_document",module.table);
            assertEquals("design:"+kind.resource+":webhook",module.webhookPermission());
            assertTrue(fields.definition(kind.resource+"Create","lines").editable());
            if (kind.outside()) {
                assertNull(fields.definition(kind.resource,"amount"));
                assertFalse(fields.definition(kind.resource,"stockId").editable());
                assertFalse(fields.definition(kind.resource,"available").editable());
            } else {
                assertFalse(fields.definition(kind.resource,"amount").editable());
            }
            assertEquals("单据明细",DetailColumn.sections(kind.resource).get("lines"));
            assertEquals(kind.headers.contains("employeeId"),PageDesignService.staffFields(kind.resource).containsKey("employeeId"));
            for (String key:kind.headers) {
                assertEquals(kind.required.contains(key),PageDesignService.protectedFields(kind.resource).contains(key));
                assertEquals(!kind.required.contains(key),PageDesignService.configurable(kind.resource).contains(key));
            }
            for (String action:List.of("approve","unapprove","void","post","reverse","delete","return")) {
                assertEquals(!"delete".equals(action) && kind.transitions().contains(action) ? action : null,
                        BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{kind,action,cmd}));
            }
        }
    }

    @Test void stockUsesIndependentFieldAndTransitionCatalogs() throws Exception {
        var fields=MvcConfig.fieldAccess();
        var cmd=new Command(false,List.of());
        for (var kind:StockKind.values()) {
            var module=PageModule.valueOf(kind.resource);
            assertSame(kind,module.stock());
            assertEquals(kind.permission,module.prefix);
            assertEquals(kind.scope,module.scope());
            assertEquals("stock_document",module.table);
            assertEquals("design:"+kind.resource+":webhook",module.webhookPermission());
            assertTrue(fields.definition(kind.resource+"Create","lines").editable());
            for (String key:List.of("number","status","totalQuantity","createByName","createTime","updateByName","updateTime")) {
                assertFalse(fields.definition(kind.resource,key).editable(),kind.resource+"."+key);
            }
            for (String key:kind.derived) {
                assertFalse(fields.definition(kind.resource,key).editable(),kind.resource+"."+key);
            }
            for (String key:kind.columns) {
                assertTrue(fields.definition(kind.resource,key).editable(),kind.resource+"."+key);
                assertTrue(fields.definition(kind.resource+"Create",key).editable(),kind.resource+"Create."+key);
            }
            assertEquals("单据明细",DetailColumn.sections(kind.resource).get("lines"));
            assertTrue(PageDesignService.protectedFields(kind.resource).containsAll(List.of("number","lines")));
            for (String key:kind.headers) {
                assertEquals(kind.required.contains(key),PageDesignService.protectedFields(kind.resource).contains(key));
                assertEquals(!kind.required.contains(key),PageDesignService.configurable(kind.resource).contains(key));
            }
            for (String action:List.of("approve","unapprove","void","post","reverse","delete","return")) {
                assertEquals(!"delete".equals(action) && kind.transitions().contains(action) ? action : null,
                        BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{kind,action,cmd}));
            }
        }
    }

    @Test void warehouseRuleActionsAndStockExtensionsRemainIndependentlyAuthorized() throws Exception {
        var fields = MvcConfig.fieldAccess();
        assertSame(PageModule.basicWarehouseRule, BusinessWebhookAdvice.handlers().get("BasicWarehouseRuleController"));
        assertEquals("basic:warehouseRule:query",PageModule.basicWarehouseRule.queryPermission());
        assertEquals("enable",BusinessWebhookAdvice.action("updateEnable",null,new Object[0]));
        assertEquals("disable",BusinessWebhookAdvice.action("updateDisable",null,new Object[0]));
        for (String key : List.of("name","business","warehouseId")) {
            assertTrue(PageDesignService.protectedFields("basicWarehouseRule").contains(key));
            assertTrue(fields.definition("basicWarehouseRule",key).editable());
            assertTrue(fields.definition("basicWarehouseRuleCreate",key).editable());
        }
        for (String key : List.of("balance","reserved","available","lossQuantity","delta","runningBalance")) {
            assertFalse(fields.definition("cooperationOutside",key).editable());
        }
        assertTrue(fields.definition("cooperationConsumeCreate","lossQuantity").editable());
        assertTrue(fields.definition("cooperationConsume","lossQuantity").editable());
        assertNull(fields.definition("cooperationRefund","lossQuantity"));
        for (String resource : List.of("cooperationBuyin","cooperationProcessin","cooperationFabricin","cooperationAccessoryin")) {
            assertTrue(fields.definition(resource,"binId").editable());
            assertTrue(fields.definition(resource+"Create","binId").editable());
        }
    }

    @Test void stockReportsNeverGrantWriteAccess() {
        var fields=MvcConfig.fieldAccess();
        for (String resource:List.of("stockFinished","stockSummary","stockReport","stockWarning")) {
            for (String key:List.of("warehouseName","itemName","delta","runningBalance")) {
                assertFalse(fields.definition(resource,key).editable(),resource+"."+key);
            }
        }
        assertFalse(fields.definition("stockWarning","warningStatus").editable());
        assertFalse(fields.definition("stockReport","closing").editable());
    }

    @Test void preservesBatchOrderAndIgnoresUnsupportedTransitions() throws Exception {
        var cmd = new Command(true,List.of(new Target(7),new Target(3),new Target(7)));
        assertEquals(List.of(7L,3L),BusinessWebhookAdvice.identifiers(cmd,PageModule.productBrand,"updateStatus"));
        assertEquals("disable",BusinessWebhookAdvice.action("updateStatus",cmd,new Object[]{cmd}));
        assertEquals("return",BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{SampleKind.loan,"return",cmd}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{SampleKind.loan,"unknown",cmd}));
        assertNull(BusinessWebhookAdvice.action("queryDetail",cmd,new Object[]{cmd}));
    }
}
