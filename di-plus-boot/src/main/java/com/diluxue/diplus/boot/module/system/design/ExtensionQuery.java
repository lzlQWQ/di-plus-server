package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** 列表筛选只接收原始条件。解析结果不提供外部 setter，资源始终取自业务服务。 */
public class ExtensionQuery extends PageParam {
    @Getter @Setter
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(description = "动态字段筛选，键为已授权字段编码，值为字符串数组")
    @Size(max = 6000, groups = {Default.class, PageParam.Filter.class})
    private String extensionFilter;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private transient List<PageDesignService.Filter> resolved = List.of();

    /** 仅在使用多表 XML 的查询分页前调用。 */
    public void prepareFilters(PageDesignService design, String resource, String raw) {
        resolved = raw == null || raw.isBlank() ? List.of() : design.filters(resource, raw);
    }

    public List<PageDesignService.Filter> dynamicConditions() {
        return resolved;
    }
}
