package com.diluxue.diplus.boot.module.business.automation.service.impl;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.domain.dto.AutomationUpdateDTO;
import com.diluxue.diplus.boot.module.business.automation.domain.vo.AutomationVO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationReferences;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationReferences.Choices;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationRegistry;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationStore;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationStore.State;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.automation.service.AutomationRegistry.RESOURCE;

/**
 * 公司策略执行与管理。执行入口不公开任意键查询，管理入口不允许绕过逐字段权限。
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationServiceImpl implements AutomationService {
    private final AutomationRegistry registry;
    private final AutomationStore store;
    private final AutomationReferences references;
    private final FieldAccess fields;

    /** 校验声明键 -> 读当前配置 -> 以原声明类型返回。 */
    @Override
    public <T> T get(Key<T> key) {
        registry.requireRegistered(key);
        return store.parse(store.read(false), key);
    }

    /** 管理端权限校验 -> 读取授权范围内可见配置。 */
    @Override
    public AutomationVO queryDetail() {
        requireQuery();
        var state = store.read(false);
        var choices = choices();
        return project(state, choices, visible(state, choices));
    }

    /** 锁定配置 -> 复核权限与版本 -> 校验所有变动及其依赖 -> 单行条件写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "1L", operation = "修改公司自动化配置")
    public AutomationVO update(AutomationUpdateDTO input) {
        requireQuery();
        // 档案变更也先锁仓库根，再检查公司引用。仅在本次可能核验引用时参与该锁序。
        if (input.changes().stream().map(change -> registry.entries().get(change.code()))
                .anyMatch(key -> key != null && !registry.referencesOf(key).isEmpty())) {
            references.lockRoot();
        }
        var state = store.read(true);
        RequestUtil.verifyCurrentSession();
        requireQuery();
        if (!state.version().equals(input.version())) throw AutomationStore.conflict();
        var choices = choices();
        var visible = visible(state, choices);
        var touched = new LinkedHashSet<Key<?>>();
        boolean changed = false;
        for (var item : input.changes()) {
            var key = registry.entries().get(item.code());
            if (key == null || !visible.contains(key) || !editable(key, state, visible)) throw denied();
            if (!touched.add(key)) throw AutomationStore.invalid("同一自动化参数不能重复提交");
            changed |= state.assign(key, item.value());
        }
        if (!changed) throw AutomationStore.invalid("未修改自动化参数");
        validate(state, choices, visible, touched);
        registry.validate(touched, state);
        RequestUtil.verifyCurrentSession();
        var saved = store.save(state);
        log.info("公司自动化配置 - 已更新，版本 {}，提交项数 {}", saved.version(), touched.size());
        return project(saved, choices, visible);
    }

    /** 合并后统一判断，避免字段顺序改变结果。隐藏项也不能因其父项被修改而失效。 */
    private void validate(State state, Choices choices, Set<Key<?>> visible, Set<Key<?>> touched) {
        var required = new LinkedHashSet<Key<?>>();
        for (var key : registry.entries().values()) {
            var value = store.parse(state, key);
            if (key.type() == Type.REFERENCE && (touched.contains(key)
                    || key.parent() != null && touched.contains(key.parent()))) {
                required.add(key);
            }
            if (Boolean.TRUE.equals(value) && touched.contains(key)) {
                var dependencies = registry.referencesOf(key);
                if (!visible.containsAll(dependencies)) throw denied();
                required.addAll(dependencies);
            }
        }
        required.forEach(key -> references.validate(key, state, choices));
    }

    /** 业务账号可按授权执行原操作，不能通过开放平台操作配置。 */
    private void requireQuery() {
        if (RequestUtil.getOpenAccount() != null || RequestUtil.getInterfaceEntry() == ApiEntryEnum.OPEN_API
                || RequestUtil.getRequestUserId() == null || !StpAdminUtil.hasPermission("automation:query")) throw denied();
    }

    /** 未登记、不可见、未授权都给出相同错误。 */
    private BusinessException denied() {
        log.error("公司自动化配置 - 操作未授权");
        return new BusinessException(UserErrorCode.NO_PERMISSION, "无权执行该配置操作");
    }

    /** 纯开关要求启停，普通参数要求修改，兼作启停的参数同时要求两项操作权。 */
    private boolean editable(Key<?> key, State state, Set<Key<?>> visible) {
        // 失去仓库范围后仍允许停用已有开关，不允许重新启用。
        return fields.canEdit(RESOURCE, key.field())
                && ("true".equals(state.value(key)) || visible.containsAll(registry.referencesOf(key)))
                && (!key.toggleParameter() || StpAdminUtil.hasPermission("automation:toggle"))
                && StpAdminUtil.hasPermission(key.type() == Type.BOOLEAN ? "automation:toggle" : "automation:update");
    }

    /** 只有实际拥有引用字段查看权才查询仓库与库位。 */
    private Choices choices() {
        boolean warehouse = false;
        boolean location = false;
        for (var key : registry.entries().values()) {
            if (key.type() != Type.REFERENCE || !fields.canView(RESOURCE, key.field())) continue;
            warehouse = true;
            location |= key.parent() != null;
        }
        return warehouse ? references.choices(location) : new Choices(List.of(), List.of());
    }

    /** 引用当前值必须在操作范围，隐藏越权主键及其子项。 */
    private Set<Key<?>> visible(State state, Choices choices) {
        var selected = new LinkedHashSet<Key<?>>();
        for (var key : registry.entries().values()) {
            if (!fields.canView(RESOURCE, key.field())) continue;
            if (key.type() == Type.REFERENCE && !choices.contains(key, state.value(key))) continue;
            selected.add(key);
        }
        selected.removeIf(key -> key.parent() != null && !selected.contains(key.parent()));
        return selected;
    }

    /** 仅投影授权结果，未授权依赖不返回字段编码。 */
    private AutomationVO project(State state, Choices choices, Set<Key<?>> visible) {
        var items = new ArrayList<AutomationVO.Item>();
        for (var key : visible) {
            store.parse(state, key);
            var options = key.type() == Type.REFERENCE ? choices.options(key) : key.options();
            var dependencies = key.dependencies().stream().filter(visible::contains).map(Key::code).toList();
            items.add(new AutomationVO.Item(key.code(), key.group(), key.title(), key.description(), key.type(),
                    state.value(key), key.defaultValue(), options, dependencies, editable(key, state, visible), key.min(), key.max(),
                    key.scale(), key.parent() == null ? null : key.parent().code()));
        }
        RequestUtil.verifyCurrentSession();
        return new AutomationVO(state.version(), items);
    }
}
