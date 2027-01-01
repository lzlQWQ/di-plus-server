package com.diluxue.diplus.base.common.permission;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import com.fasterxml.jackson.databind.util.NameTransformer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 字段级权限核心声明注册表与运行时访问控制器。
 *
 * <p>在启动期一次性扫描、校验并缓存所有接入类型的只读字段映射，不缓存任何用户的判断结果；
 * 运行期依据当前请求上下文统一驱动授权目录、输入过滤、编辑合并校验、JSON 输出过滤与 Excel 列裁剪。</p>
 *
 * @author lzl
 * @since 2026/12/21
 */
@Slf4j
public class FieldAccess {

    /** 业务资源标识与字段标识允许的最大字符长度。 */
    private static final int MAX_CODE_LENGTH = 64;

    /** 与全局异常处理器一致的多条参数校验文案协议分隔符。 */
    private static final String VALIDATION_MESSAGE_SEPARATOR = "|#|";

    /** 供静态工具类与无参序列化定制器回退使用的默认注册表实例。 */
    private static volatile FieldAccess defaultInstance;

    /** 当前线程临时激活的注册表实例，用于多实例测试隔离与并发验证。 */
    private static final ThreadLocal<FieldAccess> THREAD_INSTANCE = new ThreadLocal<>();

    /** 未注入容器校验器时惰性创建的默认 Bean Validation 校验器。 */
    private static volatile Validator defaultValidator;

    /** 按目录排序冻结的全部业务字段定义列表。 */
    private final List<Definition> catalog;
    private volatile Supplier<List<Definition>> extensionDefinitions = List::of;

    /** 动态字段按请求加载。静态字段仍由启动注册表校验，扩展标识永久不复用。 */
    public void setExtensionDefinitions(Supplier<List<Definition>> source) {
        this.extensionDefinitions = source;
    }

    /** 按资源标识与字段标识索引的字段定义只读映射。 */
    private final Map<FieldKey, Definition> definitionMap;

    /** 按接入 Java 类型索引的属性绑定与导出列只读元数据。 */
    private final Map<Class<?>, TypeMetadata> typeMetadataMap;

    /** 按业务资源标识索引的已识别受控 JSON 键（主名及别名）到规范化字段标识的只读映射，不含 PLAIN 键。 */
    private final Map<String, Map<String, String>> resourceRecognizedJsonKeys;

    /** 当前注册表用于合并后逐项属性校验的 Bean Validation 校验器。 */
    private volatile Validator validator;

    /**
     * 校验并注册全部接入字段级权限控制的模型类型，建立不可变只读映射。
     *
     * <p>执行流程：步骤一 -> 校验入参类型均带有 @FieldResource 且无重复或资源名冲突 ->
     * 步骤二 -> 第一遍收集全部 DEFINE 字段定义并校验标识长度、名称及唯一性 ->
     * 步骤三 -> 第二遍校验全部类型的实例属性（含继承属性）、plain 声明、别名冲突、未知标识及只读字段写入口 ->
     * 步骤四 -> 冻结字段目录与类型元数据映射。</p>
     *
     * @param types 需纳入字段级权限管理的模型类型数组
     */
    public FieldAccess(Class<?>... types) {
        this(List.of(), types);
    }

    /** 同一组模型在独立业务入口复用，字段目录和授权按入口隔离。 */
    public record Variant(String source, String target, String name, java.util.function.BooleanSupplier active,
                          Set<String> excludedFields) {
        /** 默认复用全部字段，保持已有资源的授权范围。 */
        public Variant(String source, String target, String name, java.util.function.BooleanSupplier active) {
            this(source, target, name, active, Set.of());
        }

        /** 冻结排除项，避免构造后被外部修改。 */
        public Variant {
            excludedFields = Set.copyOf(excludedFields);
        }
    }

    private final List<Variant> variants;

    private String effectiveResource(String code) {
        for (var variant : variants) {
            if (variant.source().equals(code) && variant.active().getAsBoolean()) return variant.target();
        }
        return code;
    }

    /** 保留既有入口的授权范围，未指定目标专属字段时仅应用原排除项。 */
    public FieldAccess(List<Variant> variants, Class<?>... types) {
        this(variants, Map.of(), types);
    }

