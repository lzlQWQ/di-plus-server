package com.diluxue.diplus.boot.module.business.automation.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Policies;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Type;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Values;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 启动时冻结所有业务声明。管理目录和执行端都只能使用已登记的对象。
 * @author Codex
 * @since 2026/12/28
 */
@Component
public final class AutomationRegistry {
    /** 同一公司既有参数的查看与修改授权资源。 */
    public static final String RESOURCE = "automation";
    private final Map<String, Key<?>> entries;
    private final List<FieldAccess.Definition> definitions;
    private final Map<Key<?>, Policies> owners;
    private final Map<Key<?>, List<Key<?>>> references = new LinkedHashMap<>();

    /** 收集策略 -> 验证唯一性及引用完整性 -> 生成只读字段目录。 */
    public AutomationRegistry(List<Policies> policies) {
        var keys = new LinkedHashMap<String, Key<?>>();
        var groups = new LinkedHashMap<Key<?>, Policies>();
        for (var policy : policies) {
            for (var key : policy.keys()) {
                if (!key.code().matches("[a-z][A-Za-z0-9]{1,59}") || key.title().isBlank() || key.group().isBlank()
                        || (key.type() == Type.REFERENCE && !key.code().endsWith("Id"))
                        || keys.putIfAbsent(key.code(), key) != null) {
                    throw new IllegalStateException("公司自动化参数非法或重复：" + key.code());
                }
                key.parse(key.defaultValue());
                groups.put(key, policy);
            }
        }
        entries = Collections.unmodifiableMap(keys);
        owners = Collections.unmodifiableMap(groups);
        for (var key : entries.values()) {
            key.dependencies().forEach(this::requireRegistered);
            if (key.parent() != null) requireRegistered(key.parent());
            var required = new LinkedHashSet<Key<?>>();
            collectReferences(key, required);
            references.put(key, List.copyOf(required));
        }
        definitions = entries.values().stream().map(key -> new FieldAccess.Definition(RESOURCE, "公司自动化配置",
                key.field(), key.group() + " · " + key.title(), true)).toList();
    }

    /** 键同名不足以证明解码规则、默认值和依赖约束相同。 */
    public void requireRegistered(Key<?> key) {
        if (entries.get(key.code()) != key) throw new IllegalStateException("未注册的公司自动化参数：" + key.code());
    }

    /** 授权目录，不含参数值。 */
    public List<FieldAccess.Definition> definitions() { return definitions; }

    /** 不可修改的配置白名单。 */
    public Map<String, Key<?>> entries() { return entries; }

    /** 审核、过账等下游开关同样依赖生成环节的仓库或库位。库位校验已包含所属仓库。 */
    private void collectReferences(Key<?> key, Set<Key<?>> required) {
        if (key.type() == Type.REFERENCE) required.add(key);
        key.dependencies().forEach(dependency -> collectReferences(dependency, required));
    }

    /** 本项及启用链路上需要复核的全部引用。 */
    public List<Key<?>> referencesOf(Key<?> key) { return references.get(key); }

    /** 同一组只校验一次。参数校验不访问其他模块的值。 */
    public void validate(Set<Key<?>> touched, AutomationStore.State state) {
        touched.stream().map(owners::get).distinct().forEach(policy -> policy.validate(new Values() {
            @Override
            public <T> T get(Key<T> key) {
                if (owners.get(key) != policy) throw new IllegalStateException("不可跨组读取待保存的公司参数");
                return key.parse(state.value(key));
            }
        }));
    }
}
