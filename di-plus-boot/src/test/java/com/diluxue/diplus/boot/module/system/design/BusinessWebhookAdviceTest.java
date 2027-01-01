package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.schedule.controller.admin.ScheduleController;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import java.util.List;
import java.util.Set;
import java.time.LocalDate;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusinessWebhookAdviceTest {
    record Command(boolean disabledFlag,List<Target> targets) {}
    record Target(long id) {}

    /** 成功拆单取实际新主键 -> 锁排与顺延取原单键 -> 排除失败、试排、产能维护和同名跨模块调用。 */
    @Test void scheduleNotificationsUseOnlyCommittedScheduleIds() throws ReflectiveOperationException {
        // 仅验证动作及主键分派，具体映射权限由目录用例覆盖。
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 排产服务返回日期、批量主键或单一主键，不能把日期及订单号误作排产标识。
            var design=mock(PageDesignService.class);
            var advice=new BusinessWebhookAdvice(design);
            // 只应由真实的排产控制器触发。
            var point=mock(JoinPoint.class);
            var signature=mock(Signature.class);
            when(point.getTarget()).thenReturn(new ScheduleController(null));
            when(point.getSignature()).thenReturn(signature);
            when(point.getArgs()).thenReturn(new Object[]{mock(ScheduleDTO.class)});
            when(signature.getName()).thenReturn("executeSplit");
            advice.success(point,ResponseDTO.ok(List.of("9007199254740993","17")));
            verify(design).notifySuccess("supplySchedule","split",List.of(9007199254740993L,17L));
            // 顺延返回排产日期，仍按命令中的原排产键触发。
            var day=LocalDate.of(2027,1,10);
            when(signature.getName()).thenReturn("executeShift");
            when(point.getArgs()).thenReturn(new Object[]{new ScheduleDTO.Shift(41L,1,day)});
            advice.success(point,ResponseDTO.ok(day));
            verify(design).notifySuccess("supplySchedule","shift",List.of(41L));
            // 锁排和解锁仅在各自成功后触发一次。
            when(point.getArgs()).thenReturn(new Object[]{new ScheduleDTO.Lock(41L,2)});
            for (String action:List.of("lock","unlock")) {
                when(signature.getName()).thenReturn(action.equals("lock") ? "executeLock" : "executeUnlock");
                advice.success(point,ResponseDTO.userErrorParam());
                advice.success(point,ResponseDTO.ok("41"));
                verify(design).notifySuccess("supplySchedule",action,List.of(41L));
            }
            // 不携带排产动作的产能调整不对应某张单。
            when(signature.getName()).thenReturn("preview","updateCapacities","shift");
            advice.success(point,ResponseDTO.ok());
            advice.success(point,ResponseDTO.ok(2));
            when(point.getTarget()).thenReturn(new Object());
            advice.success(point,ResponseDTO.ok(day));
            verifyNoMoreInteractions(design);
            for (String transition:List.of("approve","void","reverse"))
                assertEquals(transition,BusinessWebhookAdvice.action("executeTransition",null,new Object[]{SupplyKind.Schedule,transition,null}));
            assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{SupplyKind.Schedule,"post",null}));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 独立动作只匹配所属控制器，复检主键来自新记录，失败时不通知。 */
    @Test void recheckUsesNewInspectionIdOnlyAfterSuccess() {
        assertEquals("assign",BusinessWebhookAdvice.documentAction(PageModule.orderTask,"updateAssign"));
        assertEquals("publish",BusinessWebhookAdvice.documentAction(PageModule.qualityPlan,"updatePublish"));
        assertEquals("disable",BusinessWebhookAdvice.documentAction(PageModule.materialPricing,"updateDisable"));
        assertNull(BusinessWebhookAdvice.documentAction(PageModule.qualityPlan,"updateDisable"));
        assertNull(BusinessWebhookAdvice.documentAction(PageModule.finishedInspection,"updateApprove"));
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var design=mock(PageDesignService.class);
            var advice=new BusinessWebhookAdvice(design);
            var point=mock(org.aspectj.lang.JoinPoint.class);
            var signature=mock(org.aspectj.lang.Signature.class);
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.finished.controller.admin.FinishedInspectionController.class));
            when(point.getSignature()).thenReturn(signature);
            when(signature.getName()).thenReturn("createRecheck");
            when(point.getArgs()).thenReturn(new Object[]{new Target(17L)});
            advice.success(point,ResponseDTO.userErrorParam());
            advice.success(point,ResponseDTO.ok("19"));
            verify(design).notifySuccess("finishedInspection","recheck",List.of(19L));
            verifyNoMoreInteractions(design);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 核对样衣撤审 -> 仅借样允许归还 -> 销售按行与批量验货不得跨单据触发。 */
    @Test void selectionActionsStayWithTheirDocuments() throws ReflectiveOperationException {
        // 每个样衣入口都可撤审，仅借样允许归还。
        for (var kind:SampleKind.values()) {
            assertEquals("revoke",BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"revoke",null}));
            assertEquals(kind==SampleKind.loan ? "return" : null,
                    BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"return",null}));
        }
        // 对照销售选中明细动作，其他入口存在同名方法也不得触发。
        for (String action:List.of("approveStyle","unapproveStyle","financeStyle","unfinanceStyle","closeLine","reopenLine","produce")) {
            String method="execute"+Character.toUpperCase(action.charAt(0))+action.substring(1);
            assertEquals(action,BusinessWebhookAdvice.documentAction(PageModule.salesOrder,method));
            assertNull(BusinessWebhookAdvice.documentAction(PageModule.orderTask,method));
        }
        assertEquals("produce", BusinessWebhookAdvice.documentAction(PageModule.salesOrder, "executeStyleProductions"));
        assertNull(BusinessWebhookAdvice.documentAction(PageModule.orderTask, "executeStyleProductions"));
        // 批量检验与批量审核使用独立配置。
        for (var kind:List.of(SupplyKind.FabricQuality,SupplyKind.AccessoryQuality)) {
            assertEquals("inspectionApprovalBatch",BusinessWebhookAdvice.action("updateInspectionApproval",null,new Object[]{kind,null}));
            assertEquals("unsubmit",BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"unsubmit",null}));
        }
        assertNull(BusinessWebhookAdvice.action("updateInspectionApproval",null,new Object[]{SupplyKind.Receipt,null}));
        // 外协只能从加工单批量分配，品质批量换版不冒充普通档案复制。
        assertEquals("allocationBatch",BusinessWebhookAdvice.action("createAllocations",null,new Object[]{CooperationKind.process,null}));
        assertNull(BusinessWebhookAdvice.action("createAllocations",null,new Object[]{CooperationKind.material,null}));
        assertEquals("copyBatch",BusinessWebhookAdvice.documentAction(PageModule.qualityPlan,"createCopies"));
        assertEquals("purchaseRecheck",BusinessWebhookAdvice.documentAction(PageModule.fabricPurchase,"updateRecheck"));
        assertEquals("reprice",BusinessWebhookAdvice.documentAction(PageModule.accessoryPurchase,"updatePrices"));
        assertNull(BusinessWebhookAdvice.documentAction(PageModule.productionOrder,"updatePrices"));
        // 只允许抵扣类型的三个批量状态动作，内部暂存不生成通知。
        for (var kind:List.of(SupplyKind.Hold,SupplyKind.Transit)) {
            assertEquals("reservationBatch",BusinessWebhookAdvice.action("createBatch",null,new Object[]{kind,null}));
            for (String action:List.of("approve","void","reverse")) {
                String expected="reservation"+Character.toUpperCase(action.charAt(0))+action.substring(1);
                assertEquals(expected,BusinessWebhookAdvice.action("executeReservationTransition",null,new Object[]{kind,action,null}));
            }
            assertNull(BusinessWebhookAdvice.action("executeReservationTransition",null,new Object[]{kind,"post",null}));
        }
        assertNull(BusinessWebhookAdvice.action("executeReservationTransition",null,new Object[]{SupplyKind.Receipt,"approve",null}));
    }

    /** 批办提交 -> 沿用单笔动作并按已保存任务通知 -> 空结果与其他单据同名操作不通知。 */
    @Test void taskBatchUsesSavedIdsAndExistingActions() {
        // 授权当前用户发送业务事件。
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 请求中的主键与实际保存的主键不同，用以排除从请求错误取值。
            var design=mock(PageDesignService.class);
            var advice=new BusinessWebhookAdvice(design);
            var point=mock(org.aspectj.lang.JoinPoint.class);
            var signature=mock(org.aspectj.lang.Signature.class);
            when(point.getSignature()).thenReturn(signature);
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.task.controller.admin.OrderTaskController.class));
            when(point.getArgs()).thenReturn(new Object[]{new Target(7L)});
            // 批量接收、完成、催办复用单笔动作与原配置。
            for (String action:List.of("receive","complete","remind","warehouse")) {
                String method=action.equals("warehouse") ? "updateWarehouses" : "batch"+Character.toUpperCase(action.charAt(0))+action.substring(1);
                when(signature.getName()).thenReturn(method);
                advice.success(point,ResponseDTO.ok(List.of("31","39")));
                verify(design).notifySuccess("orderTask",action,List.of(31L,39L));
                advice.success(point,ResponseDTO.ok(List.of()));
                assertNull(BusinessWebhookAdvice.documentAction(PageModule.finishedInspection,method));
            }
            verifyNoMoreInteractions(design);
        } finally {
            // 不保留当前测试的登录身份。
            RequestUtil.remove();
        }
    }

    /** 预警、调整和空修改分别验证采购新单、加工原单以及不投递。 */
    @Test void purchaseAndAdjustmentNeverSendTheSourceOrApplicationId() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var design=mock(PageDesignService.class);
            var advice=new BusinessWebhookAdvice(design);
            var point=mock(org.aspectj.lang.JoinPoint.class);
            var signature=mock(org.aspectj.lang.Signature.class);
            when(point.getSignature()).thenReturn(signature);
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.order.controller.admin.FabricPurchaseController.class));
            when(signature.getName()).thenReturn("createFromWarning");
            when(point.getArgs()).thenReturn(new Object[]{5L,new Target(7L)});
            advice.success(point,ResponseDTO.ok("31"));
            verify(design).notifySuccess("fabricPurchase","create",List.of(31L));
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationAdjustmentController.class));
            when(signature.getName()).thenReturn("updateApproveAdjustment");
            when(point.getArgs()).thenReturn(new Object[]{CooperationKind.material,new Target(7L)});
            advice.success(point,ResponseDTO.ok("42"));
            verify(design).notifySuccess("cooperationMaterial","approveAdjustment",List.of(7L));
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.task.controller.admin.OrderTaskController.class));
            when(signature.getName()).thenReturn("update");
            when(point.getArgs()).thenReturn(new Object[]{new Target(7L)});
            advice.success(point,ResponseDTO.ok());
            when(point.getTarget()).thenReturn(mock(com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController.class));
            when(signature.getName()).thenReturn("updateValues");
            when(point.getArgs()).thenReturn(new Object[]{PageModule.orderTask,new PageRecords.Patch(7L,1,1,java.util.Map.of())});
            advice.success(point,ResponseDTO.ok(0));
            verifyNoMoreInteractions(design);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 检查控制器归属 -> 对照制单和通知动作 -> 验证日期批量主键只来自成功保存的行。 */
    @Test void productionAndCalendarUseTheirOwnActions() throws Exception {
        // 通知控制器共用路由，不能按类名猜测面辅料。
        var handlers=BusinessWebhookAdvice.handlers();
        assertEquals(PageModule.mpsOrder,handlers.get("MpsController"));
        assertEquals(PageModule.workday,handlers.get("WorkdayController"));
        assertFalse(handlers.containsKey("NoticeController"));
        // 制单可以反审核，禁止配库和删除后再回读。
        var mps=new MpsUpdateDTO.Transition(9L,1);
        assertEquals("unapprove",BusinessWebhookAdvice.action("executeTransition",mps,new Object[]{"unapprove",mps}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",mps,new Object[]{"allocate",mps}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",mps,new Object[]{"delete",mps}));
        for (var kind:NoticeKind.values()) {
            // 共享表必须以确切类别定位，不能借另一类的权限和按钮触发。
            var module=PageModule.valueOf(kind.resource);
            assertSame(kind,module.notice());
            assertEquals(kind.scope,module.scope());
            assertEquals(kind.permission,module.prefix);
            assertEquals("design:"+kind.resource+":webhook",module.webhookPermission());
            assertEquals(Set.of("dueDate","remark"),PageDesignService.configurable(kind.resource));
            assertTrue(DetailColumn.sections(kind.resource).containsKey("lines"));
            for (String action:List.of("allocate","release","transfer","approve","void")) {
                assertEquals(action,BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,action,null}));
            }
            assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"post",null}));
            assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"delete",null}));
        }
        // 不将更新响应中的记录数误作工作日历主键。
        var days=new WorkdayDTO.Update(List.of(new WorkdayDTO.Patch(17L,1,"WORK",null,null),
                new WorkdayDTO.Patch(25L,0,"REST",null,null)));
        assertEquals(List.of(17L,25L),BusinessWebhookAdvice.identifiers(days,PageModule.workday,"update"));
    }

    @Test void batchCreationOnlyTriggersForInspections() throws Exception {
        for (var kind : List.of(SupplyKind.FabricQuality,SupplyKind.AccessoryQuality)) {
            assertEquals("inspectionBatch", BusinessWebhookAdvice.action("createBatch",null,new Object[]{kind,null}));
        }
        assertNull(BusinessWebhookAdvice.action("createBatch",null,new Object[]{SupplyKind.Inbound,null}));
    }

    /** 批量送货只接受送货入口，销售只使用独立的命令类型与状态白名单。 */
    @Test void salesAndDeliveriesDoNotBorrowOtherActions() throws Exception {
        for (var kind:List.of(SupplyKind.FabricDelivery,SupplyKind.AccessoryDelivery)) {
            assertEquals("deliveryBatch",BusinessWebhookAdvice.action("createDeliveries",null,new Object[]{kind,null}));
            assertNull(BusinessWebhookAdvice.action("createBatch",null,new Object[]{kind,null}));
            assertEquals("reverse",BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"reverse",null}));
            assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"post",null}));
            assertEquals(Set.of("supplierNo","dueDate","grossWeight","netWeight","rollNumber","remark","giftQuantity","deliveryImages"),
                    PageDesignService.configurable(kind.resource));
        }
        assertNull(BusinessWebhookAdvice.action("createDeliveries",null,new Object[]{SupplyKind.FabricQuality,null}));
        var sale=new com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO.Transition(1L,0);
        for (var action:List.of("approve","unapprove","close","reopen","void"))
            assertEquals(action,BusinessWebhookAdvice.action("executeTransition",sale,new Object[]{action,sale}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",sale,new Object[]{"post",sale}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{"close",null}));
    }

    /** 遍历各类财务单据 -> 比对页面、字段及明细组授权 -> 验证只有真实流程动作允许触发通知。 */
    @Test void financeUsesItsOwnHeaderLineAndTransitionPermissions() throws Exception {
        // 启动时注册的目录包含各单据独立的新增和修改权。
        var fields=MvcConfig.fieldAccess();
        // 通过财务枚举核对所有业务入口，避免漏登记造成跨单据读写。
        for (var kind : FinanceKind.values()) {
            // 当前单据对应的页面设计入口。
            var module=PageModule.valueOf(kind.resource);
            // 模块、操作、范围与独立调用权互相对应。
            assertSame(kind,module.finance());
            assertEquals(kind.permission,module.prefix);
            assertEquals(kind.scope,module.scope());
            assertEquals("design:"+kind.resource+":webhook",module.webhookPermission());
            assertEquals("单据明细",DetailColumn.sections(kind.resource).get("lines"));
            // 计算列不可编辑，明细金额的新增填写与修改分别登记。
            assertFalse(fields.definition(kind.resource,"totalAmount").editable());
            assertTrue(fields.definition(kind.resource+"Create","amount").editable());
            assertTrue(fields.definition(kind.resource,"amount").editable());
            // 单头强制项由业务约束决定。
            for (String key:kind.headers) {
                // 仅通用且非强制的字段可增设整单规则，按对象互斥的四项来源除外。
                assertEquals(kind.required.contains(key),PageDesignService.protectedFields(kind.resource).contains(key));
                boolean source=kind==FinanceKind.payableexpense
                        && Set.of("fabricPurchaseId","accessoryPurchaseId","processId","processInId").contains(key);
                assertEquals(!kind.required.contains(key) && !source,PageDesignService.configurable(kind.resource).contains(key));
            }
            if (kind == FinanceKind.payableexpense) assertEquals(Set.of("remark","imageFileId1","imageFileId2"),
                    PageDesignService.configurable(kind.resource));
            assertNull(FieldRule.mainKind("imageFileId1"));
            assertNull(FieldRule.mainKind("imageFileId2"));
            // 删除、归还均不属于财务已保存状态。
            for (String action:List.of("approve","unapprove","post","reverse","void","settle","unsettle","delete","return")) {
                // 仅登记过的同类流程动作允许通知。
                assertEquals(kind.transitions().contains(action) ? action : null,
                        BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,action,null}));
            }
        }
    }

    /** 核对检验单归属 -> 保留检验必填与本人关联 -> 全检不强制要求填写抽检量。 */
    @Test void inspectionsDoNotShareTheirSourceOrApprovalFields() throws Exception {
        // 两类检验单都不得混用旧来料质检权限。
        for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
            // 目录和操作权限均来自实际入口。
            var module=PageModule.valueOf(kind.resource);
            // 主键仅用于定位，派生字段不能启用公司必填规则。
            assertSame(kind,module.supply());
            assertEquals(kind.scope,module.scope());
            assertEquals(kind.permission,module.prefix);
            assertTrue(PageDesignService.staffFields(kind.resource).containsKey("inspectorId"));
            assertTrue(PageDesignService.protectedFields(kind.resource).containsAll(kind.required));
            // 来源方式和缺陷图片是可独立录入的原始字段，收货来源主键、抽检量、审核和计算结果仍不可附加规则。
            assertEquals(Set.of("sourceType","defect","defectImages","inspectionItems","qualityCustomerId","remark"),
                    PageDesignService.configurable(kind.resource));
            // 检验单允许审核后冲销，不存在过账通知。
            assertEquals("reverse",BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"reverse",null}));
            assertNull(BusinessWebhookAdvice.action("executeTransition",null,new Object[]{kind,"post",null}));
        }
    }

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
            assertEquals(kind==StockKind.frame ? "辅料唯一码明细" : "单据明细",DetailColumn.sections(kind.resource).get("lines"));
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
