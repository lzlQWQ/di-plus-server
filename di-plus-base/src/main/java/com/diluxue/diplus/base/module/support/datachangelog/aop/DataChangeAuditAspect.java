package com.diluxue.diplus.base.module.support.datachangelog.aop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据变更审计切面。
 *
 * <p>切面只负责声明式元数据、上下文快照和提交后投递，不参与业务事务和数据库写入，避免日志失败影响业务。
 * 目标 ID 无法解析时安全跳过，避免写入伪造关联。</p>
 */
@Aspect
@Component
@Slf4j
public class DataChangeAuditAspect {

    private final AuditEventPublisher publisher;
    private final AuditContentSanitizer sanitizer;
    private final ObjectMapper objectMapper;
    private final List<DataChangeLogSnapshotProvider> snapshotProviders;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer parameterNames = new DefaultParameterNameDiscoverer();

    /**
     * 字段中文标签缓存，key 为 快照类全限定名 + "#" + 字段名，
     * 用于避免每次审计都对快照类型做反射读取注解
     */
    private final ConcurrentHashMap<String, String> fieldLabelCache = new ConcurrentHashMap<>();

    public DataChangeAuditAspect(AuditEventPublisher publisher,
                                 AuditContentSanitizer sanitizer,
                                 @Qualifier(LegacyJsonConfig.LEGACY_JSON_MAPPER) ObjectMapper objectMapper,
                                 List<DataChangeLogSnapshotProvider> snapshotProviders) {
        this.publisher = publisher;
        this.sanitizer = sanitizer;
        this.objectMapper = objectMapper;
        this.snapshotProviders = snapshotProviders;
    }

    /** 拦截声明式数据变更并在成功提交后投递。 */
    @Around("@annotation(annotation)")
    public Object audit(ProceedingJoinPoint joinPoint, DataChangeAudit annotation) throws Throwable {
        String snapshotIdExpression = annotation.snapshotDataId().isBlank()
                ? annotation.targetDataId() : annotation.snapshotDataId();
        int snapshotBusinessType = annotation.snapshotBusinessType() < 0
                ? annotation.businessType() : annotation.snapshotBusinessType();
        Long beforeSnapshotId = evaluateId(joinPoint, snapshotIdExpression, null);
        DataChangeLogSnapshotProvider snapshotProvider = findSnapshotProvider(snapshotBusinessType);
        Object beforeSnapshot = beforeSnapshotId == null || snapshotProvider == null
                ? null : snapshotProvider.snapshot(beforeSnapshotId);
        Object result = joinPoint.proceed();
        Long targetDataId = evaluateId(joinPoint, annotation.targetDataId(), result);
        if (targetDataId == null || snapshotProvider == null) {
            if (targetDataId != null) {
                log.warn("数据变更审计缺少快照提供器, businessType: {}", annotation.businessType());
            }
            return result;
        }
        Long afterSnapshotId = evaluateId(joinPoint, snapshotIdExpression, result);
        Object afterSnapshot = annotation.action() == DataChangeLogActionEnum.DELETE || afterSnapshotId == null
                ? null : snapshotProvider.snapshot(afterSnapshotId);
        String beforeData = sanitizeSnapshot(beforeSnapshot);
        String afterData = sanitizeSnapshot(afterSnapshot);
        // 构建字段变更明细时传入快照对象，用于从快照类的 @DataChangeLogFieldLabel 注解解析字段中文标签
        List<AuditFieldChange> fields = createFieldChanges(beforeSnapshot, afterSnapshot, beforeData, afterData);
        if (fields.isEmpty()) {
            return result;
        }
        String targetName = evaluateText(joinPoint, annotation.targetDataName(), result);
        AuditContext context = AuditContextHolder.get();
        if (context == null) {
            context = AuditContext.builder().requestId(UUID.randomUUID().toString()).build();
        }
        String label = evaluateText(joinPoint, annotation.operationExpression(), result);
        String operation = label == null || label.isBlank() ? annotation.operation() : label;
        String changeSummary = operation + "，变更字段 " + fields.size() + " 个";
        DataChangeAuditEventCommand event = new DataChangeAuditEventCommand(context, targetDataId,
                annotation.businessType(), annotation.action().getValue(), AuditChangeSourceTypeEnum.HUMAN.getValue(),
                targetName, operation, null, null, null, null, changeSummary, fields,
                storedSnapshot(beforeData), storedSnapshot(afterData), null);
        publishAfterCommit(event);
        return result;
    }