    /**
     * 登记共用模型及各入口的专属字段。
     * 执行流程：校验字段定义 -> 核对目标入口及专属列 -> 生成各入口目录 ->
     * 校验共用模型的映射 -> 移除仅供映射使用的来源定义，避免非目标入口获得权限。
     *
     * @param variants 共用模型的实际业务入口
     * @param targetOnly 按目标资源指定仅能在该入口授权的字段
     * @param types 共用的输入、输出及导出模型
     * @throws IllegalStateException 专属字段缺失、冲突或没有匹配的入口
     */
    public FieldAccess(List<Variant> variants, Map<String, Set<String>> targetOnly, Class<?>... types) {
        this.variants = List.copyOf(variants);
        if (types == null) {
            throw new IllegalStateException("字段权限注册类型数组不能为空");
        }
        // 记录已注册类型顺序并拦截空元素与重复注册。
        Set<Class<?>> uniqueTypes = new LinkedHashSet<>();
        // 记录各资源标识对应的中文展示名称，防止同一资源声明冲突名称。
        Map<String, String> resourceNames = new LinkedHashMap<>();
        // 暂存每个已接入类型及其沿继承链展开的实例字段列表。
        Map<Class<?>, List<Field>> typeFields = new LinkedHashMap<>();
        for (Class<?> type : types) {
            if (type == null) {
                throw new IllegalStateException("字段权限注册类型不能包含 null");
            }
            if (!uniqueTypes.add(type)) {
                throw new IllegalStateException("字段权限重复注册类型：" + type.getName());
            }
            // 每个接入类型必须显式声明资源与用途元数据。
            FieldResource resourceAnnotation = type.getAnnotation(FieldResource.class);
            if (resourceAnnotation == null) {
                throw new IllegalStateException("类型未标注 @FieldResource：" + type.getName());
            }
            // 读取类级默认资源标识与中文名，校验合法性与跨类一致性。
            String classResourceCode = resourceAnnotation.value();
            if (!classResourceCode.isEmpty()) {
                validateCode(classResourceCode, "resourceCode", type.getName());
            }
            String classResourceName = resourceAnnotation.name();
            if (!classResourceName.isEmpty()) {
                if (classResourceCode.isEmpty()) {
                    throw new IllegalStateException("声明资源名称时必须同时指定 resourceCode：" + type.getName());
                }
                if (classResourceName.isBlank() || !classResourceName.equals(classResourceName.trim())) {
                    throw new IllegalStateException("资源名称不能包含首尾空白：" + type.getName());
                }
                String previousName = resourceNames.putIfAbsent(classResourceCode, classResourceName);
                if (previousName != null && !previousName.equals(classResourceName)) {
                    throw new IllegalStateException("同一资源标识声明了冲突名称：" + classResourceCode);
                }
            }
            // 沿继承链展开该类型全部实例字段，并检测父类字段被子类同名遮蔽的冲突。
            typeFields.put(type, collectInstanceFields(type));
        }

        // 第一遍收集全部 DEFINE 字段定义，以便第二遍跨类型核对 MAP 映射目标是否存在。
        List<OrderedDefinition> orderedDefinitions = new ArrayList<>();
        Map<FieldKey, Definition> definitions = new LinkedHashMap<>();
        // 递增序号用于保证相同 order 时的目录顺序严格稳定。
        int defineSequence = 0;
        for (Map.Entry<Class<?>, List<Field>> entry : typeFields.entrySet()) {
            Class<?> type = entry.getKey();
            FieldResource resourceAnnotation = type.getAnnotation(FieldResource.class);
            for (Field field : entry.getValue()) {
                FieldProperty propertyAnnotation = field.getAnnotation(FieldProperty.class);
                if (propertyAnnotation == null || propertyAnnotation.kind() != FieldProperty.Kind.DEFINE) {
                    continue;
                }
                // 解析并校验定义项的资源标识、字段标识与展示名称。
                String resourceCode = resolveResourceCode(propertyAnnotation, resourceAnnotation, type, field);
                String fieldCode = resolveFieldCode(propertyAnnotation, field);
                validateCode(resourceCode, "resourceCode", type.getName() + "#" + field.getName());
                validateCode(fieldCode, "fieldCode", type.getName() + "#" + field.getName());
                String fieldName = propertyAnnotation.name();
                if (fieldName.isBlank() || !fieldName.equals(fieldName.trim())) {
                    throw new IllegalStateException("字段定义缺少合法中文名称：" + type.getName() + "#" + field.getName());
                }
                String resourceName = resourceNames.get(resourceCode);
                if (resourceName == null || resourceName.isBlank()) {
                    throw new IllegalStateException("字段定义所属资源缺少中文名称：" + resourceCode);
                }
                FieldKey key = new FieldKey(resourceCode, fieldCode);
                Definition definition = new Definition(resourceCode, resourceName, fieldCode, fieldName, propertyAnnotation.editable());
                if (definitions.putIfAbsent(key, definition) != null) {
                    throw new IllegalStateException("重复定义业务字段标识：" + resourceCode + "." + fieldCode);
                }
                orderedDefinitions.add(new OrderedDefinition(propertyAnnotation.order(), defineSequence++, definition));
            }
        }
        // 按声明排序号升序整理最终对外目录，同序沿用注册顺序。
        orderedDefinitions.sort(Comparator.comparingInt(OrderedDefinition::order)
                .thenComparingInt(OrderedDefinition::sequence));
        List<Definition> sortedCatalog = new ArrayList<>(orderedDefinitions.size());
        for (OrderedDefinition ordered : orderedDefinitions) {
            sortedCatalog.add(ordered.definition());
        }
        // 同一来源字段只能归属一个目标，保留原始定义用于下方共用 DTO 和导出模型的映射校验。
        Map<FieldKey, String> owners = new LinkedHashMap<>();
        for (var entry : targetOnly.entrySet()) {
            // 目标必须是已声明的业务入口，错误名称不能导致专属字段被全部入口继承。
            var owner = variants.stream().filter(v -> v.target().equals(entry.getKey())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("未知专属字段入口 " + entry.getKey()));
            for (String field : entry.getValue()) {
                // 复用同一原始定义，禁止专属字段缺失、被目标排除或同时声明给其他目标。
                var key = new FieldKey(owner.source(), field);
                if (!definitions.containsKey(key) || owner.excludedFields().contains(field)
                        || owners.putIfAbsent(key, owner.target()) != null) {
                    throw new IllegalStateException("专属字段配置冲突 " + owner.target() + "." + field);
                }
            }
        }
        for (var variant : variants) {
            var originals = sortedCatalog.stream().filter(d -> d.resourceCode().equals(variant.source())).toList();
            if (originals.isEmpty()) throw new IllegalStateException("缺少复用字段来源 " + variant.source());
            // 排除项必须是来源已登记的字段，防止拼写错误把专用字段复制给其他入口。
            for (String excluded : variant.excludedFields()) {
                // 错误配置必须在注册阶段暴露，不能等用户访问时才发现。
                if (!definitions.containsKey(new FieldKey(variant.source(), excluded))) {
                    throw new IllegalStateException("未知排除字段 " + variant.source() + "." + excluded);
                }
            }
            for (var field : originals) {
                // 仅指定入口继承专属字段，其他入口包括以后新增的入口均不能查看或写入。
                String owner = owners.get(new FieldKey(variant.source(), field.fieldCode()));
                if (variant.excludedFields().contains(field.fieldCode()) || (owner != null && !owner.equals(variant.target()))) {
                    continue;
                }
                var definition = new Definition(variant.target(), variant.name(), field.fieldCode(), field.fieldName(), field.editable());
                if (definitions.putIfAbsent(new FieldKey(variant.target(), field.fieldCode()), definition) != null) {
                    throw new IllegalStateException("重复注册复用字段 " + variant.target());
                }
                sortedCatalog.add(definition);
            }
        }
        // 第二遍逐类校验全部实例属性分类、别名唯一性、未知字段与只读字段写入口约束。
        Map<Class<?>, TypeMetadata> metadataMap = new LinkedHashMap<>();
        for (Map.Entry<Class<?>, List<Field>> entry : typeFields.entrySet()) {
            Class<?> type = entry.getKey();
            TypeMetadata metadata = buildTypeMetadata(type, entry.getValue(), definitions);
            metadataMap.put(type, metadata);
        }
        // 共用输入和输出的映射已校验完毕。移除来源入口的专属字段，旧授权和管理员均不能绕过。
        if (!owners.isEmpty()) {
            definitions.keySet().removeAll(owners.keySet());
            sortedCatalog.removeIf(field -> owners.containsKey(new FieldKey(field.resourceCode(), field.fieldCode())));
        }
        this.catalog = Collections.unmodifiableList(sortedCatalog);
        this.definitionMap = Collections.unmodifiableMap(definitions);
        this.typeMetadataMap = Collections.unmodifiableMap(metadataMap);

        // 按资源汇总已注册类型中全部受控（DEFINE/MAP）属性的 JSON 主名与别名，供写入口识别并忽略不可写业务字段。
        Map<String, Map<String, String>> recognizedByResource = new LinkedHashMap<>();
        for (TypeMetadata metadata : metadataMap.values()) {
            for (Map.Entry<String, PropertyBinding> keyEntry : metadata.jsonKeyMap().entrySet()) {
                PropertyBinding binding = keyEntry.getValue();
                if (binding.isPlain()) {
                    continue;
                }
                Map<String, String> keyToField = recognizedByResource.computeIfAbsent(
                        binding.resourceCode(), ignored -> new LinkedHashMap<>());
                String previousField = keyToField.putIfAbsent(keyEntry.getKey(), binding.fieldCode());
                if (previousField != null && !previousField.equals(binding.fieldCode())) {
                    throw new IllegalStateException("同一资源内存在冲突的受控 JSON 属性映射："
                            + binding.resourceCode() + " key=" + keyEntry.getKey());
                }
            }
        }
        Map<String, Map<String, String>> frozenRecognized = new LinkedHashMap<>(recognizedByResource.size());
        for (Map.Entry<String, Map<String, String>> entry : recognizedByResource.entrySet()) {
            frozenRecognized.put(entry.getKey(), Collections.unmodifiableMap(entry.getValue()));
        }
        this.resourceRecognizedJsonKeys = Collections.unmodifiableMap(frozenRecognized);
    }

    /**
     * 更新校验组标记接口；编辑 DTO 的业务字段约束统一归入本组，仅在合并合法已提交字段时逐项校验。
     *
     * @author lzl
     * @since 2026/12/21
     */
    public interface Update {
    }

    /**
     * 授权目录中的单个业务字段只读定义。
     *
     * @param resourceCode 业务资源标识
     * @param resourceName 业务资源中文名称
     * @param fieldCode    业务字段标识
     * @param fieldName    业务字段中文名称
     * @param editable     业务是否允许授予修改权限
     * @author lzl
     * @since 2026/12/21
     */
    public record Definition(
            String resourceCode,
            String resourceName,
            String fieldCode,
            String fieldName,
            boolean editable
    ) {
    }

    /**
     * 经过字段权限裁剪后的受控 Excel 导出数据载体。
     *
     * @param heads 可见列对应的动态表头定义列表
     * @param rows  仅含可见列单元格值的行数据列表
     * @author lzl
     * @since 2026/12/21
     */
    public record FilteredExport(
            List<List<String>> heads,
            List<List<Object>> rows
    ) {
    }

    /**
     * 线程级激活作用域句柄，配合 try-with-resources 在结束时自动恢复原线程注册表。
     *
     * @author lzl
     * @since 2026/12/21
     */
    public interface Scope extends AutoCloseable {

        /**
         * 退出当前激活作用域并恢复进入前的线程注册表。
         */
        @Override
        void close();
    }

    /**
     * 设置应用默认的字段权限注册表实例，供静态导出入口与无参序列化配置共享。
     *
     * <p>执行流程：步骤一 -> 将传入实例写入静态默认引用。</p>
     *
     * @param instance 应用级只读字段注册表实例，可为空以清除默认绑定
     */
    public static void setDefault(FieldAccess instance) {
        defaultInstance = instance;
    }

    /**
     * 获取当前生效的字段权限注册表，优先使用当前线程临时激活实例，否则回退默认实例。
     *
     * <p>执行流程：步骤一 -> 读取当前线程激活实例 ->
     * 步骤二 -> 非空时直接返回，否则返回静态默认实例。</p>
     *
     * @return 当前生效的字段注册表实例；未注册时返回 {@code null}
     */
    public static FieldAccess current() {
        // 优先返回线程隔离实例，保障并发单测互不干扰。
        FieldAccess scoped = THREAD_INSTANCE.get();
        return scoped != null ? scoped : defaultInstance;
    }

    /**
     * 在当前线程临时激活本注册表实例，退出作用域时自动还原先前线程绑定。
     *
     * <p>执行流程：步骤一 -> 保存进入前的线程实例 -> 步骤二 -> 写入本实例 ->
     * 步骤三 -> 返回关闭时恢复原线程绑定的作用域句柄。</p>
     *
     * @return 可自动关闭的作用域句柄
     */
    public Scope activate() {
        // 记录进入作用域前的旧线程实例，用于关闭时无损恢复。
        FieldAccess previous = THREAD_INSTANCE.get();
        THREAD_INSTANCE.set(this);
        return () -> {
            if (previous == null) {
                THREAD_INSTANCE.remove();
            } else {
                THREAD_INSTANCE.set(previous);
            }
        };
    }

    /**
     * 为本注册表绑定项目容器管理的 Bean Validation 校验器。
     *
     * <p>执行流程：步骤一 -> 传入校验器非空时保存为当前校验器引用。</p>
     *
     * @param validator 项目容器提供的校验器实例
     */
    public void setValidator(Validator validator) {
        if (validator != null) {
            this.validator = validator;
        }
    }

    /**
     * 返回全部已登记业务字段的只读授权目录，供角色字段配置与个人授权预览组装使用。
     *
     * <p>执行流程：步骤一 -> 返回启动期冻结的不可变目录列表。</p>
     *
     * @return 按目录顺序排列的不可变字段定义列表
     */
    public List<Definition> catalog() {
        var all = new ArrayList<>(catalog);
        all.addAll(extensionDefinitions.get());
        return List.copyOf(all);
    }

