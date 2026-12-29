package com.diluxue.diplus.base.common.permission;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 受控请求体绑定前过滤建议，在请求解密之后、Jackson 类型绑定之前拦截并清理无权输入。
 *
 * <p>负责检测未知键、重复键与同属性多别名重复赋值（返回 30001），在新增入口校验必填字段修改权
 * （缺权返回 30005），剥离其余无权修改的受控属性（即使其值格式错误也不影响合法修改），
 * 并在反序列化完成后将合法已提交属性集合关联到目标对象实例供后续合并使用。
 * 已认证的开放应用写入须整单受理，禁止忽略无权字段后返回成功。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
@Slf4j
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE + 200)
public class FieldRequestAdvice extends RequestBodyAdviceAdapter {

    /** 显式传入的字段注册表实例，未在容器启动时用于独立单元测试。 */
    private final FieldAccess explicitFieldAccess;

    private final ObjectProvider<FieldAccess> fieldAccessProvider;

    private final ObjectMapper objectMapper;

    /**
     * Spring 容器装配构造器，支持无注册表切片测试安全启动并同步绑定容器校验器。
     *
     * <p>执行流程：步骤一 -> 保存可选注册表提供器与主 ObjectMapper ->
     * 步骤二 -> 若注册表与容器校验器均存在，则将容器校验器绑定至注册表供合并校验复用。</p>
     *
     * @param fieldAccessProvider 字段权限注册表可选提供器
     * @param validatorProvider   项目 Bean Validation 校验器可选提供器
     * @param objectMapper        主 Jackson ObjectMapper
     */
    @Autowired
    public FieldRequestAdvice(ObjectProvider<FieldAccess> fieldAccessProvider,
                              ObjectProvider<Validator> validatorProvider,
                              ObjectMapper objectMapper) {
        this.explicitFieldAccess = null;
        this.fieldAccessProvider = fieldAccessProvider;
        this.objectMapper = objectMapper;
        // 若容器同时存在字段注册表与校验器，则完成绑定，使 merge 复用容器级校验器。
        FieldAccess access = fieldAccessProvider.getIfAvailable();
        Validator validator = validatorProvider.getIfAvailable();
        if (access != null && validator != null) {
            access.setValidator(validator);
        }
    }

    /**
     * 供非容器单元测试直接装配的构造器。
     *
     * <p>执行流程：步骤一 -> 保存显式字段注册表与 ObjectMapper，不依赖 Spring 容器提供器。</p>
     *
     * @param fieldAccess  字段权限注册表实例
     * @param objectMapper Jackson ObjectMapper
     */
    public FieldRequestAdvice(FieldAccess fieldAccess, ObjectMapper objectMapper) {
        this.explicitFieldAccess = fieldAccess;
        this.fieldAccessProvider = null;
        this.objectMapper = objectMapper;
    }

    /**
     * 仅对已在字段权限注册表中登记为输入类型（CREATE/UPDATE）的请求体生效。
     *
     * <p>执行流程：步骤一 -> 解析目标原始类型与当前生效字段注册表 ->
     * 步骤二 -> 仅当注册表存在且目标类型属于已登记输入类型时返回 true。</p>
     *
     * @param methodParameter 控制器方法参数元数据
     * @param targetType      目标反序列化类型
     * @param converterType   消息转换器类型
     * @return 是否拦截当前请求体
     */
    @Override
    public boolean supports(MethodParameter methodParameter, Type targetType,
                            Class<? extends HttpMessageConverter<?>> converterType) {
        FieldAccess access = resolveFieldAccess();
        Class<?> rawType = resolveRawClass(methodParameter, targetType);
        return access != null && rawType != null && access.isInputType(rawType);
    }

