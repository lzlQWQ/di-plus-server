package com.diluxue.diplus.boot.module.business.project.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 列表、动态筛选及全量导出共用条件。 */
@Getter
@Setter
@PageParam.Headers({"number","name","status","dueDate","remark","createTime","updateTime"})
public class ProjectQueryDTO extends ExtensionQuery {
    /** 按授权名称查询。 */
    @Size(max=160) @AuditField(policy=AuditFieldPolicy.IGNORE)
    private String name;
    /** 入口对应的流转状态。 */
    @Size(max=24)
    private String status;
}
