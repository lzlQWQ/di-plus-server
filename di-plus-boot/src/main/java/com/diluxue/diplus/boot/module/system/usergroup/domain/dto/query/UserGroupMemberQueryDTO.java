package com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统用户分组成员分页查询参数。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统用户分组成员分页查询参数")
@PageParam.Headers(resource = "systemUser", value = {"nickName:nickname", "actualName:realName", "phone", "status:disabledFlag", "createTime:"})
public class UserGroupMemberQueryDTO extends PageParam {

    /**
     * 成员检索关键词，支持按顾客昵称、真实姓名、登录账号或手机号模糊匹配，审计日志自动脱敏。
     */
    @Schema(description = "检索关键词（昵称/姓名/登录名/手机号）")
    @Size(max = 50, message = "检索关键词最多50个字符")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String keywords;
}