    /**
     * 在 Jackson 绑定前解析原始 JSON 顶层键，拦截非法结构、校验新增必填权并剔除无权输入。
     *
     * <p>执行流程：步骤一 -> 清理旧暂存并读取请求体字节，空体直接放行给框架按原契约处理 ->
     * 步骤二 -> 使用严格重复键检测解析顶层 JSON 对象，逐项检查未知键、重复键与同属性多别名冲突（报 30001）；
     * 命中同资源但本操作不允许填写的已识别业务字段（如只读字段或关联输出属性）时核查重复后跳过其值 ->
     * 步骤三 -> 管理端跳过无权字段，开放应用对不可写字段整单拒绝，其余保留并记录属性名 ->
     * 步骤四 -> 新增入口核查全部必填字段修改权，缺任一项抛出 30005 ->
     * 步骤五 -> 暂存本次合法已提交属性集，并返回重编码后的干净输入流。</p>
     *
     * @param inputMessage  可能已经过解密的 HTTP 输入消息
     * @param parameter     控制器方法参数
     * @param targetType    目标 DTO 类型
     * @param converterType 消息转换器类型
     * @return 过滤无权输入后的 HTTP 输入消息
     * @throws IOException 读取请求流失败时抛出
     */
    @Override
    public HttpInputMessage beforeBodyRead(HttpInputMessage inputMessage, MethodParameter parameter,
                                           Type targetType, Class<? extends HttpMessageConverter<?>> converterType)
            throws IOException {
        // 先清空当前线程可能残留的暂存记录，避免上一次异常中止污染本次请求。
        RequestUtil.setPendingSubmittedProperties(null);
        FieldAccess access = resolveFieldAccess();
        Class<?> rawType = resolveRawClass(parameter, targetType);
        FieldAccess.TypeMetadata metadata = access == null ? null : access.metadata(rawType);
        if (metadata == null) {
            return inputMessage;
        }

        // 读取完整请求体字节，用于流式严格解析与重编码干净 JSON。
        byte[] rawBytes = inputMessage.getBody().readAllBytes();
        if (rawBytes.length == 0 || isBlankUtf8(rawBytes)) {
            return wrapMessage(inputMessage.getHeaders(), rawBytes);
        }

        // 构造过滤后的 JSON 对象节点，仅装入普通属性与有权修改的受控属性。
        ObjectNode filteredNode = objectMapper.createObjectNode();
        // 记录本次实际合法且允许绑定的 Java 属性名集合，供 afterBodyRead 关联到 DTO 实例。
        Set<String> acceptedProperties = new LinkedHashSet<>();
        // 跟踪顶层出现过的原始 JSON 键，防止同一键重复出现。
        Set<String> seenJsonKeys = new HashSet<>();
        // 跟踪顶层已命中的当前输入 DTO Java 属性名，防止同一属性通过多个别名重复赋值。
        Set<String> seenProperties = new HashSet<>();
        // 跟踪顶层已被忽略的同资源只读或派生业务字段规范标识，防止同一不可写字段通过多别名重复赋值。
        Set<String> seenIgnoredFields = new HashSet<>();

        try (JsonParser parser = objectMapper.getFactory().createParser(rawBytes)) {
            // 开启严格重复键检测，使顶层及嵌套 JSON 对象中的重复键均被立即拦截。
            parser.enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            JsonToken firstToken = parser.nextToken();
            if (firstToken == null) {
                return wrapMessage(inputMessage.getHeaders(), rawBytes);
            }
            if (firstToken != JsonToken.START_OBJECT) {
                throw paramError("请求体必须为 JSON 对象", rawType.getSimpleName());
            }

            while (parser.nextToken() != JsonToken.END_OBJECT) {
                String jsonKey = parser.currentName();
                // 前进到当前属性的值起始 token，准备决定跳过或保留。
                JsonToken valueToken = parser.nextToken();
                if (valueToken == null) {
                    throw paramError("参数JSON格式错误", rawType.getSimpleName());
                }
                FieldAccess.PropertyBinding binding = metadata.findByJsonKey(jsonKey);
                if (binding == null) {
                    // 非当前输入 DTO 属性时，进一步检查是否属于当前资源已识别的受控业务字段（如只读字段或派生展示属性）。
                    String recognizedField = access.findRecognizedControlledField(metadata, jsonKey);
                    if (recognizedField == null) {
                        throw paramError("存在未支持的请求属性", rawType.getSimpleName() + "." + jsonKey);
                    }
                    if (!seenJsonKeys.add(jsonKey)) {
                        throw paramError("请求属性重复", rawType.getSimpleName() + "." + jsonKey);
                    }
                    if (!seenIgnoredFields.add(recognizedField)) {
                        throw paramError("同一属性不能重复赋值", rawType.getSimpleName() + "." + recognizedField);
                    }
                    // 应用误填其他操作或只读输出专用字段，不允许静默丢失。
                    if (RequestUtil.getOpenAccount() != null) {
                        throw paramError("当前操作不允许填写该字段", rawType.getSimpleName() + "." + recognizedField);
                    }
                    // 普通请求不进入绑定也不记入已提交集合。
                    parser.skipChildren();
                    continue;
                }
                if (!seenJsonKeys.add(jsonKey)) {
                    throw paramError("请求属性重复", rawType.getSimpleName() + "." + jsonKey);
                }
                if (!seenProperties.add(binding.fieldName())) {
                    throw paramError("同一属性不能重复赋值", rawType.getSimpleName() + "." + binding.fieldName());
                }

                // 普通属性始终保留；受控属性须具备修改权才保留，无权时在绑定前彻底跳过。
                boolean allowed = binding.isPlain()
                        || access.canEdit(binding.resourceCode(), binding.fieldCode());
                if (!allowed) {
                    // 所有开放应用都拒绝部分写入，包括显式 null、false 和别名，与是否提供来源头无关。
                    if (RequestUtil.getOpenAccount() != null) {
                        AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
                        access.requireEdit(binding.resourceCode(), binding.fieldCode());
                    }
                    // 无权显式执行动作时终止整次保存，避免静默改用相反默认值。
                    if (valueToken.isBoolean()) {
                        // 受控输入通过 MAP 声明具体触发值，未声明时不改变过滤流程。
                        for (boolean trigger : binding.field().getAnnotation(FieldProperty.class).requireEditWhen()) {
                            if (trigger == parser.getBooleanValue()) {
                                // 复用专用动作的授权异常与审计标记。
                                AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
                                access.requireEdit(binding.resourceCode(), binding.fieldCode());
                            }
                        }
                    }
                    // 即使无权字段的值类型错误或为复杂嵌套结构，直接跳过不进入 Jackson 类型绑定。
                    parser.skipChildren();
                    continue;
                }
                // 保留合法字段的值节点（支持显式 null、false、0、空字符串与空数组）。
                JsonNode valueNode = objectMapper.readTree(parser);
                if (RequestUtil.getOpenAccount() != null) {
                    checkNested(access, binding, valueNode);
                }
                filteredNode.set(jsonKey, valueNode == null ? objectMapper.nullNode() : valueNode);
                acceptedProperties.add(binding.fieldName());
            }

            // 禁止顶层对象结束后夹带多余尾随内容。
            if (parser.nextToken() != null) {
                throw paramError("参数JSON格式错误", rawType.getSimpleName());
            }
        } catch (JsonProcessingException failure) {
            // 区分重复键与一般 JSON 语法错误，均按 30001 参数错误返回。
            String detail = failure.getOriginalMessage();
            String message = detail != null && detail.contains("Duplicate field")
                    ? "请求属性重复"
                    : "参数JSON格式错误";
            AuditErrorMarker.markCurrent(AuditErrorMarker.PARAM_VALIDATION, AuditErrorMarker.WARN);
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
            log.error("字段权限 - 解析受控请求体失败, type: {}", rawType.getSimpleName(), exception);
            throw exception;
        }

        // 新增入口必须在交给 @Valid 前先检查全部必填受控字段的修改权，缺权返回 30005。
        if (metadata.purpose() == FieldResource.Purpose.CREATE) {
            List<String> missingFieldNames = new ArrayList<>();
            for (FieldAccess.PropertyBinding requiredBinding : metadata.requiredCreateProperties()) {
                if (!access.canEdit(requiredBinding.resourceCode(), requiredBinding.fieldCode())) {
                    missingFieldNames.add(requiredBinding.fieldDisplayName());
                }
            }
            if (!missingFieldNames.isEmpty()) {
                AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
                BusinessException exception = new BusinessException(
                        UserErrorCode.NO_PERMISSION,
                        "缺少必填字段修改权限：" + String.join("、", missingFieldNames)
                );
                log.error("字段权限 - 新增入口缺少必填修改权, missingCount: {}", missingFieldNames.size(), exception);
                throw exception;
            }
        }

        // 暂存本次通过过滤的合法属性名集合，待 afterBodyRead 绑定到反序列化后的对象实例。
        RequestUtil.setPendingSubmittedProperties(acceptedProperties);
        // 重新序列化过滤后的干净 JSON 交给 Jackson 完成类型绑定与 setter 规范化。
        byte[] filteredBytes = objectMapper.writeValueAsBytes(filteredNode);
        return wrapMessage(inputMessage.getHeaders(), filteredBytes);
    }

