package com.diluxue.diplus.boot.module.business.automation.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.dao.AutomationDao;
import com.diluxue.diplus.boot.module.business.automation.domain.entity.AutomationEntity;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Type;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 同一数据库内公司共用一组参数。业务事务读取共享锁，防止生成与过账读到不同版本。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutomationStore implements DataChangeLogSnapshotProvider {
    private final AutomationDao dao;
    private final AutomationRegistry registry;
    private final ObjectMapper json;

    /** 设置仅在本次调用内合并，禁止跨请求缓存。 */
    public record State(Integer version, Map<String, String> values) {
        /** 未显式保存时使用声明的默认值。 */
        public String value(Key<?> key) { return values.getOrDefault(key.code(), key.defaultValue()); }

        /** 数值只改小数尾零不写入，保留原始格式和审计快照。精度仍按提交原文校验。 */
        public boolean assign(Key<?> key, String raw) {
            String previous = value(key);
            if (previous.equals(raw)) return false;
            if (key.type() == Type.DECIMAL) {
                try {
                    var number = (BigDecimal) key.parse(raw);
                    if (number.compareTo(new BigDecimal(previous)) == 0) return false;
                } catch (IllegalArgumentException ex) {
                    throw invalid("自动化配置值不符合类型、范围或精度要求");
                }
            }
            values.put(key.code(), raw);
            return true;
        }
    }

    /** 读取唯一行 -> 检查 JSON 类型 -> 保留低版本服务未知的键，避免覆盖新版本参数。 */
    public State read(boolean write) {
        boolean share = !write && TransactionSynchronizationManager.isActualTransactionActive()
                && !TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        return decode(dao.current(write, share));
    }

    /** 严格读取字符串字典，不接受空行和隐式类型转换。 */
    private State decode(AutomationEntity row) {
        if (row == null || row.getSettings() == null) throw invalid("公司自动化配置未初始化");
        try {
            var tree = json.readTree(row.getSettings());
            if (!tree.isObject()) throw invalid("公司自动化配置格式错误");
            var values = new LinkedHashMap<String, String>();
            tree.properties().forEach(entry -> {
                if (!entry.getValue().isTextual()) throw invalid("公司自动化参数类型错误");
                values.put(entry.getKey(), entry.getValue().textValue());
            });
            return new State(row.getVersion(), values);
        } catch (JsonProcessingException ex) {
            throw invalid("公司自动化配置无法读取");
        }
    }

    /** 通过声明的解码器，并核实当前开关依赖，不静默降级。 */
    public <T> T parse(State state, Key<T> key) {
        try {
            T value = key.parse(state.value(key));
            if (Boolean.TRUE.equals(value)) {
                for (var dependency : key.dependencies()) {
                    Object required = parse(state, dependency);
                    if (required == null || Boolean.FALSE.equals(required) || "".equals(required)) {
                        throw invalid("请检查自动化配置的前置条件及依赖开关");
                    }
                }
            }
            return value;
        } catch (IllegalArgumentException ex) {
            throw invalid("自动化配置值不符合类型、范围或精度要求");
        }
    }

    /** 条件更新 -> 严格核对影响行数。 */
    public State save(State state) {
        var row = new AutomationEntity();
        row.setVersion(state.version());
        row.setUpdateTime(DateUtil.now());
        row.setUpdateBy(RequestUtil.getRequestUserId());
        try {
            row.setSettings(json.writeValueAsString(state.values()));
        } catch (JsonProcessingException ex) {
            throw invalid("公司自动化配置无法保存");
        }
        if (dao.save(row) != 1) throw conflict();
        return new State(state.version() + 1, state.values());
    }

    /** 不记录原始参数或引用主键。 */
    public static BusinessException invalid(String reason) {
        log.error("公司自动化配置 - 校验失败，原因 {}", reason);
        return new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 并发更新的统一拒绝信息。 */
    public static BusinessException conflict() {
        log.error("公司自动化配置 - 配置版本已变更");
        return new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "配置已变更，请刷新后重新核对");
    }

    /** 仅处理公司配置。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE;
    }

    /** 按授权目录键记录差异，读取日志时按当前权限裁剪，引用类型始终隐藏主键。 */
    @Override
    public Map<String, String> snapshot(Long targetDataId) {
        if (!Long.valueOf(1).equals(targetDataId)) return null;
        // 变更前快照不先取共享锁，避免两名管理员同时编辑时发生锁升级死锁。
        var state = decode(dao.current(false, false));
        var values = new LinkedHashMap<String, String>();
        for (var key : registry.entries().values()) {
            values.put(key.field(), state.value(key));
        }
        return values;
    }
}
