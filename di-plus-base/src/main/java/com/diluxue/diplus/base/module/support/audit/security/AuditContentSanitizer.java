package com.diluxue.diplus.base.module.support.audit.security;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 审计请求、响应、异常和变更内容的统一安全清洗器。
 *
 * <p>执行顺序固定为硬拒绝字段删除 -> 注解策略处理 -> 数据变更隐私脱敏 -> JSON 序列化和长度限制。
 * 序列化失败返回安全占位文本，不向业务请求抛出异常。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Slf4j
@Component
public class AuditContentSanitizer {

    /** 错误日志的响应、内部消息和操作日志的失败原因均为 varchar(2000)。 */
    private static final int MESSAGE_MAX_LENGTH = 2000;

    /** 错误文本及响应摘要共用的凭据格式，按类编译一次，避免每个正常请求重新构造正则。 */
    private static final Pattern MESSAGE_CREDENTIAL = Pattern.compile(
            "(?i)(password|token|secret|authorization|cookie)\\s*[=:]\\s*(?:(?:Bearer|Basic)\\s+)?[^,;\\s]+");

    private static final Set<String> HARD_REJECT_NAMES = Set.of(
            "password", "oldpassword", "newpassword", "pwd", "passwd", "token", "accesstoken",
            "refreshtoken", "sessiontoken", "logintoken", "captcha", "captchacode", "smscode",
            "emailcode", "phonecode", "privatekey", "appsecret", "clientsecret", "signingkey",
            "databasepassword", "cookie", "authorization", "auth", "secret");

    private static final Set<String> DATA_CHANGE_MASK_NAMES = Set.of(
            "phone", "mobile", "telephone", "contactphone", "idcard", "identitycard", "bankcard",
            "cardnumber", "address", "detailaddress");

    /**
     * HTTP 默认清洗模式下需要移除的字段名称集合（用户定位经纬度不写入操作/错误审计，数据变更模式不受影响）。
     */
    private static final Set<String> DEFAULT_MODE_IGNORED_NAMES = Set.of("longitude", "latitude");

    /** LocalDateTime 时间字段在审计内容中的输出格式，避免序列化为 epoch 毫秒时间戳。 */
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** LocalDate 日期字段在审计内容中的输出格式，避免序列化为 epoch 毫秒时间戳。 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 标准 JavaBean 属性读取方法名前缀，用于无同名字段时的反射回退读取。 */
    private static final String GETTER_PREFIX = "get";

    private final ObjectMapper objectMapper;