    /**
     * 仅检查已登记的嵌套输入模型。明细、批量及 JSON 请求分段共用同一套字段映射，
     * 动态列容器、文件与独立业务动作的校验仍由各自服务处理。
     * @param access 当前字段注册表
     * @param parent 已通过修改权校验的属性
     * @param value 原始 JSON 节点，区分未提交与显式空值
     */
    private void checkNested(FieldAccess access, FieldAccess.PropertyBinding parent, JsonNode value) throws JsonProcessingException {
        if (value == null || !value.isContainerNode() || value.isEmpty()) return;
        var type = objectMapper.constructType(parent.field().getGenericType());
        if (type.isCollectionLikeType() || type.isArrayType()) {
            if (type.getContentType() == null || !value.isArray()) return;
            type = type.getContentType();
        }
        if (!access.isInputType(type.getRawClass())) return;
        // 复用业务注册的真实新增、更新模型，表单主键和版本仍按原绑定处理。
        var row = access.metadata(type.getRawClass());
        Class<?> createType = row.type().getAnnotation(FieldResource.class).newRow();
        var create = createType == Void.class ? null : access.metadata(createType);
        if (createType != Void.class && (create == null || create.purpose() != FieldResource.Purpose.CREATE
                || row.findByJsonKey("id") == null || !row.findByJsonKey("id").isPlain())) {
            throw new IllegalStateException("未登记新增行字段模型：" + createType.getName());
        }
        // 同一批次内每个新增或编辑字段只查询一次有效权限，避免大批量明细反复扫描授权清单。
        Set<FieldAccess.PropertyBinding> checked = new HashSet<>();
        if (value.isArray()) {
            for (JsonNode item : value) checkRow(access, row, create, item, checked);
        } else {
            checkRow(access, row, create, value, checked);
        }
    }

