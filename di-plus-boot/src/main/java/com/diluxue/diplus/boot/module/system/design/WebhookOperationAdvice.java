package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.boot.module.business.externalrecord.controller.admin.ExternalRecordController;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 独立操作订阅。只处理 MVC 选中的业务写请求，和页面发布按钮分别授权、分别投递。
 * 路由决定订阅目标，请求体及响应实体不会交给发送服务。
 */
@Aspect
@Component
// 在来源幂等切面外层执行，返回时来源版本与业务数据必须均已提交。
@Order(Ordered.HIGHEST_PRECEDENCE + 40)
@RequiredArgsConstructor
@Slf4j
public class WebhookOperationAdvice {
    /** 同版本重放沿用原业务结果，不产生新的一次成功事件。 */
    public static final String REPLAYED = WebhookOperationAdvice.class.getName() + ".replayed";
    /** 这些方法的单个数字字符串是服务返回的业务主键。其他字符串可能是凭证或条码。 */
    private static final Set<String> ID_RESULTS = Set.of("add", "edit", "withdraw", "restore", "update", "create", "createRecord",
            "updateRecord", "executeTransition", "createAdmission", "createApplication", "createStatus", "createChange",
            "createAddition", "createPrimary", "createRemoval", "createRestoration", "createState", "createTransfer");
    /** 这些批处理仅返回已经成功处理的单据主键，不读取命令里的来源键。 */
    private static final Set<String> BATCH_RESULTS = Set.of("createBatch", "createDeliveries", "createAllocations",
            "createCopies", "executeReservationTransition", "updateInspectionApproval", "executeSplit", "executeCross");
    private final WebhookOperations operations;
    private final WebhookService hooks;