    /**
     * 按资源标识与字段标识查询已登记的字段定义。
     *
     * <p>执行流程：步骤一 -> 任一标识为空时返回 null ->
     * 步骤二 -> 优先返回静态定义 -> 步骤三 -> 动态列及本人关联只读项按资源和字段查当前扩展目录，未登记时返回空。</p>
     *
     * @param resourceCode 业务资源标识
     * @param fieldCode    业务字段标识
     * @return 匹配的字段定义；未登记时返回 {@code null}
     */
    public Definition definition(String resourceCode, String fieldCode) {
        if (resourceCode == null || fieldCode == null) {
            return null;
        }
        // 静态声明不受扩展目录覆盖。
        var fixed = definitionMap.get(new FieldKey(resourceCode, fieldCode));
        if (fixed != null) return fixed;
        // 本人关联项由页面目录统一登记，内置人员字段沿用原字段名，仅动态人员字段带 ext_ 前缀。
        boolean related = resourceCode.endsWith("Related");
        if (!related && !fieldCode.startsWith("ext_")) return null;
        // 后缀只决定是否查目录。资源和字段必须成对命中，本人关联不接受可写定义。
        return extensionDefinitions.get().stream().filter(d -> d.resourceCode().equals(resourceCode)
                && d.fieldCode().equals(fieldCode) && (!related || !d.editable())).findFirst().orElse(null);
    }

    /**
     * 判断指定类型是否已接入当前字段权限注册表。
     *
     * <p>执行流程：步骤一 -> 类型非空且存在于元数据映射表时返回 true，否则返回 false。</p>
     *
     * @param type 待检查的 Java 类型
     * @return 已接入返回 {@code true}
     */
    public boolean isRegistered(Class<?> type) {
        return type != null && typeMetadataMap.containsKey(type);
    }

    /**
     * 判断指定类型是否为已登记的受控请求输入类型（新增或编辑）。
     *
     * <p>执行流程：步骤一 -> 查找类型元数据 ->
     * 步骤二 -> 用途为 CREATE 或 UPDATE 时返回 true，否则返回 false。</p>
     *
     * @param type 待检查的请求体类型
     * @return 已登记输入类型返回 {@code true}
     */
    public boolean isInputType(Class<?> type) {
        TypeMetadata metadata = type == null ? null : typeMetadataMap.get(type);
        return metadata != null && (metadata.purpose() == FieldResource.Purpose.CREATE
                || metadata.purpose() == FieldResource.Purpose.UPDATE);
    }