    private DataChangeLogSnapshotProvider findSnapshotProvider(int businessType) {
        return snapshotProviders.stream().filter(provider -> provider.supports(businessType)).findFirst().orElse(null);
    }

    private String sanitizeSnapshot(Object snapshot) {
        return snapshot == null ? null
                : sanitizer.sanitize(snapshot, AuditSanitizationMode.DATA_CHANGE, Integer.MAX_VALUE).value();
    }

    /** 用完整的脱敏 JSON 计算差异。超过原快照存储上限时仅保留结构化变更，避免截断 JSON。 */
    private String storedSnapshot(String json) {
        return json != null && json.length() > 20_000 ? null : json;
    }

    /**
     * 根据脱敏前后的快照 JSON 构建字段级变更明细。
     *
     * <p>执行流程：解析前后快照 JSON -> 汇总两边全部字段名（保持出现顺序）-> 逐字段对比前后值 ->
     * 仅保留值发生变化的字段，字段中文标签从快照类的 {@link DataChangeLogFieldLabel} 注解解析，解析失败回退为字段名。</p>
     *
     * @param beforeSnapshot 变更前快照对象，可为 null，用于提供字段标签解析所需的快照类
     * @param afterSnapshot  变更后快照对象，可为 null，变更前快照为 null 时改由它提供快照类
     * @param beforeData     变更前快照脱敏后的 JSON 文本，可为 null
     * @param afterData      变更后快照脱敏后的 JSON 文本，可为 null
     * @return 字段级变更明细列表，无字段变化时返回空列表
     */
    private List<AuditFieldChange> createFieldChanges(Object beforeSnapshot, Object afterSnapshot,
                                                      String beforeData, String afterData) {
        JsonNode before = readObject(beforeData);
        JsonNode after = readObject(afterData);
        Set<String> fieldNames = new LinkedHashSet<>();
        collectFieldNames(before, fieldNames);
        collectFieldNames(after, fieldNames);
        // 取前后快照中第一个非空对象的 Class 作为标签解析依据，两个都为 null 时回退使用字段名
        Class<?> snapshotClass = beforeSnapshot != null ? beforeSnapshot.getClass()
                : (afterSnapshot != null ? afterSnapshot.getClass() : null);
        List<AuditFieldChange> changes = new ArrayList<>();
        for (String fieldName : fieldNames) {
            String beforeValue = valueOf(before, fieldName);
            String afterValue = valueOf(after, fieldName);
            if (!java.util.Objects.equals(beforeValue, afterValue)) {
                // 从快照类的 @DataChangeLogFieldLabel 注解解析字段中文标签，供前端详情弹窗展示
                String fieldLabel = resolveFieldLabel(snapshotClass, fieldName);
                changes.add(AuditFieldChange.builder().field(fieldName).label(fieldLabel)
                        .before(beforeValue).after(afterValue).masked(false).build());
            }
        }
        return changes;
    }

    /**
     * 解析字段在快照类上的中文标签。
     *
     * <p>执行流程：快照类为 null 时直接回退字段名 -> 命中缓存时直接返回缓存值 ->
     * 未命中时通过反射沿类层级查找字段并读取 {@link DataChangeLogFieldLabel} 注解后写入缓存 ->
     * 查不到字段或发生任何异常时回退字段名，保证标签解析失败不影响审计主流程。</p>
     *
     * @param snapshotClass 快照对象的 Class，可为 null
     * @param fieldName     快照 JSON 中的字段名
     * @return 字段中文标签；无注解、注解值为空、字段不存在或解析异常时回退为字段名本身
     */
    private String resolveFieldLabel(Class<?> snapshotClass, String fieldName) {
        if (snapshotClass == null) {
            return fieldName;
        }
        // 以 类全限定名 + "#" + 字段名 为缓存键，避免对同一字段重复反射读取注解
        String cacheKey = snapshotClass.getName() + "#" + fieldName;
        return fieldLabelCache.computeIfAbsent(cacheKey, key -> loadFieldLabel(snapshotClass, fieldName));
    }

