package com.diluxue.diplus.base.module.support.audit.web;

import java.util.List;

/** 已校验账号操作的安全目标快照，不包含凭据或请求体。 @author lzl @since 2026/12/18 */
public record AccountOperationAudit(List<Target> targets, Result result) {
    /** 操作提交状态，与 HTTP 响应成功状态分别记录。 */
    public enum Result { VALIDATED, COMMITTED, ROLLED_BACK }
    /** 目标及本次拟写入状态。 */
    public record Target(Long id, boolean disabled, boolean deleted) { }
    /** 构造不可变的整批安全快照。 */
    public AccountOperationAudit { targets = List.copyOf(targets); }
}