    /**
     * 使用 Spring 的兼容 JSON Mapper 创建清洗器。
     *
     * 执行流程：复制注入的 legacy mapper 得到清洗器私有副本（保留 NON_NULL、宽松读等原有配置）->
     * 在副本上注册审计内容专用时间序列化模块，后注册以覆盖副本中 legacy 的 epoch 毫秒序列化器，
     * 使 LocalDateTime/LocalDate 输出为格式化字符串 -> 副本仅本类持有，不影响共享的 legacyJsonMapper Bean。
     *
     * @param objectMapper JSON Mapper（仅作为副本模板，共享 Bean 的序列化行为保持不变）
     */
    public AuditContentSanitizer(@Qualifier(LegacyJsonConfig.LEGACY_JSON_MAPPER) ObjectMapper objectMapper) {
        // 复制共享 legacy mapper 得到私有副本，避免本类的时间序列化定制污染共享 Bean
        this.objectMapper = objectMapper.copy();
        // 审计内容专用时间序列化模块，用于将时间字段输出为格式化字符串而非 epoch 毫秒
        SimpleModule auditTimeModule = new SimpleModule("auditTime");
        // 将 LocalDateTime 序列化为 yyyy-MM-dd HH:mm:ss 格式化字符串，覆盖副本中的 legacy 毫秒序列化器
        auditTimeModule.addSerializer(LocalDateTime.class, new JsonSerializer<LocalDateTime>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator generator, SerializerProvider provider) throws IOException {
                generator.writeString(DATE_TIME_FORMATTER.format(value));
            }
        });
        // 将 LocalDate 序列化为 yyyy-MM-dd 格式化字符串，覆盖副本中的 legacy 毫秒序列化器
        auditTimeModule.addSerializer(LocalDate.class, new JsonSerializer<LocalDate>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator generator, SerializerProvider provider) throws IOException {
                generator.writeString(DATE_FORMATTER.format(value));
            }
        });
        // 注册时间序列化模块到私有副本，生效范围仅限本清洗器
        this.objectMapper.registerModule(auditTimeModule);
    }

    /**
     * 按默认模式清洗对象并转换为 JSON。
     *
     * @param value 待清洗对象
     * @return 清洗后的 JSON 文本
     */
    public String sanitize(Object value) {
        return sanitize(value, AuditSanitizationMode.DEFAULT, Integer.MAX_VALUE).value();
    }

    /**
     * 按指定模式清洗对象并限制长度。
     *
     * 执行流程：步骤一 -> 空值直接返回空结果 -> 步骤二 -> 将目标对象转为 JSON 树 ->
     * 步骤三 -> 同步携带运行时对象与声明类型递归清洗对象及集合元素 -> 步骤四 -> 序列化并按上限截断。
     *
     * @param value 待清洗对象
     * @param mode 内容模式
     * @param maxLength 最大字符数，非正数表示不限制
     * @return 清洗结果
     */
    public SanitizedContent sanitize(Object value, AuditSanitizationMode mode, int maxLength) {
        if (value == null) {
            return new SanitizedContent(null, false);
        }
        try {
            // 转换为可变 JSON 树，确保清洗过程不修改业务返回原对象
            JsonNode tree = objectMapper.valueToTree(value);
            // 未指定模式时回退默认 HTTP 清洗模式
            AuditSanitizationMode effectiveMode = mode == null ? AuditSanitizationMode.DEFAULT : mode;
            // 携带运行时对象与声明类型递归遍历，确保集合与泛型容器内的元素类型注解生效
            sanitizeNode(tree, value, value.getClass(), null, effectiveMode);
            // 将清洗后的树序列化为审计 JSON 字符串
            String json = objectMapper.writeValueAsString(tree);
            // 按审计字段最大长度执行受控截断
            return limit(json, maxLength);
        } catch (Exception exception) {
            log.warn("审计内容清洗 - 序列化失败, type: {}", value.getClass().getName());
            return new SanitizedContent("[内容不可序列化]", false);
        }
    }

    /**
     * 清洗异常文本，避免连接串、密钥和凭据随堆栈进入日志。
     *
     * 执行流程：空文本直接返回 -> 清洗凭据 -> 按调用者指定的消息或堆栈上限截断。
     *
     * @param message 异常文本
     * @param maxLength 最大字符数
     * @return 清洗结果
     */
    public SanitizedContent sanitizeException(String message, int maxLength) {
        if (message == null) {
            return new SanitizedContent(null, false);
        }
        // 在截断前清洗完整内容，防止敏感字段在边界处被拆分。
        return limit(maskSecrets(message), maxLength);
    }

    /**
     * 将不受业务字数限制的消息转为安全、可入库的审计摘要，不改变客户端收到的校验明细。
     *
     * 执行流程：空值直接保留 -> 先清洗敏感项 -> 按列长裁剪并保留截断标志。
     *
     * @param message 原消息
     * @return 适用于审计摘要和消息列的文本
     */
    public static SanitizedContent auditMessage(String message) {
        // 表字段针对所有事件来源限制长度，包括未经过 HTTP 响应处理的异步命令。
        return limit(message == null ? null : maskSecrets(message), MESSAGE_MAX_LENGTH);
    }

    /**
     * 执行流程：匹配异常或消息中的凭据赋值 -> 用固定标记替代敏感内容。
     */
    private static String maskSecrets(String message) {
        // 标准认证头在凭据前可能带有认证方案，必须一并移除。
        return MESSAGE_CREDENTIAL.matcher(message).replaceAll("$1=[REDACTED]");
    }

    /**
     * 递归清洗 JSON 对象与数组节点，同步跟踪运行时源对象以保留集合和泛型元素的字段注解语义。
     *
     * 执行流程：步骤一 -> 空节点直接结束 ->
     * 步骤二 -> 对象节点分支按真实类型匹配硬拒绝、忽略与脱敏策略并递归子属性；
     * 数组节点分支按 Iterable 或原生数组同步取出运行时元素类型并逐项递归清洗。
     *
     * @param node 当前待清洗的 JSON 节点
     * @param sourceValue 与当前节点对应的运行时 Java 对象，缺失时允许为 null
     * @param declaredType 当前节点的声明类型，用于运行时值为空时的类型兜底
     * @param fieldName 当前节点所属属性名，顶层节点为空
     * @param mode 当前审计清洗模式
     */
    private void sanitizeNode(JsonNode node, Object sourceValue, Class<?> declaredType,
                              String fieldName, AuditSanitizationMode mode) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            // 优先使用运行时实际类型，避免泛型包装类擦除后丢失真实字段注解
            Class<?> effectiveType = sourceValue != null ? sourceValue.getClass() : declaredType;
            // 转为可变对象节点以支持字段移除与脱敏覆写
            ObjectNode objectNode = (ObjectNode) node;
            // 获取对象字段迭代器以便遍历过程中安全删除敏感属性
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            while (fields.hasNext()) {
                // 当前正在检查的属性名与值节点
                Map.Entry<String, JsonNode> entry = fields.next();
                // 原始 JSON 属性名
                String name = entry.getKey();
                // 归一化后的小写无符号属性名，用于硬拒绝与固定规则匹配
                String normalized = normalize(name);
                // 查找对应 Java 字段以读取 @AuditField 注解与子属性值
                Field field = findField(effectiveType, name);
                // 读取字段上的审计安全策略注解
                AuditField auditField = field == null ? null : field.getAnnotation(AuditField.class);
                if (HARD_REJECT_NAMES.contains(normalized)
                        || (mode == AuditSanitizationMode.DEFAULT && DEFAULT_MODE_IGNORED_NAMES.contains(normalized))
                        || (auditField != null && auditField.policy() == AuditFieldPolicy.IGNORE)) {
                    // 硬拒绝、默认模式忽略项及声明 IGNORE 的字段直接从审计树移除
                    fields.remove();
                    continue;
                }
                if (auditField != null && auditField.policy() == AuditFieldPolicy.MASK
                        && entry.getValue().isValueNode() && !entry.getValue().isNull()) {
                    // 按字段注解指定策略对非空标量值执行掩码替换
                    objectNode.put(name, createMask(auditField, name, entry.getValue().asText()));
                    continue;
                }
                if (mode == AuditSanitizationMode.DATA_CHANGE && DATA_CHANGE_MASK_NAMES.contains(normalized)
                        && entry.getValue().isValueNode() && !entry.getValue().isNull()) {
                    // 数据变更模式下对常见隐私字段执行默认掩码
                    objectNode.put(name, new DefaultAuditMaskStrategy().mask(name, entry.getValue().asText()));
                    continue;
                }
                // 提取子级运行时对象，保证嵌套集合或泛型载荷在下一层保留真实元素类型
                Object childSource = resolveChildSource(sourceValue, field, name);
                // 确定子级类型：优先取子值运行时类型，空值时回退字段声明类型
                Class<?> childType = childSource != null
                        ? childSource.getClass()
                        : (field != null ? field.getType() : Object.class);
                // 递归清洗子属性节点
                sanitizeNode(entry.getValue(), childSource, childType, name, mode);
            }
        } else if (node.isArray()) {
            // 转为数组节点并按容器类型同步遍历运行时元素
            ArrayNode arrayNode = (ArrayNode) node;
            if (sourceValue instanceof Iterable<?> iterable) {
                // 与 JSON 数组按相同迭代顺序对齐集合元素
                Iterator<?> sourceIterator = iterable.iterator();
                for (JsonNode item : arrayNode) {
                    // 取出当前元素对应的运行时对象，集合迭代完毕时回退 null
                    Object element = sourceIterator.hasNext() ? sourceIterator.next() : null;
                    // 使用当前元素真实运行时类型以匹配元素类上的 @AuditField 注解
                    Class<?> elementType = element != null ? element.getClass() : Object.class;
                    // 递归清洗集合元素节点
                    sanitizeNode(item, element, elementType, fieldName, mode);
                }
            } else if (sourceValue != null && sourceValue.getClass().isArray()) {
                // 缓存原生数组长度以限制下标访问边界
                int length = Array.getLength(sourceValue);
                // 缓存数组声明元素类型用于空元素兜底
                Class<?> componentType = sourceValue.getClass().getComponentType();
                // 按数组顺序同步遍历每个元素并执行递归清洗
                for (int index = 0; index < arrayNode.size(); index++) {
                    // 取出对应下标的运行时数组元素
                    Object element = index < length ? Array.get(sourceValue, index) : null;
                    // 优先使用元素运行时类型，元素为空时回退数组声明组件类型
                    Class<?> elementType = element != null ? element.getClass() : componentType;
                    // 递归清洗数组元素节点
                    sanitizeNode(arrayNode.get(index), element, elementType, fieldName, mode);
                }
            } else {
                // 无运行时容器对象时沿用数组组件类型或原声明类型执行兜底清洗
                Class<?> fallbackElementType = (declaredType != null && declaredType.isArray())
                        ? declaredType.getComponentType()
                        : declaredType;
                for (JsonNode item : arrayNode) {
                    // 递归清洗兜底数组元素节点
                    sanitizeNode(item, null, fallbackElementType, fieldName, mode);
                }
            }
        }
    }

    private String createMask(AuditField annotation, String fieldName, String value) {
        try {
            AuditMaskStrategy strategy = annotation.strategy().getDeclaredConstructor().newInstance();
            return strategy.mask(fieldName, value);
        } catch (ReflectiveOperationException exception) {
            log.warn("审计内容清洗 - 脱敏策略初始化失败, field: {}", fieldName);
            return new DefaultAuditMaskStrategy().mask(fieldName, value);
        }
    }

    /**
     * 沿继承链查找指定名称的 Java 字段。
     *
     * 执行流程：步骤一 -> 空类型或 Object 直接返回空 ->
     * 步骤二 -> 自当前类向父类逐级查找同名声明字段 -> 命中即返回，未命中返回 null。
     *
     * @param sourceType 目标类
     * @param fieldName 字段名
     * @return 匹配的字段对象，不存在时返回 null
     */
    private Field findField(Class<?> sourceType, String fieldName) {
        if (sourceType == null || sourceType == Object.class) {
            return null;
        }
        // 当前正在扫描的类节点，沿父类链向上推进直至 Object
        Class<?> current = sourceType;
        while (current != null && current != Object.class) {
            try {
                // 尝试从当前类声明中获取精确同名字段
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                // 当前类未声明时继续向父类查找
                current = current.getSuperclass();
            }
        }
        return null;
    }

    /**
     * 安全读取父对象上指定属性对应的运行时子值，供嵌套对象和集合继续保持真实类型。
     *
     * 执行流程：步骤一 -> 父对象为空直接返回 null ->
     * 步骤二 -> Map 类型按属性名取值；POJO 有匹配字段时优先反射读取；
     * 无同名字段时回退尝试标准 getter；任何反射不可访问时安全返回 null。
     *
     * @param sourceValue 父级运行时对象
     * @param field 已定位到的声明字段，可能为 null
     * @param propertyName JSON 属性名
     * @return 运行时子对象，无法读取时返回 null
     */
    private Object resolveChildSource(Object sourceValue, Field field, String propertyName) {
        if (sourceValue == null) {
            return null;
        }
        if (sourceValue instanceof Map<?, ?> map) {
            // Map 场景直接按属性键提取运行时子值，支持 Map 中嵌套 VO 或列表
            return map.get(propertyName);
        }
        if (field != null) {
            try {
                // JDK 17 下仅在允许反射访问时读取字段，避免跨模块封装抛出异常
                if (field.trySetAccessible()) {
                    return field.get(sourceValue);
                }
            } catch (IllegalAccessException ignored) {
                return null;
            }
        }
        if (propertyName == null || propertyName.isEmpty()) {
            return null;
        }
        // 构造标准 JavaBean getter 方法名用于兼容无同名字段的计算属性
        String getterName = GETTER_PREFIX + Character.toUpperCase(propertyName.charAt(0)) + propertyName.substring(1);
        try {
            // 仅查找公开无参 getter 避免触发副作用方法
            Method getter = sourceValue.getClass().getMethod(getterName);
            return getter.invoke(sourceValue);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    /**
     * 执行流程：未超长或未设上限时保留文本 -> 截断点若拆分代理对则前移一位 -> 标记截断。
     */
    private static SanitizedContent limit(String value, int maxLength) {
        // 原样保留空值与边界内的内容。
        if (value == null || maxLength <= 0 || value.length() <= maxLength) {
            return new SanitizedContent(value, false);
        }
        // 避免留下孤立的高代理字符导致 UTF-8 编码错误。
        int end = Character.isHighSurrogate(value.charAt(maxLength - 1)) ? maxLength - 1 : maxLength;
        // 截断标记供审计详情区分完整和部分内容。
        return new SanitizedContent(value.substring(0, end), true);
    }

    private String normalize(String value) {
        return value == null ? "" : value.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
    }
}