    /**
     * 判断当前请求用户是否具备指定业务字段的查看权限。
     *
     * <p>执行流程：步骤一 -> 核实字段已登记，未登记返回 false ->
     * 步骤二 -> 若当前用户为超级管理员则允许查看 ->
     * 步骤三 -> 读取当前请求有效权限（读取异常直接向上抛出不放行）并核对字段查看授权。</p>
     *
     * @param resourceCode 业务资源标识
     * @param fieldCode    业务字段标识
     * @return 具备查看权限返回 {@code true}，否则返回 {@code false}
     */
    public boolean canView(String resourceCode, String fieldCode) {
        resourceCode = effectiveResource(resourceCode);
        // 未登记的字段标识一律拒绝，防止绕过声明目录探测任意字段。
        Definition definition = definition(resourceCode, fieldCode);
        if (definition == null) {
            return false;
        }
        // 超级管理员拥有全部已登记字段的查看权限。
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        // 从当前请求上下文按需读取有效权限；权限源抛出的异常绝不捕获吞掉。
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getFieldPermissions() == null) {
            return false;
        }
        for (UserPermission.FieldGrant grant : permission.getFieldPermissions()) {
            if (grant != null
                    && resourceCode.equals(grant.getResourceCode())
                    && fieldCode.equals(grant.getFieldCode())) {
                return Boolean.TRUE.equals(grant.getCanView());
            }
        }
        return false;
    }

    /**
     * 用同一业务资源登记的 JSON 属性核对显示列归属，例如以创建人权限控制创建人姓名列。
     *
     * <p>执行流程：步骤一 -> 拒绝空键、动态字段和与正式权限键重名的展示键 ->
     * 步骤二 -> 优先查询本入口的精确映射，缺失时只从已声明的共用模型解析展示键 ->
     * 步骤三 -> 按实际业务入口重新核验对应固定字段的查看权。</p>
     *
     * @param resourceCode 当前页面使用的业务资源标识
     * @param jsonKey 页面列的 JSON 属性名
     * @return 仅登记了不同的固定权限键且当前身份能查看该键时返回真
     */
    public boolean canViewMappedColumn(String resourceCode, String jsonKey) {
        // 动态列只由业务页面的已授权字段集合决定。
        if (resourceCode == null || jsonKey == null || jsonKey.startsWith("ext_")) {
            return false;
        }
        // 原模型在独立入口使用时也以当前入口为准，正式字段不能借同名映射获权。
        String target = effectiveResource(resourceCode);
        if (definitionMap.containsKey(new FieldKey(target, jsonKey))) {
            return false;
        }
        // 入口自身声明的映射优先，禁止根据列名后缀猜测权限。
        String source = resourceRecognizedJsonKeys.getOrDefault(target, Map.of()).get(jsonKey);
        if (source == null) {
            // 例如生产订单与面料采购单共用输出模型，只有模型登记过的别名可以复用。
            for (Variant variant : variants) {
                if (!target.equals(variant.target())) continue;
                // 只取字段标识。排除项和专属字段由目标目录再次拦截，不能继承来源授权。
                source = resourceRecognizedJsonKeys.getOrDefault(variant.source(), Map.of()).get(jsonKey);
                if (source != null) break;
            }
        }
        // 映射只用于显示列的顺序与显隐，不改变序列化、导出或修改授权。
        return source != null && !source.equals(jsonKey) && !source.startsWith("ext_") && canView(resourceCode, source);
    }

    /**
     * 判断当前请求用户是否具备指定业务字段的修改权限。
     *
     * <p>执行流程：步骤一 -> 核实字段已登记且业务允许修改，只读或未知字段直接返回 false ->
     * 步骤二 -> 若当前用户为超级管理员则允许修改 ->
     * 步骤三 -> 读取当前请求有效权限（读取异常直接向上抛出不放行）并核对字段修改授权。</p>
     *
     * @param resourceCode 业务资源标识
     * @param fieldCode    业务字段标识
     * @return 具备修改权限返回 {@code true}，否则返回 {@code false}
     */
    public boolean canEdit(String resourceCode, String fieldCode) {
        resourceCode = effectiveResource(resourceCode);
        // 业务声明只读或未登记的字段，任何身份（含超级管理员）均不允许修改。
        Definition definition = definition(resourceCode, fieldCode);
        if (definition == null || !definition.editable()) {
            return false;
        }
        // 超级管理员对业务允许修改的字段具备写权限。
        RequestUser currentUser = RequestUtil.getRequestUser();
        if (currentUser != null && Boolean.TRUE.equals(currentUser.getAdministratorFlag())) {
            return true;
        }
        // 从当前请求上下文按需读取有效权限；读取异常原样抛出，绝不放行。
        UserPermission permission = RequestUtil.getUserPermission();
        if (permission == null || permission.getFieldPermissions() == null) {
            return false;
        }
        for (UserPermission.FieldGrant grant : permission.getFieldPermissions()) {
            if (grant != null
                    && resourceCode.equals(grant.getResourceCode())
                    && fieldCode.equals(grant.getFieldCode())) {
                return Boolean.TRUE.equals(grant.getCanEdit());
            }
        }
        return false;
    }

    /**
     * 强制校验当前请求用户对指定业务字段的修改权限，无权时抛出 30005 业务异常。
     *
     * <p>执行流程：步骤一 -> 调用 canEdit 判断修改权限（权限读取异常直接上抛） ->
     * 步骤二 -> 无权时记录不含敏感值的错误日志并抛出 NO_PERMISSION 业务异常。</p>
     *
     * @param resourceCode 业务资源标识
     * @param fieldCode    业务字段标识
     */
    public void requireEdit(String resourceCode, String fieldCode) {
        // 复用统一修改权判断，确保只读字段与权限源异常均不会被放行。
        if (canEdit(resourceCode, fieldCode)) {
            return;
        }
        // 仅拼接字段中文名称用于提示，不输出任何用户资料值。
        Definition definition = definition(resourceCode, fieldCode);
        String message = definition == null
                ? "无权修改该字段"
                : "缺少字段修改权限：" + definition.fieldName();
        BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, message);
        // 抛出异常前按日志规范记录字段标识，便于排查越权入口。
        log.error("字段权限 - 缺少字段修改权限, fieldKey: {}", resourceCode + "." + fieldCode, exception);
        throw exception;
    }

    /**
     * 判断指定输入对象在当前请求中是否合法且实际提交了某个 Java 属性。
     *
     * <p>执行流程：步骤一 -> 入参为空时返回 false ->
     * 步骤二 -> 从当前请求上下文按对象引用身份读取合法已提交属性集并判断是否包含该属性。</p>
     *
     * @param input    反序列化后的输入对象实例
     * @param property Java 属性名
     * @return 本次请求合法且实际提交了该属性返回 {@code true}
     */
    public boolean submitted(Object input, String property) {
        if (input == null || property == null) {
            return false;
        }
        // 严格依赖绑定前记录的出现集合，绝不根据属性当前值是否为 null 反推。
        Set<String> submittedProperties = RequestUtil.getSubmittedProperties(input);
        return submittedProperties != null && submittedProperties.contains(property);
    }

    /**
     * 以数据库最新原值为基准创建独立副本，仅将本次合法且实际提交的受控属性覆写到副本上，
     * 并使用更新校验组对每个实际提交属性逐项执行 Bean Validation 校验。
     *
     * <p>执行流程：步骤一 -> 校验原对象与输入对象非空、同类型且已登记为 UPDATE 类型 ->
     * 步骤二 -> 构造原对象的独立副本（含集合浅拷贝），确保原对象不被修改 ->
     * 步骤三 -> 遍历本次合法已提交的受控属性，复核写权限并覆写到副本，逐项以 Update 校验组校验 ->
     * 步骤四 -> 任一校验失败时记录错误日志并抛出 30001 参数错误异常，全部通过则返回合并副本。</p>
     *
     * @param original 由最新持久化记录组装的原值同类型对象，调用前后保持不变
     * @param input    经过请求过滤与反序列化的本次提交输入对象
     * @param <T>      已登记的更新输入类型
     * @return 合并后的新对象副本，仅供业务层执行关联校验与差异更新
     */
    @SuppressWarnings("unchecked")
    public <T> T merge(T original, T input) {
        if (original == null || input == null) {
            IllegalArgumentException exception = new IllegalArgumentException("原值对象与输入对象均不能为空");
            log.error("字段权限 - 合并原值参数缺失, inputClass: {}", input == null ? "null" : input.getClass().getName(), exception);
            throw exception;
        }
        if (original.getClass() != input.getClass()) {
            IllegalArgumentException exception = new IllegalArgumentException("原值对象与输入对象类型必须一致");
            log.error("字段权限 - 合并原值类型不匹配, inputClass: {}", input.getClass().getName(), exception);
            throw exception;
        }
        // 仅允许对已登记的 UPDATE 输入类型执行原值合并，防止误用于普通对象。
        TypeMetadata metadata = typeMetadataMap.get(input.getClass());
        if (metadata == null || metadata.purpose() != FieldResource.Purpose.UPDATE) {
            IllegalStateException exception = new IllegalStateException("类型未登记为编辑输入：" + input.getClass().getName());
            log.error("字段权限 - 合并未登记更新类型, type: {}", input.getClass().getName(), exception);
            throw exception;
        }

        // 基于原值构造独立副本，避免后续覆写或集合变更污染调用方持有的原值对象。
        Class<T> targetClass = (Class<T>) original.getClass();
        T merged = copyObject(original, targetClass, metadata.properties());

        // 读取本次输入对象在绑定阶段记录的合法提交属性集合；无提交项直接返回原值副本。
        Set<String> submittedProperties = RequestUtil.getSubmittedProperties(input);
        if (submittedProperties == null || submittedProperties.isEmpty()) {
            return merged;
        }

        // 获取项目 Bean Validation 校验器，用于对每个有效输入属性按 Update 组逐项校验。
        Validator activeValidator = resolveValidator();
        // 收集本次所有校验失败提示消息，保持字段声明顺序与去重语义。
        List<String> errorMessages = new ArrayList<>();
        // 记录触发校验失败的属性名，用于安全日志定位而不输出字段值。
        List<String> failedProperties = new ArrayList<>();

        for (PropertyBinding binding : metadata.properties()) {
            // 仅处理本次实际出现且属于受控业务字段的属性，定位普通字段沿用原值。
            if (binding.isPlain() || !submittedProperties.contains(binding.fieldName())) {
                continue;
            }
            // 合并前再次复核当前请求对该字段的修改权，确保权限源异常或无权输入不被写入。
            if (!canEdit(binding.resourceCode(), binding.fieldCode())) {
                // 绑定后下游接口若进一步收窄字段，开放应用不得继续提交其余字段并返回成功。
                if (RequestUtil.getOpenAccount() != null) requireEdit(binding.resourceCode(), binding.fieldCode());
                continue;
            }
            // 从输入对象读取该已提交属性的新值（false、0、null、空列表均按实际提交值覆盖）。
            Object submittedValue = copyValueIfCollection(readFieldValue(binding.field(), input));
            writeFieldValue(binding.field(), merged, submittedValue);
            // 按更新校验组逐项校验本次覆盖的单个属性，不触碰未提交属性的约束。
            Set<ConstraintViolation<T>> violations = activeValidator.validateProperty(merged, binding.fieldName(), Update.class);
            if (!violations.isEmpty()) {
                failedProperties.add(binding.fieldName());
                for (ConstraintViolation<T> violation : violations) {
                    String message = violation.getMessage();
                    if (message != null && !message.isBlank()) {
                        errorMessages.add(message);
                    }
                }
            }
        }

        if (!errorMessages.isEmpty()) {
            // 拼接全部校验提示消息（不回显字段值），并以统一 PARAM_ERROR 30001 拒绝整次更新。
            String combinedMessage = String.join(VALIDATION_MESSAGE_SEPARATOR, errorMessages);
            BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, combinedMessage);
            log.error("字段权限 - 合并后属性校验失败, failedProperties: {}", String.join(",", failedProperties), exception);
            throw exception;
        }
        return merged;
    }

    /**
     * 针对已登记的导出模型类型执行会话复核、可见列裁剪与空数据校验，返回过滤后的表头和行数据。
     *
     * <p>执行流程：步骤一 -> 检查导出表头类型是否已登记，未登记直接返回 null 保持原导出行为 ->
     * 步骤二 -> 调用 RequestUtil.verifyCurrentSession 复核当前会话 ->
     * 步骤三 -> 按当前请求查看权筛选可见列，零可见列抛出 30005 无权异常 ->
     * 步骤四 -> 数据为空时抛出 30002 业务异常 ->
     * 步骤五 -> 仅提取可见列对应的表头和单元格值并封装返回。</p>
     *
     * @param headType 导出表头模型类型
     * @param data     待导出的业务数据集合
     * @return 已登记类型的过滤后导出数据；未登记类型返回 {@code null}
     */
    public FilteredExport prepareExport(Class<?> headType, Collection<?> data) {
        if (headType == null) {
            return null;
        }
        // 未在注册表中登记的导出模型不受字段权限影响，交回原有导出逻辑处理。
        TypeMetadata metadata = typeMetadataMap.get(headType);
        if (metadata == null) {
            return null;
        }
        // 受控导出在设置下载响应头与写流前必须先复核当前会话有效性。
        RequestUtil.verifyCurrentSession();

        // 按当前请求查看权限筛选可见导出列，受控列逐项调用 canView（读取异常不放行）。
        List<ExportColumn> visibleColumns = new ArrayList<>();
        for (ExportColumn column : metadata.exportColumns()) {
            PropertyBinding binding = column.binding();
            if (binding.isPlain() || canView(binding.resourceCode(), binding.fieldCode())) {
                visibleColumns.add(column);
            }
        }
        // 统一执行可见列非空、数据非空校验及表头行数据提取。
        return buildFilteredExport(headType, visibleColumns, data);
    }

    /**
     * 针对已登记的导出模型类型，按请求给定的有序业务列键执行会话复核、未知或重复列拦截、
     * 可见列裁剪与空数据校验，按请求列顺序返回过滤后的表头和行数据。
     *
     * <p>执行流程：步骤一 -> 检查导出表头类型是否已登记，未登记直接返回 null ->
     * 步骤二 -> 若未指定列键集合则委托默认列序导出 ->
     * 步骤三 -> 调用 RequestUtil.verifyCurrentSession 复核当前会话 ->
     * 步骤四 -> 逐个校验列键非空、存在于已登记导出模型且不重复，并按当前请求查看权筛选可见列 ->
     * 步骤五 -> 校验可见列与数据均非空后，严格按请求列顺序提取表头与单元格值返回。</p>
     *
     * @param headType   导出表头模型类型
     * @param data       待导出的业务数据集合
     * @param columnKeys 请求指定的有序导出列属性键列表；传 {@code null} 时沿用模型默认列序
     * @return 已登记类型的过滤后导出数据；未登记类型返回 {@code null}
     */
    public FilteredExport prepareExport(Class<?> headType, Collection<?> data, List<String> columnKeys) {
        if (headType == null) {
            return null;
        }
        // 未在注册表中登记的导出模型不受字段权限影响，返回 null 交由调用方决策。
        TypeMetadata metadata = typeMetadataMap.get(headType);
        if (metadata == null) {
            return null;
        }
        // 未指定动态列集合时复用默认有序导出列逻辑。
        if (columnKeys == null) {
            return prepareExport(headType, data);
        }
        // 动态列受控导出在设置下载头与写流前必须先复核当前会话有效性。
        RequestUtil.verifyCurrentSession();

        // 构建当前导出模型的属性名与 JSON 主名到导出列的只读索引，供逐列精确匹配。
        Map<String, ExportColumn> columnByKey = new LinkedHashMap<>(metadata.exportColumns().size() * 2);
        for (ExportColumn column : metadata.exportColumns()) {
            PropertyBinding binding = column.binding();
            columnByKey.put(binding.fieldName(), column);
            columnByKey.putIfAbsent(binding.primaryJsonName(), column);
        }

        // 记录已出现的模型属性名，防止同一列通过原名或 JSON 主名重复提交。
        Set<String> seenProperties = new HashSet<>(columnKeys.size());
        // 按请求列顺序收集通过当前查看权限校验的导出列。
        List<ExportColumn> visibleColumns = new ArrayList<>(columnKeys.size());
        for (String columnKey : columnKeys) {
            // 拒绝空白列键与未在导出模型登记的未知列键。
            ExportColumn column = columnKey == null || columnKey.isBlank() ? null : columnByKey.get(columnKey);
            if (column == null) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "存在无效的导出列：" + columnKey);
                log.error("字段权限 - 动态导出包含未知列, headType: {}", headType.getName(), exception);
                throw exception;
            }
            PropertyBinding binding = column.binding();
            // 拒绝同一导出列在列序参数中重复出现。
            if (!seenProperties.add(binding.fieldName())) {
                BusinessException exception = new BusinessException(UserErrorCode.PARAM_ERROR, "导出列不能重复：" + columnKey);
                log.error("字段权限 - 动态导出包含重复列, headType: {}", headType.getName(), exception);
                throw exception;
            }
            // 受控列逐项调用 canView 裁剪无查看权的列，保留客户端请求的相对列顺序。
            if (binding.isPlain() || canView(binding.resourceCode(), binding.fieldCode())) {
                visibleColumns.add(column);
            }
        }
        // 按最终可见列顺序构造导出表头与行数据，零可见列或空数据均中止导出。
        return buildFilteredExport(headType, visibleColumns, data);
    }

    /**
     * 基于已筛选的有序可见导出列构造表头和行单元格集合，并拦截零可见列与空数据场景。
     *
     * <p>执行流程：步骤一 -> 校验可见列非空，为空抛出 30005 无权异常 ->
     * 步骤二 -> 校验导出数据非空，为空抛出 30002 无数据异常 ->
     * 步骤三 -> 按可见列顺序组装表头列表与逐行单元格列表并返回。</p>
     *
     * @param headType       导出表头模型类型，仅用于错误日志定位
     * @param visibleColumns 已按权限裁剪并排序的可见导出列
     * @param data           待导出业务数据集合
     * @return 过滤后的导出表头与行数据载体
     */
    private FilteredExport buildFilteredExport(Class<?> headType, List<ExportColumn> visibleColumns, Collection<?> data) {
        if (visibleColumns.isEmpty()) {
            // 零可见列时直接拒绝导出，不设置下载头也不写文件流。
            BusinessException exception = new BusinessException(UserErrorCode.NO_PERMISSION, "当前账号没有可导出的字段权限");
            log.error("字段权限 - 受控导出无可见列, headType: {}", headType.getName(), exception);
            throw exception;
        }
        if (data == null || data.isEmpty()) {
            // 空数据沿用业务异常中断导出，不向响应输出空工作簿文件。
            BusinessException exception = new BusinessException(UserErrorCode.DATA_NOT_EXIST, "暂无可导出的数据");
            log.error("字段权限 - 受控导出无数据, headType: {}", headType.getName(), exception);
            throw exception;
        }

        // 组装仅包含可见列的表头定义列表。
        List<List<String>> heads = new ArrayList<>(visibleColumns.size());
        for (ExportColumn column : visibleColumns) {
            heads.add(column.headTitles());
        }
        // 仅读取可见列字段值构造导出行，确保不可见字段的值不会流入 FastExcel。
        List<List<Object>> rows = new ArrayList<>(data.size());
        for (Object item : data) {
            List<Object> row = new ArrayList<>(visibleColumns.size());
            for (ExportColumn column : visibleColumns) {
                row.add(item == null ? null : readFieldValue(column.binding().field(), item));
            }
            rows.add(row);
        }
        return new FilteredExport(heads, rows);
    }

    /**
     * 创建绑定当前字段权限注册表实例的 Jackson 过滤模块，便于单测与非容器场景显式装配。
     *
     * <p>执行流程：步骤一 -> 委托静态工厂方法并固定返回本注册表实例。</p>
     *
     * @return 绑定本实例的 Jackson 模块
     */
    public Module jacksonModule() {
        return jacksonModule(() -> this);
    }

    /**
     * 创建与主 Jackson ObjectMapper 集成的字段权限过滤模块。
     *
     * <p>执行流程：步骤一 -> 构造 SimpleModule 并安装 BeanSerializerModifier ->
     * 步骤二 -> 对已登记或标注 @FieldResource 的类型包装属性写出器，未登记普通类型原样保留。</p>
     *
     * @param accessSupplier 获取当前生效字段注册表的延迟提供器
     * @return 可直接注册到主 ObjectMapper 的 Jackson 模块
     */
    public static Module jacksonModule(Supplier<FieldAccess> accessSupplier) {
        SimpleModule module = new SimpleModule("FieldAccessModule");
        // 注册序列化修改器，在首次构建 BeanSerializer 时为受控属性安装无状态权限过滤写出器。
        module.setSerializerModifier(new BeanSerializerModifier() {
            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config,
                                                             BeanDescription beanDesc,
                                                             List<BeanPropertyWriter> beanProperties) {
                Class<?> beanClass = beanDesc.getBeanClass();
                FieldAccess active = accessSupplier.get();
                // 已在当前注册表登记的类型仅对受控属性安装精准包装，PLAIN 属性零开销透传。
                if (active != null && active.isRegistered(beanClass)) {
                    TypeMetadata metadata = active.metadata(beanClass);
                    List<BeanPropertyWriter> wrapped = new ArrayList<>(beanProperties.size());
                    for (BeanPropertyWriter writer : beanProperties) {
                        PropertyBinding binding = metadata.findByJsonKey(writer.getName());
                        if (binding != null && !binding.isPlain()) {
                            wrapped.add(new StaticFieldPropertyWriter(writer, accessSupplier, active,
                                    binding.resourceCode(), binding.fieldCode()));
                        } else {
                            wrapped.add(writer);
                        }
                    }
                    return wrapped;
                }
                // 无参构造器尚未绑定实例时，对标注 @FieldResource 的类型安装延迟查表包装以支持后续激活。
                if (beanClass.isAnnotationPresent(FieldResource.class)) {
                    List<BeanPropertyWriter> wrapped = new ArrayList<>(beanProperties.size());
                    for (BeanPropertyWriter writer : beanProperties) {
                        wrapped.add(new DynamicFieldPropertyWriter(writer, accessSupplier, beanClass));
                    }
                    return wrapped;
                }
                return beanProperties;
            }
        });
        return module;
    }

    /**
     * 按类型读取内部只读元数据，供同包请求建议类使用。
     *
     * <p>执行流程：步骤一 -> 直接从类型元数据映射表查找并返回。</p>
     *
     * @param type 目标 Java 类型
     * @return 类型元数据；未登记时返回 {@code null}
     */
    TypeMetadata metadata(Class<?> type) {
        return type == null ? null : typeMetadataMap.get(type);
    }

    /**
     * 查找指定输入类型所属资源下已识别的受控业务字段规范标识，用于识别本操作不允许填写的只读或派生输出字段。
     *
     * <p>执行流程：步骤一 -> 元数据或键名为空时返回 null ->
     * 步骤二 -> 依次在当前类型所属资源的受控 JSON 键映射中查找（不跨越其他资源、不含 PLAIN 键） ->
     * 步骤三 -> 命中时返回带资源前缀的规范化字段标识，未命中返回 null。</p>
     *
     * @param metadata 当前请求体对应的类型元数据
     * @param jsonKey  原始 JSON 顶层键名
     * @return 规范化业务字段标识（{@code resourceCode.fieldCode}）；非本资源已识别受控字段时返回 {@code null}
     */
    String findRecognizedControlledField(TypeMetadata metadata, String jsonKey) {
        if (metadata == null || jsonKey == null) {
            return null;
        }
        for (String resourceCode : metadata.resourceCodes()) {
            Map<String, String> keyMap = resourceRecognizedJsonKeys.get(resourceCode);
            if (keyMap != null) {
                String fieldCode = keyMap.get(jsonKey);
                if (fieldCode != null) {
                    return resourceCode + "." + fieldCode;
                }
            }
        }
        return null;
    }

    /**
     * 解析当前用于合并属性校验的 Bean Validation 校验器。
     *
     * <p>执行流程：步骤一 -> 已注入容器校验器时直接返回 ->
     * 步骤二 -> 否则通过双重检查惰性初始化默认校验器并返回。</p>
     *
     * @return 可用的 Bean Validation 校验器
     */
    private Validator resolveValidator() {
        Validator configured = this.validator;
        if (configured != null) {
            return configured;
        }
        Validator fallback = defaultValidator;
        if (fallback == null) {
            synchronized (FieldAccess.class) {
                fallback = defaultValidator;
                if (fallback == null) {
                    // 使用标准 Jakarta Validation 默认工厂创建线程安全校验器供单测与脱离容器场景复用。
                    fallback = Validation.buildDefaultValidatorFactory().getValidator();
                    defaultValidator = fallback;
                }
            }
        }
        return fallback;
    }

    /**
     * 沿父类链自顶向下收集指定类型的全部非静态、非合成实例字段，并拦截子类同名字段遮蔽冲突。
     *
     * <p>执行流程：步骤一 -> 收集从当前类到 Object 之前的完整继承链 ->
     * 步骤二 -> 按父类到子类顺序遍历每个类的声明字段，忽略 static 与 synthetic 字段 ->
     * 步骤三 -> 检测同名字段遮蔽冲突并开启反射可读权限。</p>
     *
     * @param type 待扫描的目标类型
     * @return 按父类优先、声明顺序排列的实例字段列表
     */
    private static List<Field> collectInstanceFields(Class<?> type) {
        // 收集从基类到子类的完整类继承链，保证属性顺序稳定且父类属性先行校验。
        List<Class<?>> hierarchy = new ArrayList<>();
        Class<?> current = type;
        while (current != null && current != Object.class) {
            hierarchy.add(current);
            current = current.getSuperclass();
        }
        Collections.reverse(hierarchy);

        // 记录已出现的字段名以捕获子类遮蔽父类同名字段的隐蔽冲突。
        Map<String, Field> seen = new LinkedHashMap<>();
        for (Class<?> layer : hierarchy) {
            for (Field field : layer.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || field.isSynthetic()) {
                    continue;
                }
                if (seen.putIfAbsent(field.getName(), field) != null) {
                    throw new IllegalStateException("继承链存在同名属性冲突：" + type.getName() + "#" + field.getName());
                }
                // 启动阶段一次性打开字段访问，避免运行期合并和导出反复设置访问标记。
                field.trySetAccessible();
            }
        }
        return new ArrayList<>(seen.values());
    }

    /**
     * 校验单个接入类型的全部属性分类、别名唯一性、未知字段、只读字段写入口并组装只读元数据。
     *
     * <p>执行流程：步骤一 -> 校验类级 plain 声明均指向真实字段且无重复 ->
     * 步骤二 -> 逐字段验证分类完整性、字段映射存在性、写入口可编辑约束及 JSON 主名/别名唯一性 ->
     * 步骤三 -> 收集新增必填字段与 FastExcel 导出列顺序并封装不可变 TypeMetadata。</p>
     *
     * @param type        已接入类型
     * @param fields      该类型沿继承链展开的全部实例字段
     * @param definitions 第一遍收集的全部字段定义映射
     * @return 校验通过的类型只读元数据
     */
    private static TypeMetadata buildTypeMetadata(Class<?> type, List<Field> fields, Map<FieldKey, Definition> definitions) {
        FieldResource resourceAnnotation = type.getAnnotation(FieldResource.class);
        FieldResource.Purpose purpose = resourceAnnotation.purpose();

        // 校验类级 plain 属性名声明的合法性、唯一性及存在性。
        Set<String> fieldNameSet = new HashSet<>();
        for (Field field : fields) {
            fieldNameSet.add(field.getName());
        }
        Set<String> declaredPlains = new LinkedHashSet<>();
        for (String plainName : resourceAnnotation.plain()) {
            if (plainName == null || plainName.isBlank() || !plainName.equals(plainName.trim())) {
                throw new IllegalStateException("@FieldResource.plain 包含非法属性名：" + type.getName());
            }
            if (!declaredPlains.add(plainName)) {
                throw new IllegalStateException("@FieldResource.plain 包含重复属性名：" + type.getName() + "#" + plainName);
            }
            if (!fieldNameSet.contains(plainName)) {
                throw new IllegalStateException("@FieldResource.plain 引用了不存在的属性：" + type.getName() + "#" + plainName);
            }
        }

        // 记录类型所属业务资源集合，优先纳入类级默认 resourceCode 并在扫描受控属性时补全属性级覆盖资源。
        Set<String> resourceCodes = new LinkedHashSet<>();
        if (!resourceAnnotation.value().isEmpty()) {
            resourceCodes.add(resourceAnnotation.value());
        }
        // 记录类型内每个属性绑定、JSON 键到属性的映射、新增必填受控字段及导出列定义。
        List<PropertyBinding> bindings = new ArrayList<>(fields.size());
        Map<String, PropertyBinding> jsonKeyMap = new LinkedHashMap<>();
        List<PropertyBinding> requiredCreateBindings = new ArrayList<>();
        List<OrderedExportColumn> rawExportColumns = new ArrayList<>();
        // 检查类上是否标注仅导出 @ExcelProperty 字段的开关。
        boolean ignoreUnannotatedExcel = type.isAnnotationPresent(ExcelIgnoreUnannotated.class);

        int declarationIndex = 0;
        for (Field field : fields) {
            FieldProperty propertyAnnotation = field.getAnnotation(FieldProperty.class);
            boolean listedAsPlain = declaredPlains.contains(field.getName());
            if (listedAsPlain && propertyAnnotation != null) {
                throw new IllegalStateException("属性同时声明了 plain 与 @FieldProperty：" + type.getName() + "#" + field.getName());
            }
            if (!listedAsPlain && propertyAnnotation == null) {
                throw new IllegalStateException("受控类型存在未分类属性：" + type.getName() + "#" + field.getName());
            }

            // 识别该属性在 Jackson 中的主键名与全部 @JsonAlias 别名。
            String primaryJsonName = resolvePrimaryJsonName(field);
            Set<String> allJsonKeys = resolveAllJsonKeys(type, field, primaryJsonName);

            PropertyBinding binding;
            if (listedAsPlain || propertyAnnotation.kind() == FieldProperty.Kind.PLAIN) {
                if (propertyAnnotation != null) {
                    validatePlainAnnotation(type, field, propertyAnnotation);
                }
                binding = new PropertyBinding(field, field.getName(), primaryJsonName, true, null, null, null, false);
            } else {
                if (propertyAnnotation.kind() == FieldProperty.Kind.MAP) {
                    if (!propertyAnnotation.name().isEmpty() || propertyAnnotation.editable()) {
                        throw new IllegalStateException("MAP 映射属性不得重复声明 name 或 editable："
                                + type.getName() + "#" + field.getName());
                    }
                }
                if (propertyAnnotation.requiredOnCreate() && purpose != FieldResource.Purpose.CREATE) {
                    throw new IllegalStateException("仅 CREATE 类型允许声明 requiredOnCreate："
                            + type.getName() + "#" + field.getName());
                }
                String resourceCode = resolveResourceCode(propertyAnnotation, resourceAnnotation, type, field);
                String fieldCode = resolveFieldCode(propertyAnnotation, field);
                validateCode(resourceCode, "resourceCode", type.getName() + "#" + field.getName());
                validateCode(fieldCode, "fieldCode", type.getName() + "#" + field.getName());

                // 映射到未在目录中定义的业务字段标识时拒绝启动。
                Definition definition = definitions.get(new FieldKey(resourceCode, fieldCode));
                if (definition == null) {
                    throw new IllegalStateException("属性映射到未知业务字段：" + type.getName() + "#" + field.getName()
                            + " -> " + resourceCode + "." + fieldCode);
                }
                // 禁止为业务声明只读的字段开放 CREATE 或 UPDATE 写入口。
                if ((purpose == FieldResource.Purpose.CREATE || purpose == FieldResource.Purpose.UPDATE)
                        && !definition.editable()) {
                    throw new IllegalStateException("禁止为只读业务字段声明写入口：" + type.getName() + "#" + field.getName()
                            + " -> " + resourceCode + "." + fieldCode);
                }
                binding = new PropertyBinding(field, field.getName(), primaryJsonName, false,
                        resourceCode, fieldCode, definition.fieldName(), propertyAnnotation.requiredOnCreate());
                resourceCodes.add(resourceCode);
                if (propertyAnnotation.requiredOnCreate()) {
                    requiredCreateBindings.add(binding);
                }
            }

            // 将主键名及所有别名登记到同一 JSON 键索引，检测跨属性键名/别名冲突。
            for (String jsonKey : allJsonKeys) {
                PropertyBinding existing = jsonKeyMap.putIfAbsent(jsonKey, binding);
                if (existing != null) {
                    throw new IllegalStateException("类型存在冲突的 JSON 属性名或别名："
                            + type.getName() + " key=" + jsonKey);
                }
            }
            bindings.add(binding);

            // 按 FastExcel 规则提取当前字段是否作为导出列及其表头与顺序。
            if (!field.isAnnotationPresent(ExcelIgnore.class)) {
                ExcelProperty excelProperty = field.getAnnotation(ExcelProperty.class);
                if (!ignoreUnannotatedExcel || excelProperty != null) {
                    List<String> titles = resolveExcelTitles(excelProperty, field.getName());
                    int excelIndex = excelProperty != null && excelProperty.index() >= 0
                            ? excelProperty.index() : Integer.MAX_VALUE;
                    int excelOrder = excelProperty != null ? excelProperty.order() : Integer.MAX_VALUE;
                    rawExportColumns.add(new OrderedExportColumn(excelIndex, excelOrder, declarationIndex,
                            new ExportColumn(binding, titles)));
                }
            }
            declarationIndex++;
        }

        // 按 FastExcel index、order 与字段声明顺序冻结导出列顺序。
        rawExportColumns.sort(Comparator.comparingInt(OrderedExportColumn::index)
                .thenComparingInt(OrderedExportColumn::order)
                .thenComparingInt(OrderedExportColumn::declarationIndex));
        List<ExportColumn> exportColumns = new ArrayList<>(rawExportColumns.size());
        for (OrderedExportColumn ordered : rawExportColumns) {
            exportColumns.add(ordered.column());
        }

        return new TypeMetadata(
                type,
                purpose,
                Collections.unmodifiableSet(resourceCodes),
                Collections.unmodifiableList(bindings),
                Collections.unmodifiableMap(jsonKeyMap),
                Collections.unmodifiableList(requiredCreateBindings),
                Collections.unmodifiableList(exportColumns)
        );
    }

    /**
     * 校验普通属性注解未混入受控字段专属元数据。
     *
     * <p>执行流程：步骤一 -> 若 PLAIN 注解额外设置了 value、resource、name、editable 或 requiredOnCreate 则抛出状态异常。</p>
     *
     * @param type               所属类型
     * @param field              目标字段
     * @param propertyAnnotation 属性注解
     */
    private static void validatePlainAnnotation(Class<?> type, Field field, FieldProperty propertyAnnotation) {
        if (!propertyAnnotation.value().isEmpty()
                || !propertyAnnotation.resource().isEmpty()
                || !propertyAnnotation.name().isEmpty()
                || propertyAnnotation.editable()
                || propertyAnnotation.requiredOnCreate()) {
            throw new IllegalStateException("PLAIN 普通属性不得声明受控字段元数据：" + type.getName() + "#" + field.getName());
        }
    }

    /**
     * 解析属性归属的资源标识（属性级覆盖优先于类级默认）。
     *
     * <p>执行流程：步骤一 -> 属性注解指定了 resource 则取之，否则取类级 @FieldResource.value() ->
     * 步骤二 -> 仍为空时抛出启动校验异常。</p>
     *
     * @param propertyAnnotation 属性注解
     * @param resourceAnnotation 类级注解
     * @param type               所属类型
     * @param field              目标字段
     * @return 解析后的非空资源标识
     */
    private static String resolveResourceCode(FieldProperty propertyAnnotation, FieldResource resourceAnnotation,
                                              Class<?> type, Field field) {
        String code = propertyAnnotation.resource().isEmpty()
                ? resourceAnnotation.value()
                : propertyAnnotation.resource();
        if (code.isEmpty()) {
            throw new IllegalStateException("受控属性缺少 resourceCode：" + type.getName() + "#" + field.getName());
        }
        return code;
    }

    /**
     * 解析属性对应的业务字段标识（显式声明优先，否则沿用 Java 属性名）。
     *
     * <p>执行流程：步骤一 -> 注解 value 非空时返回 value，否则返回字段名。</p>
     *
     * @param propertyAnnotation 属性注解
     * @param field              目标字段
     * @return 业务字段标识
     */
    private static String resolveFieldCode(FieldProperty propertyAnnotation, Field field) {
        return propertyAnnotation.value().isEmpty() ? field.getName() : propertyAnnotation.value();
    }

    /**
     * 校验资源或字段标识长度与空白规范（1～64 字符且不含首尾空白）。
     *
     * <p>执行流程：步骤一 -> 校验非空、无首尾空白且长度不超过 64 -> 不合法时抛出状态异常。</p>
     *
     * @param code    待校验标识
     * @param label   标识类别名称
     * @param context 报错定位上下文
     */
    private static void validateCode(String code, String label, String context) {
        if (code == null || code.isBlank() || !code.equals(code.trim()) || code.length() > MAX_CODE_LENGTH) {
            throw new IllegalStateException("非法字段权限标识 " + label + "（须 1~64 字符且无首尾空白）：" + context);
        }
    }

    /**
     * 解析字段在 Jackson 中的主属性名称。
     *
     * <p>执行流程：步骤一 -> 读取字段上的 @JsonProperty ->
     * 步骤二 -> 若声明了非空且非默认占位的名称则采用之，否则返回 Java 字段名。</p>
     *
     * @param field 目标字段
     * @return Jackson 主属性名
     */
    private static String resolvePrimaryJsonName(Field field) {
        JsonProperty jsonProperty = field.getAnnotation(JsonProperty.class);
        if (jsonProperty != null
                && !jsonProperty.value().isEmpty()
                && !JsonProperty.USE_DEFAULT_NAME.equals(jsonProperty.value())) {
            return jsonProperty.value();
        }
        return field.getName();
    }

    /**
     * 收集单个字段在 Jackson 中的主名称及全部 @JsonAlias 别名并检查内部冲突。
     *
     * <p>执行流程：步骤一 -> 校验并登记主名称 ->
     * 步骤二 -> 若存在 @JsonAlias 则逐个校验别名非空且无重复后加入集合返回。</p>
     *
     * @param type            所属类型
     * @param field           目标字段
     * @param primaryJsonName 已解析的主 JSON 名称
     * @return 该字段所有可接受的 JSON 键集合
     */
    private static Set<String> resolveAllJsonKeys(Class<?> type, Field field, String primaryJsonName) {
        if (primaryJsonName.isBlank()) {
            throw new IllegalStateException("属性 JSON 主名称不能为空白：" + type.getName() + "#" + field.getName());
        }
        Set<String> keys = new LinkedHashSet<>();
        keys.add(primaryJsonName);
        JsonAlias jsonAlias = field.getAnnotation(JsonAlias.class);
        if (jsonAlias != null) {
            for (String alias : jsonAlias.value()) {
                if (alias == null || alias.isBlank()) {
                    throw new IllegalStateException("属性 @JsonAlias 包含空白别名：" + type.getName() + "#" + field.getName());
                }
                if (!keys.add(alias)) {
                    throw new IllegalStateException("属性存在重复的 JSON 名称或别名："
                            + type.getName() + "#" + field.getName() + " alias=" + alias);
                }
            }
        }
        return keys;
    }

    /**
     * 解析导出列对应的 FastExcel 表头标题列表。
     *
     * <p>执行流程：步骤一 -> 若未标注 @ExcelProperty 或注解值仅为单个空串则回退字段名 ->
     * 步骤二 -> 否则按注解数组原样返回单级或多级表头列表。</p>
     *
     * @param excelProperty 字段上的 FastExcel 注解，可为空
     * @param fallbackName  缺省表头名称
     * @return 不可变表头标题列表
     */
    private static List<String> resolveExcelTitles(ExcelProperty excelProperty, String fallbackName) {
        if (excelProperty == null || excelProperty.value().length == 0
                || (excelProperty.value().length == 1 && excelProperty.value()[0].isEmpty())) {
            return List.of(fallbackName);
        }
        return List.copyOf(Arrays.asList(excelProperty.value()));
    }

    /**
     * 创建指定对象的独立浅拷贝副本，并对常见集合/映射属性做独立容器复制。
     *
     * <p>执行流程：步骤一 -> 通过无参构造器实例化同类型目标对象 ->
     * 步骤二 -> 遍历全部实例属性并复制属性值到新实例后返回。</p>
     *
     * @param source     原值对象
     * @param type       目标类型
     * @param properties 类型全部属性绑定
     * @param <T>        对象泛型
     * @return 独立新对象副本
     */
    private static <T> T copyObject(T source, Class<T> type, List<PropertyBinding> properties) {
        try {
            // 调用目标类型的无参构造器创建干净副本。
            var constructor = type.getDeclaredConstructor();
            constructor.trySetAccessible();
            T copy = constructor.newInstance();
            for (PropertyBinding binding : properties) {
                Object value = readFieldValue(binding.field(), source);
                writeFieldValue(binding.field(), copy, copyValueIfCollection(value));
            }
            return copy;
        } catch (ReflectiveOperationException failure) {
            IllegalStateException exception = new IllegalStateException("无法复制原值对象：" + type.getName(), failure);
            log.error("字段权限 - 原值对象复制失败, type: {}", type.getName(), exception);
            throw exception;
        }
    }

    /**
     * 对常见可变集合与映射执行浅层容器复制，隔离合并副本与原对象之间的集合修改副作用。
     *
     * <p>执行流程：步骤一 -> 若值为 List、Set 或 Map 则构造新容器副本，否则原样返回。</p>
     *
     * @param value 待复制的属性值
     * @return 隔离后的属性值
     */
    private static Object copyValueIfCollection(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (value instanceof Set<?> set) {
            return new LinkedHashSet<>(set);
        }
        if (value instanceof Map<?, ?> map) {
            return new LinkedHashMap<>(map);
        }
        return value;
    }

    /**
     * 反射读取指定对象上的字段值。
     *
     * <p>执行流程：步骤一 -> 读取字段值 -> 失败时记录错误并抛出状态异常。</p>
     *
     * @param field  已开启访问的字段对象
     * @param target 目标实例
     * @return 字段当前值
     */
    private static Object readFieldValue(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException failure) {
            IllegalStateException exception = new IllegalStateException("读取属性失败：" + field.getName(), failure);
            log.error("字段权限 - 反射读取属性失败, property: {}", field.getName(), exception);
            throw exception;
        }
    }

    /**
     * 反射写入指定对象上的字段值。
     *
     * <p>执行流程：步骤一 -> 写入字段值 -> 失败时记录错误并抛出状态异常。</p>
     *
     * @param field  已开启访问的字段对象
     * @param target 目标实例
     * @param value  待写入值
     */
    private static void writeFieldValue(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException failure) {
            IllegalStateException exception = new IllegalStateException("写入属性失败：" + field.getName(), failure);
            log.error("字段权限 - 反射写入属性失败, property: {}", field.getName(), exception);
            throw exception;
        }
    }

    /**
     * 资源标识与字段标识组合键，用作只读定义表的唯一哈希键。
     */
    private record FieldKey(String resourceCode, String fieldCode) {
    }

    /**
     * 携带排序号与注册序号的临时字段定义包装，仅用于启动期排序目录。
     */
    private record OrderedDefinition(int order, int sequence, Definition definition) {
    }

    /**
     * 携带排序元数据的临时导出列包装，仅用于启动期冻结列顺序。
     */
    private record OrderedExportColumn(int index, int order, int declarationIndex, ExportColumn column) {
    }

    /**
     * 单个导出列的字段绑定与 FastExcel 表头标题列表。
     */
    private record ExportColumn(PropertyBinding binding, List<String> headTitles) {
    }

    /**
     * 单个 Java 实例字段与字段权限系统及 JSON 键之间的不可变绑定元数据。
     */
    record PropertyBinding(
            Field field,
            String fieldName,
            String primaryJsonName,
            boolean isPlain,
            String resourceCode,
            String fieldCode,
            String fieldDisplayName,
            boolean requiredOnCreate
    ) {
    }

    /**
     * 单个已接入类型的完整只读元数据快照，供请求过滤、合并校验、JSON 输出与 Excel 导出共用。
     */
    record TypeMetadata(
            Class<?> type,
            FieldResource.Purpose purpose,
            Set<String> resourceCodes,
            List<PropertyBinding> properties,
            Map<String, PropertyBinding> jsonKeyMap,
            List<PropertyBinding> requiredCreateProperties,
            List<ExportColumn> exportColumns
    ) {

        /**
         * 按 JSON 键名或别名查找对应的属性绑定。
         *
         * <p>执行流程：步骤一 -> 从预构建 JSON 键映射表中按精确键名返回绑定。</p>
         *
         * @param jsonKey JSON 键名或别名
         * @return 匹配的属性绑定；未知键返回 {@code null}
         */
        PropertyBinding findByJsonKey(String jsonKey) {
            return jsonKeyMap.get(jsonKey);
        }
    }

    /**
     * 绑定固定受控字段坐标的 Jackson 属性写出器，无查看权时直接跳过整个属性键与值。
     *
     * @author lzl
     * @since 2026/12/21
     */
    private static final class StaticFieldPropertyWriter extends BeanPropertyWriter {

        /** 获取当前生效字段注册表的延迟提供器。 */
        private final Supplier<FieldAccess> accessSupplier;

        /** 构建写出器时捕获的兜底注册表实例，防止子线程未显式激活时跳过权限校验。 */
        private final FieldAccess fallbackAccess;

        /** 该属性对应的业务资源标识。 */
        private final String resourceCode;

        /** 该属性对应的业务字段标识。 */
        private final String fieldCode;

        /**
         * 复制原属性写出器并绑定字段权限过滤元数据。
         *
         * <p>执行流程：步骤一 -> 调用父类复制构造保留原序列化器、脱敏器与空值策略 ->
         * 步骤二 -> 保存注册表提供器、兜底实例与字段标识。</p>
         *
         * @param base           原始 Jackson 属性写出器
         * @param accessSupplier 字段注册表提供器
         * @param fallbackAccess 构造期捕获的兜底字段注册表实例
         * @param resourceCode   业务资源标识
         * @param fieldCode      业务字段标识
         */
        private StaticFieldPropertyWriter(BeanPropertyWriter base, Supplier<FieldAccess> accessSupplier,
                                          FieldAccess fallbackAccess, String resourceCode, String fieldCode) {
            super(base);
            this.accessSupplier = accessSupplier;
            this.fallbackAccess = fallbackAccess;
            this.resourceCode = resourceCode;
            this.fieldCode = fieldCode;
        }

        /**
         * 按当前请求查看权决定是否写出该 JSON 属性键与值。
         *
         * <p>执行流程：步骤一 -> 解析当前生效注册表（线程无绑定时回退构造期实例）并调用 canView 判断查看权 ->
         * 步骤二 -> 无权时直接返回省略该键，有权时委托父类写出以完整保留原空值、脱敏与数字格式规则。</p>
         *
         * @param bean 当前待序列化对象（不被修改）
         * @param gen  Jackson JSON 生成器
         * @param prov Jackson 序列化上下文
         * @throws Exception 写出失败或权限读取异常时向上抛出
         */
        @Override
        public void serializeAsField(Object bean, JsonGenerator gen, SerializerProvider prov) throws Exception {
            // 读取当前请求所属注册表并核验字段查看权；权限读取失败直接上抛不放行。
            FieldAccess current = accessSupplier.get();
            FieldAccess active = current != null ? current : fallbackAccess;
            if (active != null && !active.canView(resourceCode, fieldCode)) {
                return;
            }
            // 具备查看权时委托原写出器执行，保留 @JsonInclude、@DataMasking 与数字字符串格式。
            super.serializeAsField(bean, gen, prov);
        }

        /**
         * 支持 Jackson 展开或重命名属性时保持权限过滤包装不丢失。
         *
         * <p>执行流程：步骤一 -> 调用父类重命名 -> 步骤二 -> 使用新写出器重新包装并返回。</p>
         *
         * @param transformer 属性名转换器
         * @return 仍保留权限过滤的新属性写出器
         */
        @Override
        public BeanPropertyWriter rename(NameTransformer transformer) {
            BeanPropertyWriter renamed = super.rename(transformer);
            return new StaticFieldPropertyWriter(renamed, accessSupplier, fallbackAccess, resourceCode, fieldCode);
        }
    }

    /**
     * 面向延迟激活场景的 Jackson 属性写出器，运行期按生效注册表动态解析当前类属性是否受控。
     *
     * @author lzl
     * @since 2026/12/21
     */
    private static final class DynamicFieldPropertyWriter extends BeanPropertyWriter {

        /** 获取当前生效字段注册表的延迟提供器。 */
        private final Supplier<FieldAccess> accessSupplier;

        /** 该属性所属的受控模型类型。 */
        private final Class<?> beanClass;

        /**
         * 复制原属性写出器并绑定延迟查表所需类型元数据。
         *
         * <p>执行流程：步骤一 -> 调用父类复制构造保留原序列化规则 ->
         * 步骤二 -> 保存注册表提供器与所属类型。</p>
         *
         * @param base           原始 Jackson 属性写出器
         * @param accessSupplier 字段注册表提供器
         * @param beanClass      所属受控模型类型
         */
        private DynamicFieldPropertyWriter(BeanPropertyWriter base, Supplier<FieldAccess> accessSupplier,
                                           Class<?> beanClass) {
            super(base);
            this.accessSupplier = accessSupplier;
            this.beanClass = beanClass;
        }

        /**
         * 运行期按生效注册表检查当前属性是否受控及当前请求是否具备查看权。
         *
         * <p>执行流程：步骤一 -> 获取当前注册表并查找所属类型与 JSON 属性绑定 ->
         * 步骤二 -> 若为受控属性且无查看权则直接返回省略该键，否则委托父类写出。</p>
         *
         * @param bean 当前待序列化对象
         * @param gen  Jackson JSON 生成器
         * @param prov Jackson 序列化上下文
         * @throws Exception 写出失败或权限读取异常时向上抛出
         */
        @Override
        public void serializeAsField(Object bean, JsonGenerator gen, SerializerProvider prov) throws Exception {
            FieldAccess active = accessSupplier.get();
            if (active != null) {
                TypeMetadata metadata = active.metadata(beanClass);
                if (metadata != null) {
                    PropertyBinding binding = metadata.findByJsonKey(getName());
                    if (binding != null && !binding.isPlain()
                            && !active.canView(binding.resourceCode(), binding.fieldCode())) {
                        return;
                    }
                }
            }
            super.serializeAsField(bean, gen, prov);
        }

        /**
         * 在 Jackson 重命名属性时保留动态权限过滤包装。
         *
         * <p>执行流程：步骤一 -> 调用父类重命名 -> 步骤二 -> 使用新写出器重新包装并返回。</p>
         *
         * @param transformer 属性名转换器
         * @return 仍保留动态过滤的新属性写出器
         */
        @Override
        public BeanPropertyWriter rename(NameTransformer transformer) {
            BeanPropertyWriter renamed = super.rename(transformer);
            return new DynamicFieldPropertyWriter(renamed, accessSupplier, beanClass);
        }
    }
}