    /** 逐键检查显式提交的明细值，不能先绑定后按非空值推断输入。 */
    private void checkRow(FieldAccess access, FieldAccess.TypeMetadata row,
                          FieldAccess.TypeMetadata create, JsonNode item,
                          Set<FieldAccess.PropertyBinding> checked) throws JsonProcessingException {
        if (!item.isObject()) return;
        // 与后续 DTO 绑定采用相同的主键转换规则。空字符串被转换成 null 时也应核验新增权限。
        var target = row;
        if (create != null && (!item.hasNonNull("id")
                || objectMapper.treeToValue(item.get("id"), row.findByJsonKey("id").field().getType()) == null)) {
            target = create;
        }
        Set<String> submitted = new HashSet<>();
        for (var entry : item.properties()) {
            String key = entry.getKey();
            var original = row.findByJsonKey(key);
            if (original != null && original.isPlain()) continue;
            var binding = target.findByJsonKey(key);
            if (binding == null || original == null) {
                if (original != null || binding != null || access.findRecognizedControlledField(row, key) != null
                        || access.findRecognizedControlledField(target, key) != null) {
                    throw paramError("当前操作不允许填写该明细字段", row.type().getSimpleName() + "." + key);
                }
                continue;
            }
            if (!submitted.add(binding.fieldName())) {
                throw paramError("同一明细属性不能重复赋值", row.type().getSimpleName() + "." + binding.fieldName());
            }
            if (!binding.isPlain() && checked.add(binding) && !access.canEdit(binding.resourceCode(), binding.fieldCode())) {
                AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
                access.requireEdit(binding.resourceCode(), binding.fieldCode());
            }
            checkNested(access, binding, entry.getValue());
        }
    }