    /**
     * 通过反射从快照类及其父类中查找字段并读取 {@link DataChangeLogFieldLabel} 注解值。
     *
     * <p>执行流程：从快照类开始沿父类链逐层调用 getDeclaredField 查找字段 -> 找到后读取注解 ->
     * 注解存在且值非空时返回注解值；字段不存在、注解缺失或值空白时回退字段名 ->
     * 任何反射异常均吞掉并回退字段名，仅以 debug 级日志记录，避免刷屏。</p>
     *
     * @param snapshotClass 快照对象的 Class
     * @param fieldName     待查找的字段名
     * @return 字段中文标签，解析失败时回退为字段名本身
     */
    private String loadFieldLabel(Class<?> snapshotClass, String fieldName) {
        try {
            Class<?> currentClass = snapshotClass;
            while (currentClass != null && currentClass != Object.class) {
                try {
                    Field field = currentClass.getDeclaredField(fieldName);
                    DataChangeLogFieldLabel label = field.getAnnotation(DataChangeLogFieldLabel.class);
                    return label != null && !label.value().isBlank() ? label.value() : fieldName;
                } catch (NoSuchFieldException ignored) {
                    // 当前层没有该字段，继续向父类查找
                    currentClass = currentClass.getSuperclass();
                }
            }
            return fieldName;
        } catch (Exception exception) {
            log.debug("数据变更审计字段标签解析失败, fieldName: {}", fieldName, exception);
            return fieldName;
        }
    }

    private JsonNode readObject(String json) {
        if (json == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node != null && node.isObject() ? node : null;
        } catch (Exception exception) {
            log.warn("数据变更审计快照解析失败");
            return null;
        }
    }

    private void collectFieldNames(JsonNode node, Set<String> fieldNames) {
        if (node == null) {
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            fieldNames.add(fields.next().getKey());
        }
    }

    private String valueOf(JsonNode node, String fieldName) {
        if (node == null || !node.has(fieldName) || node.get(fieldName).isNull()) {
            return null;
        }
        JsonNode value = node.get(fieldName);
        return value.isValueNode() ? value.asText() : value.toString();
    }

    private void publishAfterCommit(DataChangeAuditEventCommand event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publisher.publish(event);
                }
            });
        } else {
            publisher.publish(event);
        }
    }

    private Long evaluateId(ProceedingJoinPoint joinPoint, String expression, Object result) {
        Object value = evaluate(joinPoint, expression, result);
        if (value == null && result instanceof com.diluxue.diplus.base.common.domain.ResponseDTO<?> response) {
            value = response.getData();
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String evaluateText(ProceedingJoinPoint joinPoint, String expression, Object result) {
        Object value = evaluate(joinPoint, expression, result);
        return value == null ? null : String.valueOf(value);
    }

    private Object evaluate(ProceedingJoinPoint joinPoint, String expression, Object result) {
        if (expression == null || expression.isBlank()) {
            return null;
        }
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            StandardEvaluationContext context = new StandardEvaluationContext();
            String[] names = parameterNames.getParameterNames(signature.getMethod());
            Object[] args = joinPoint.getArgs();
            if (names != null) {
                for (int i = 0; i < names.length; i++) {
                    context.setVariable(names[i], args[i]);
                }
            }
            context.setVariable("args", args);
            context.setVariable("result", result);
            return parser.parseExpression(expression).getValue(context);
        } catch (RuntimeException exception) {
            log.warn("数据变更审计表达式解析失败: {}", expression);
            return null;
        }
    }
}
