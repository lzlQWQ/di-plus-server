package com.diluxue.diplus.boot.module.business.automation.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Type;
import java.util.List;

/**
 * 可见策略及逐项能力。分组和依赖只引用可见字段。
 * @author Codex
 * @since 2026/12/28
 */
public record AutomationVO(Integer version, @AuditField(policy = AuditFieldPolicy.IGNORE) List<Item> items) {
    /** 当前值仅在查询权、字段查看权和引用范围全部满足时返回。 */
    public record Item(String code, String group, String title, String description, Type type,
                       String value, String defaultValue, List<Option> options, List<String> requires,
                       boolean editable, String min, String max, Integer scale, String parentCode) {}
}