    /**
     * 成功响应经 MVC 身份、事务状态和路由三重检查后通知订阅方。
     * @param point 实际执行的控制器方法
     * @param result 该方法的原始响应，失败、预览、未提交或重复响应不投递
     */
    @AfterReturning(pointcut = "execution(public * com.diluxue.diplus.boot.module.business..controller.admin.*Controller.*(..))",
            returning = "result")
    public void success(JoinPoint point, ResponseDTO<?> result) {
        // 事务由业务服务负责。尚未提交的事务不得提前发送，内部调用不触发。
        if (result == null || !Boolean.TRUE.equals(result.getOk()) || !Objects.equals(ResponseDTO.OK_CODE, result.getCode())
                || !(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes context)
                || TransactionSynchronizationManager.isActualTransactionActive()) return;
        try {
            // 仅读取 MVC 选中的方法，避免内部调用其他控制器时重复入队。
            var request = context.getRequest();
            // 来源网关重放先前的成功响应，但没有新业务落库。
            var response = context.getResponse();
            if (response != null && (response.getStatus() >= 400
                    || "true".equals(response.getHeader("X-Source-Replayed")))) return;
            if ("GET".equals(request.getMethod()) || Boolean.TRUE.equals(request.getAttribute(REPLAYED))
                    || !(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) instanceof HandlerMethod handler)
                    || !handler.getMethod().equals(((MethodSignature) point.getSignature()).getMethod())) return;
            // 本地更正没有开放写入路由。只消费本次管理端事务实际提交的标记，不从请求体推断来源。
            if (ExternalRecordController.class.isAssignableFrom(handler.getBeanType())
                    && "updateLocal".equals(handler.getMethod().getName())) {
                var edit = ExternalRecordService.takeLocalEdit();
                if (edit != null && RequestUtil.getOpenAccount() == null && "PUT".equals(request.getMethod())
                        && "/admin/external-record/{kind}/local".equals(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))
                        && edit.id().toString().equals(result.getData()) && point.getArgs().length == 2
                        && edit.kind().equals(point.getArgs()[0])) {
                    hooks.localSuccess(edit, request);
                }
                return;
            }
            // 未登记或模拟预览操作不进入投递逻辑。
            var route = operations.resolve(request, handler);
            if (route == null || !PageDesignService.granted("system:webhook:send")) return;
            var args = point.getArgs();
            if (!committed(handler.getMethod(), args, result.getData())) return;
            hooks.operationSuccess(route, records(handler.getMethod(), args, result.getData()), request);
        } catch (RuntimeException failure) {
            // 原业务已完成，只记脱敏告警，不把订阅故障变成原单失败。
            log.warn("无法处理业务订阅，原业务结果已保留");
        }
    }

    /**
     * 核对共用成功响应中的实际写入结果，避免把校验结果、预览和无变化当成新记录。
     * @param method 已登记的控制器写方法
     * @param args 由框架绑定的真实参数
     * @param data 服务执行结果
     * @return 有正式写入语义时为真
     */
    static boolean committed(Method method, Object[] args, Object data) {
        // 月度复制默认试算，只有显式关闭预览才可能写入。
        if ("batchCopyMonth".equals(method.getName()) && (args.length == 0 || !Boolean.FALSE.equals(args[0]))) return false;
        // 表格解析成功并不保证已经导入，按实际事务保存行数判断。
        if (data instanceof ExcelImportResultVO<?> imported) return imported.getSavedCount() != null && imported.getSavedCount() > 0;
        if (data instanceof Integer count) return count > 0;
        if (data instanceof Boolean success) return success;
        // 评分批办可能全部失败，保留成功的部分。
        if (data instanceof List<?> list) return !list.isEmpty()
                && list.stream().anyMatch(row -> !(row instanceof SrmReviewVO.Result review) || review.success());
        // 仅声明 Void 的方法允许无数据成功，其他契约返回空表示没有实际变更。
        return data != null || ResolvableType.forMethodReturnType(method).getGeneric(0).resolve() == Void.class;
    }

    /**
     * 只保留已确认的主键。超量或未提供稳定标识时发送空数组，接收方按权限增量回查。
     * @param method 业务方法
     * @param args 只允许读取修改命令固定的 id 属性
     * @param data 成功响应中的主键或受信类型
     * @return 去重且顺序稳定的主键集合，绝不发送任意返回字符串
     */
    static List<String> records(Method method, Object[] args, Object data) {
        // 优先采用服务端生成的主键，数字字符串只接受已确认的签名。
        String name = method.getName();
        var ids = new LinkedHashSet<String>();
        if (data instanceof Long || data instanceof String && ID_RESULTS.contains(name)) {
            collect(ids, data);
        } else if (data instanceof PageDesignService.Row row) {
            collect(ids, row.getId());
        } else if (data instanceof List<?> rows && rows.size() <= 100) {
            // 整批只读取返回值，避免发送未成功的记录或源单主键。
            for (var row : rows) {
                if (row instanceof SrmReviewVO.Result review && review.success()) collect(ids, review.id());
                else if (BATCH_RESULTS.contains(name)) collect(ids, row);
            }
        } else if (data == null && (name.startsWith("update") || name.startsWith("delete"))) {
            // 只接收业务命令的 Long 类型主键，不解析 Map、JSON 字符串或任意属性路径。
            var parameters = method.getParameters();
            for (int index = 0; index < parameters.length; index++) {
                if (!parameters[index].isAnnotationPresent(RequestBody.class) || args[index] == null) continue;
                var type = parameters[index].getType();
                if (!type.getPackageName().startsWith("com.diluxue.diplus.boot.module.business.")) continue;
                try {
                    // 同时兼容 record 和带 getter 的传统 DTO。没有单一主键的命令不带记录列表。
                    var getter = type.getMethod(type.isRecord() ? "id" : "getId");
                    if (getter.getReturnType() == Long.class) collect(ids, getter.invoke(args[index]));
                } catch (ReflectiveOperationException absent) {
                    return List.of();
                }
            }
        }
        return List.copyOf(ids);
    }

    /**
     * 转为十进制正整数，拒绝前导零、负数、复合字符串和数值溢出。
     * @param ids 已验证的目标集合
     * @param value 来自上述受控契约的单个值，无法确认时忽略
     */
    private static void collect(Set<String> ids, Object value) {
        // 禁止对未知对象调用 toString，以防把业务信息拼入通知。
        if (!(value instanceof Long) && !(value instanceof String)) return;
        String text = value.toString();
        if (!text.matches("[1-9][0-9]{0,18}")) return;
        try {
            // 按数据库受支持的有符号 Java 主键范围校验。
            ids.add(Long.toString(Long.parseLong(text)));
        } catch (NumberFormatException overflow) {
            // 超出范围时只发送元数据。
        }
    }
}