    /**
     * 在 Jackson 完成反序列化后，将暂存的合法已提交属性集合绑定到具体 DTO 对象实例。
     *
     * <p>执行流程：步骤一 -> 取出并清除线程暂存属性集 ->
     * 步骤二 -> 若已反序列化出对象且存在暂存属性集，则按引用身份写入请求上下文 ->
     * 步骤三 -> 原样返回反序列化结果。</p>
     *
     * @param body          反序列化后的 DTO 实例
     * @param inputMessage  HTTP 输入消息
     * @param parameter     控制器方法参数
     * @param targetType    目标类型
     * @param converterType 消息转换器类型
     * @return 原始反序列化对象
     */
    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
                                Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 消费绑定前暂存的合法属性名集合并立即清空暂存槽。
        Set<String> pending = RequestUtil.consumePendingSubmittedProperties();
        if (body != null && pending != null) {
            // 按对象引用身份记录本次实际合法提交的属性名集合，供 submitted 与 merge 使用。
            RequestUtil.recordSubmittedProperties(body, pending);
        }
        return body;
    }

    /**
     * 空请求体场景下清理可能残留的暂存属性集合。
     *
     * <p>执行流程：步骤一 -> 清空线程暂存槽 -> 步骤二 -> 原样返回空体处理结果。</p>
     *
     * @param body          空体默认对象
     * @param inputMessage  HTTP 输入消息
     * @param parameter     控制器方法参数
     * @param targetType    目标类型
     * @param converterType 消息转换器类型
     * @return 原始对象
     */
    @Override
    public Object handleEmptyBody(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
                                  Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 防止空请求体留下脏暂存状态。
        RequestUtil.consumePendingSubmittedProperties();
        return body;
    }

    /**
     * 解析当前生效的字段权限注册表实例。
     *
     * <p>执行流程：步骤一 -> 优先返回构造时显式传入的实例 ->
     * 步骤二 -> 其次取 Spring 容器 Bean -> 步骤三 -> 仍为空时回退 FieldAccess.current()。</p>
     *
     * @return 当前生效的字段注册表实例；不存在时返回 {@code null}
     */
    private FieldAccess resolveFieldAccess() {
        if (explicitFieldAccess != null) {
            return explicitFieldAccess;
        }
        FieldAccess provided = fieldAccessProvider == null ? null : fieldAccessProvider.getIfAvailable();
        return provided != null ? provided : FieldAccess.current();
    }

    /**
     * 从控制器参数或目标类型中解析原始 Java 类型。
     *
     * <p>执行流程：步骤一 -> 目标类型为 Class 或 ParameterizedType 时直接提取原始类 ->
     * 步骤二 -> 否则回退使用 MethodParameter 的嵌套参数类型。</p>
     *
     * @param parameter  控制器方法参数
     * @param targetType 反射目标类型
     * @return 解析出的原始 Class；无法识别时返回 {@code null}
     */
    private static Class<?> resolveRawClass(MethodParameter parameter, Type targetType) {
        if (targetType instanceof Class<?> clazz) {
            return clazz;
        }
        if (targetType instanceof ParameterizedType parameterized
                && parameterized.getRawType() instanceof Class<?> raw) {
            return raw;
        }
        return parameter == null ? null : parameter.getNestedParameterType();
    }

    /**
     * 判断字节数组是否仅包含 ASCII 空白字符。
     *
     * <p>执行流程：步骤一 -> 遍历字节 -> 发现任意非空白字节返回 false，全部为空白返回 true。</p>
     *
     * @param bytes 请求体原始字节
     * @return 全部为空白返回 {@code true}
     */
    private static boolean isBlankUtf8(byte[] bytes) {
        for (byte value : bytes) {
            if (value != ' ' && value != '\t' && value != '\r' && value != '\n') {
                return false;
            }
        }
        return true;
    }

    /**
     * 构造标记参数校验审计分类并记录错误日志的 30001 业务异常。
     *
     * <p>执行流程：步骤一 -> 标记参数校验错误审计分类 ->
     * 步骤二 -> 构造 PARAM_ERROR 异常并记录不含受限值的错误日志后返回。</p>
     *
     * @param message 对外安全提示文案
     * @param target  用于日志定位的类型或键标识（不含请求值）
     * @return 待抛出的业务异常
     */
    private BusinessException paramError(String message, String target) {
        AuditErrorMarker.markCurrent(AuditErrorMarker.PARAM_VALIDATION, AuditErrorMarker.WARN);
        BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, message);
        log.error("字段权限 - 受控请求输入非法, target: {}", target, exception);
        return exception;
    }

    /**
     * 使用过滤后的 JSON 字节数组与原始请求头构造新的可重读输入消息。
     *
     * <p>执行流程：步骤一 -> 复制请求头并移除旧内容长度 ->
     * 步骤二 -> 返回基于内存字节流的 HttpInputMessage。</p>
     *
     * @param originalHeaders 原始请求头
     * @param bodyBytes       过滤后的请求体字节数组
     * @return 新的 HTTP 输入消息
     */
    private static HttpInputMessage wrapMessage(HttpHeaders originalHeaders, byte[] bodyBytes) {
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(originalHeaders);
        // 过滤后字节长度可能发生变化，移除旧 Content-Length 避免下游按原长度读取。
        headers.remove(HttpHeaders.CONTENT_LENGTH);
        return new FilteredHttpInputMessage(headers, bodyBytes);
    }

    /**
     * 基于过滤后字节数组封装的只读 HTTP 输入消息。
     *
     * @author lzl
     * @since 2026/12/21
     */
    private static final class FilteredHttpInputMessage implements HttpInputMessage {

        /** 清理长度头后的请求头副本。 */
        private final HttpHeaders headers;

        /** 过滤后的 UTF-8 JSON 字节内容。 */
        private final byte[] body;

        /**
         * 构造过滤后的 HTTP 输入消息。
         *
         * <p>执行流程：步骤一 -> 保存请求头副本与过滤后的请求体字节数组。</p>
         *
         * @param headers 请求头副本
         * @param body    过滤后的字节数组
         */
        private FilteredHttpInputMessage(HttpHeaders headers, byte[] body) {
            this.headers = headers;
            this.body = body;
        }

        /**
         * 返回过滤后请求体的内存输入流。
         *
         * <p>执行流程：步骤一 -> 基于过滤后的字节数组创建并返回 ByteArrayInputStream。</p>
         *
         * @return 过滤后的输入流
         */
        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(body);
        }

        /**
         * 返回请求头。
         *
         * <p>执行流程：步骤一 -> 返回构造时保存的请求头副本。</p>
         *
         * @return HTTP 请求头
         */
        @Override
        public HttpHeaders getHeaders() {
            return headers;
        }
    }
}
