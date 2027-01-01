package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.schedule.controller.admin.ScheduleController;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/** 仅监听有提交结果的业务控制器。资源由服务端控制器确定，主键来自已处理的命令或服务返回值。 */
@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class BusinessWebhookAdvice {
    private final PageDesignService design;
    private static final Map<String,PageModule> HANDLERS=handlers();
    /** 排产专用控制器和页面发布共用原按钮标识。试排、查询、产能设置均不触发单据通知。 */
    static final Map<String,String> SCHEDULE_ACTIONS=Map.of(
            "split","拆分排期", "lock","锁排", "unlock","解锁", "shift","顺延",
            "move","排产甘特","releaseGroup","分组下达","reverseGroup","分组冲销");
    /** 将控制器方法映射到稳定的按钮标识，避免方法命名影响已发布的动作。 */
    private static final Map<String,String> SCHEDULE_METHODS=Map.of(
            "executeSplit","split", "executeLock","lock", "executeUnlock","unlock", "executeShift","shift",
            "executeCross","split","executeMove","move","executeReleaseGroup","releaseGroup","executeReverseGroup","reverseGroup");

    /** 调整面板与原单使用相同的资源和主键，申请号不能用作原单主键。 */
    static final Map<String,String> ADJUSTMENT_ACTIONS=Map.of(
            "adjust","提交调整","approveAdjustment","审核通过","rejectAdjustment","驳回");

    /** 销售单按款和按行操作以执行入口识别，回调仍取成功返回的单头主键。 */
    static final Map<String,String> SALES_SELECTION=Map.of(
            "approveStyle","按款审核","unapproveStyle","按款撤审","financeStyle","按款财审",
            "unfinanceStyle","按款撤销财审","closeLine","关闭明细","reopenLine","恢复明细","produce","手工转生产");

    /** 抵扣批量处理独立绑定，单笔按钮不重复通知。 */
    static final Map<String,String> RESERVATION_BATCH=Map.of(
            "reservationBatch","批量保存","reservationApprove","批量审核","reservationVoid","批量作废","reservationReverse","批量冲销");

    /** 采购复审与成品复检分别绑定，防止复审触发成品复检的新建行为。 */
    static final Map<String,String> PURCHASE_ACTIONS=Map.of(
            "submit","提交","withdraw","撤回","purchaseRecheck","复审","unrecheck","撤销复审",
            "factoryFinance","工厂财审","unfactoryFinance","撤销工厂财审","reprice","审后调价");

    /** 同名动作仅在各自控制器内生效。复检成功后取返回的新单主键，不能取命令中的原单主键。 */
    static final Map<PageModule,Map<String,String>> DOCUMENT_ACTIONS=Map.of(
            PageModule.orderTask, Map.of("assign","改派","receive","接收","complete","完成","cancel","撤销","remind","催办",
                    "warehouse","设置办理仓库"),
            PageModule.finishedInspection, Map.of("recheck","复检","approve","审核","unapprove","反审核","void","作废"),
            PageModule.materialPricing, Map.of("approve","审核","disable","停用"),
            PageModule.qualityPlan, Map.of("publish","发布","copyBatch","批量换版"));

    /** 核对资源及方法名 -> 返回该单据确实支持的独立操作。 */
    static String documentAction(PageModule module,String method) {
        if (module==null) return null;
        String action=switch (method) {
            case "updateAssign" -> "assign";
            case "updateWarehouses" -> "warehouse";
            case "receive", "batchReceive" -> "receive";
            case "updateComplete", "batchComplete" -> "complete";
            case "updateCancel" -> "cancel";
            case "sendReminder", "batchRemind" -> "remind";
            case "createRecheck" -> "recheck";
            case "updateApproveRecord" -> module==PageModule.finishedInspection ? "approve" : "";
            case "updateRevokeRecord" -> "unapprove";
            case "updateVoidRecord" -> "void";
            case "updateApprove" -> module==PageModule.materialPricing ? "approve" : "";
            case "updateDisable" -> "disable";
            case "updatePublish" -> "publish";
            case "createCopies" -> "copyBatch";
            case "updateSubmit" -> "submit";
            case "updateWithdraw" -> "withdraw";
            case "updateRecheck" -> "purchaseRecheck";
            case "updateUnrecheck" -> "unrecheck";
            case "updateFactoryFinance" -> "factoryFinance";
            case "updateUnfactoryFinance" -> "unfactoryFinance";
            case "updatePrices" -> "reprice";
            case "updateFinance" -> "finance";
            case "updateUnfinance" -> "unfinance";
            case "executeApproveStyle" -> "approveStyle";
            case "executeProduce", "executeStyleProductions" -> "produce";
            case "executeUnapproveStyle" -> "unapproveStyle";
            case "executeFinanceStyle" -> "financeStyle";
            case "executeUnfinanceStyle" -> "unfinanceStyle";
            case "executeCloseLine" -> "closeLine";
            case "executeReopenLine" -> "reopenLine";
            default -> "";
        };
        if (module==PageModule.salesOrder && SALES_SELECTION.containsKey(action)) return action;
        if ((module==PageModule.fabricPurchase || module==PageModule.accessoryPurchase) && PURCHASE_ACTIONS.containsKey(action)) return action;
        if ((module==PageModule.fabricRequisition || module==PageModule.accessoryRequisition)
                && Set.of("submit","withdraw","finance","unfinance").contains(action)) return action;
        return DOCUMENT_ACTIONS.getOrDefault(module,Map.of()).containsKey(action) ? action : null;
    }

    /** 遍历页面 -> 跳过共用控制器和投影 -> 只记录可由类名直接确定的单资源入口。 */
    static Map<String,PageModule> handlers() {
        var result=new HashMap<String,PageModule>();
        for(var module:PageModule.values()) {
            // 多种单据共享同一控制器，必须依据请求已绑定的枚举确定实际业务。
            if(module.original() || module.projection() || module.extensionOnly() || module.supply()!=null || module.cooperation()!=null
                    || module.stock()!=null || module.finance()!=null || module.notice()!=null) continue;
            String name=switch(module) {
                case salesOrder -> "Sales";
                case mpsOrder -> "Mps";
                case materialControl -> "MaterialOverageControl";
                case customer -> "CustomerArchive";
                default -> Character.toUpperCase(module.name().charAt(0))+module.name().substring(1);
            };
            result.put(name+"Controller",module);
        }
        return Map.copyOf(result);
    }

    /** 过滤失败和非写操作 -> 按实际处理器及类别确认资源 -> 核权并取已提交主键，异常只记录摘要。 */
    @AfterReturning(pointcut="execution(public * com.diluxue.diplus.boot.module.business..controller.admin.*Controller.*(..))",returning="result")
    public void success(JoinPoint point, ResponseDTO<?> result) {
        if (result==null || !Boolean.TRUE.equals(result.getOk())) return;
        String method=point.getSignature().getName();
        // 锁排与拆单只匹配独立排产控制器，不拦截其他模块的同名方法。
        boolean schedule=SCHEDULE_METHODS.containsKey(method) && point.getTarget() instanceof ScheduleController;
        String controller=ClassUtils.getUserClass(point.getTarget()).getSimpleName();
        String document=documentAction(HANDLERS.get(controller),method);
        if (controller.equals("CooperationAdjustmentController")) {
            document=switch (method) {
                case "createAdjustment" -> "adjust";
                case "updateApproveAdjustment" -> "approveAdjustment";
                case "updateRejectAdjustment" -> "rejectAdjustment";
                default -> null;
            };
        }
        boolean warning=method.equals("createFromWarning")
                && (controller.equals("FabricPurchaseController") || controller.equals("AccessoryPurchaseController"));
        // 检验、抵扣的批量操作只匹配供应业务入口。
        boolean supplyBatch=controller.equals("SupplyController") && (method.equals("updateInspectionApproval") || method.equals("executeReservationTransition"));
        if (document==null && !schedule && !supplyBatch && !method.startsWith("update") && !method.startsWith("create") && !method.startsWith("batch")
                && !method.equals("executeTransition")) return;
        try {
            var args=point.getArgs();
            if(args.length==0)return;
            PageModule module=schedule ? PageModule.supplySchedule : HANDLERS.get(controller);
            if(controller.equals("PageRecordController") && method.equals("updateValues")) {
                if (!Integer.valueOf(1).equals(result.getData())) return;
                module=(PageModule)args[0];
            } else if(controller.equals("SupplyController") && args[0] instanceof SupplyKind kind) {
                module=PageModule.valueOf("supply"+kind.name());
            } else if(controller.equals("CooperationAdjustmentController") && args[0] instanceof CooperationKind kind) {
                if (kind!=CooperationKind.process && kind!=CooperationKind.material) return;
                module=PageModule.valueOf(kind.resource);
            } else if(controller.equals("CooperationController") && args[0] instanceof CooperationKind kind) {
                module=PageModule.valueOf(kind.resource);
            } else if(controller.equals("StockController") && args[0] instanceof StockKind kind) {
                module=PageModule.valueOf(kind.resource);
            } else if(controller.equals("NoticeController") && args[0] instanceof NoticeKind kind) {
                // 领料通知严格使用原路由绑定的面辅料类别。
                module=PageModule.valueOf(kind.resource);
            } else if(controller.equals("FinanceController") && args[0] instanceof FinanceKind kind) {
                // 避免同表应收和应付单据共用错误的按钮配置。
                module=PageModule.valueOf(kind.resource);
            } else if(controller.equals("SampleController") && args[0] instanceof Enum<?> kind) {
                module=PageModule.valueOf("sample"+Character.toUpperCase(kind.name().charAt(0))+kind.name().substring(1));
            }
            if(module==null || module.projection() || !PageDesignService.allowed(module.name(),"webhook")
                    || !PageDesignService.granted("system:webhook:send")) return;
            Object command=args[args.length-1];
            String action=warning ? "create" : document!=null ? document
                    : schedule ? SCHEDULE_METHODS.get(method) : action(method,command,args);
            if(action==null)return;
            List<Long> ids;
            if (supplyBatch || action.equals("inspectionBatch") || action.equals("deliveryBatch") || action.equals("split")
                    || action.equals("allocationBatch") || action.equals("copyBatch")
                    || RESERVATION_BATCH.containsKey(action)
                    || module==PageModule.orderTask && document!=null && (method.startsWith("batch") || action.equals("warehouse"))) {
                // 排期、检验、送货及任务批办只认成功响应中的真实主键，禁止使用请求中的来源键。
                if (!(result.getData() instanceof List<?> saved)) return;
                ids=saved.stream().map(BusinessWebhookAdvice::id).toList();
            } else if (document!=null && (module.cooperation()!=null || module==PageModule.fabricPurchase || module==PageModule.accessoryPurchase
                    || module==PageModule.fabricRequisition || module==PageModule.accessoryRequisition)) {
                // 采购审后调价携带行键，通知仍按采购单头读取。
                ids=List.of(id(get(command,"id")));
            } else if (warning || document!=null && module!=PageModule.materialPricing
                    || DOCUMENT_ACTIONS.containsKey(module) && method.equals("update")
                    || method.equals("create") || method.equals("createRecord")
                    || method.equals("updateRecord") || method.equals("executeTransition")) {
                // 无变更的修改命令不返回主键。预警转采购只认成功创建的采购单主键。
                if (result.getData()==null) return;
                ids=List.of(id(result.getData()));
            } else if (command instanceof PageRecords.Patch patch) {
                ids=List.of(patch.id());
            } else {
                ids=identifiers(command,module,method);
            }
            if(!ids.isEmpty())design.notifySuccess(module.name(),action,ids);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            // 主业务已完成，不能因外发错误诱导重试或记录敏感请求体。
            log.warn("未生成业务通知，动作 {} 原因 {}",method,failure.getClass().getSimpleName());
        }
    }

    /** 匹配成功写操作 -> 流程命令按本单动作白名单筛选 -> 未登记或删除返回空，不触发联动。 */
    static String action(String method,Object input,Object[] args) throws ReflectiveOperationException {
        return switch(method) {
            case "create","createRecord" -> "create";
            case "createDeliveries" -> args.length == 2 && args[0] instanceof SupplyKind kind && kind.delivery() ? "deliveryBatch" : null;
            case "createAllocations" -> args.length == 2 && args[0]==CooperationKind.process ? "allocationBatch" : null;
            case "createBatch" -> {
                if (args.length!=2 || !(args[0] instanceof SupplyKind kind)) yield null;
                if (kind.inspection()) yield "inspectionBatch";
                yield kind==SupplyKind.Hold || kind==SupplyKind.Transit ? "reservationBatch" : null;
            }
            case "executeReservationTransition" -> {
                if (args.length!=3 || args[0]!=SupplyKind.Hold && args[0]!=SupplyKind.Transit || !(args[1] instanceof String transition)) yield null;
                yield switch (transition) {
                    case "approve" -> "reservationApprove";
                    case "void" -> "reservationVoid";
                    case "reverse" -> "reservationReverse";
                    default -> null;
                };
            }
            case "updateInspectionApproval" -> args.length == 2 && args[0] instanceof SupplyKind kind && kind.inspection() ? "inspectionApprovalBatch" : null;
            case "update","updateValues","updateRecord","batchSave" -> "update";
            case "batchEnable","updateEnable" -> "enable";
            case "batchDisable","updateDisable" -> "disable";
            case "updateApprove","batchAudit","updateAudit" -> "approve";
            case "updateApproval" -> Boolean.TRUE.equals(get(input,"approved","approvedFlag"))?"approve":null;
            case "executeTransition" -> {
                // 销售单的独立控制器不传共表类别，必须同时匹配销售命令和白名单。
                if (args.length==2 && input instanceof SalesUpdateDTO.Transition && args[0] instanceof String action)
                    yield SalesService.TRANSITIONS.contains(action) ? action : null;
                // 制单与通知仅允许已落库且仍存在的单据触发回读。
                if (args.length==2 && input instanceof MpsUpdateDTO.Transition && args[0] instanceof String action)
                    yield !"delete".equals(action) && MpsService.TRANSITIONS.contains(action) ? action : null;
                if (args.length!=3 || !(args[1] instanceof String transition)) yield null;
                // 仅分派本单据实际可执行的动作，删除后不可重读或投递。
                if (args[0] instanceof CooperationKind kind) yield !"delete".equals(transition) && kind.transitions().contains(transition) ? transition : null;
                if (args[0] instanceof StockKind kind) yield !"delete".equals(transition) && kind.transitions().contains(transition) ? transition : null;
                if (args[0] instanceof NoticeKind kind) yield !"delete".equals(transition) && kind.transitions().contains(transition) ? transition : null;
                // 财务过账、反审核和冲销只能在原操作成功后通知。
                if (args[0] instanceof FinanceKind kind) yield kind.transitions().contains(transition) ? transition : null;
                if (args[0] instanceof SampleKind kind) yield kind.transitions().contains(transition) ? transition : null;
                // 这些单据可由已审核直接冲销，不经过库存过账步骤。
                if (args[0] instanceof SupplyKind kind && kind.inspection() && Set.of("submit","unsubmit").contains(transition))
                    yield transition;
                if (args[0] instanceof SupplyKind kind && (kind.inspection() || kind.delivery() || kind==SupplyKind.Schedule
                        || kind==SupplyKind.Hold || kind==SupplyKind.Transit))
                    yield Set.of("approve","void","reverse").contains(transition) ? transition : null;
                yield Set.of("enable","disable","approve","void","return").contains(transition) ? transition : null;
            }
            case "updateStatus" -> {
                if (get(input,"disabledFlag") instanceof Boolean flag) yield flag?"disable":"enable";
                if (get(input,"enabled") instanceof Boolean flag) yield flag?"enable":"disable";
                if (get(input,"status") instanceof Integer status && (status==0 || status==1)) yield status==1?"enable":"disable";
                yield null;
            }
            default -> null;
        };
    }

    private static final String MATRIX_IDS=BusinessWebhookAdvice.class.getName()+".inserted";

    /** 批量接口无主键返回，以当前请求内服务生成的主键关联新增行，避免修改调用者 DTO。 */
    static void inserted(String resource, Long id) {
        if(!"materialControl".equals(resource) && !"productSizePart".equals(resource))return;
        var request=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(request==null)return;
        String key=MATRIX_IDS+resource;
        var ids=new ArrayList<Long>();
        if(request.getAttribute(key,0) instanceof List<?> previous)previous.forEach(v->ids.add((Long)v));
        ids.add(id);
        request.setAttribute(key,ids,0);
    }

    /** 按提交方式提取原始命令主键 -> 日历取整批日期，矩阵合并本次新增行 -> 返回已提交且去重的记录标识。 */
    static List<Long> identifiers(Object input,PageModule module,String method) throws ReflectiveOperationException {
        if (module==PageModule.workday && method.equals("update") && input instanceof WorkdayDTO.Update days) {
            // 日历保存只返回数量，整批成功后只取已提交的主键重查，禁止使用请求里的字段值外发。
            return days.days().stream().map(WorkdayDTO.Patch::id).distinct().toList();
        }
        if (method.equals("batchSave")) {
            var request=org.springframework.web.context.request.RequestContextHolder.currentRequestAttributes();
            var created=new ArrayDeque<Long>();
            if(request.getAttribute(MATRIX_IDS+module.name(),0) instanceof List<?> list)
                list.forEach(v->created.add((Long)v));
            var ids=new ArrayList<Long>();
            for(Object row:(Collection<?>) get(input,"rows")) {
                Object value=get(row,"id");
                ids.add(value==null?created.remove():id(value));
            }
            if(!created.isEmpty())throw new IllegalStateException("保存行数不匹配");
            return ids;
        }
        if(!method.equals("update") && get(input,"targets","items","rows") instanceof Collection<?> rows) {
            var ids=new LinkedHashSet<Long>();
            for(Object row:rows)ids.add(id(get(row,"id")));
            return List.copyOf(ids);
        }
        return List.of(id(get(input,module==PageModule.productItemRoute?"itemId":"id")));
    }

    private static Long id(Object value) {
        long id=Long.parseLong(String.valueOf(value));
        if(id<=0)throw new IllegalArgumentException("无效记录");
        return id;
    }

    /** 只读取上述命令的固定主键和状态属性，不序列化请求体或解析用户传入的属性路径。 */
    private static Object get(Object value,String... fields) throws ReflectiveOperationException {
        for(String key:fields) {
            Class<?> type=value.getClass();
            String getter=type.isRecord()?key:"get"+Character.toUpperCase(key.charAt(0))+key.substring(1);
            try { return type.getMethod(getter).invoke(value); }
            catch(NoSuchMethodException absent) { /* 不同业务命令的受控别名 */ }
        }
        return null;
    }
}
