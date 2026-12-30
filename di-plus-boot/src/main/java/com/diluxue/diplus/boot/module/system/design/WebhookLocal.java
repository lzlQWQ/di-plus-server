package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService.LocalEdit;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations.Local;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 本地已办更正的双向授权。显式展开来源应用和操作人身份，调度线程无需登录或伪造开放请求。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Component
@RequiredArgsConstructor
class WebhookLocal {
    /** 应用状态、授权版本与专用账号归属。 */
    private final WebhookDao dao;
    /** 网关使用的逐接口授权查询。 */
    private final OpenEndpointDao endpoints;
    /** 读取真实账号状态。 */
    private final UserService users;
    /** 按专用账号和操作人各自的权限代次读取授权。 */
    private final LoginManager login;
    /** 校验入队至投递之间双方身份均未变化。 */
    private final RedisService redis;
    /** 展开当前账号自己的数据范围。 */
    private final DataScopeResolver scopes;
    /** 只按本地键和授权范围校验有效更正。 */
    private final ExternalRecordService records;

    /** 内部核验状态，不写入明文队列或 HTTPS 正文。 */
    record Authority(LocalEdit edit, Long actor, String actorGeneration, String receiverGeneration, int appVersion) {}

    /**
     * 步骤一 -> 读取启用应用、账号和正式详情权限 -> 步骤二 -> 对有记录的事件核对操作者和双方范围
     * -> 步骤三 -> 再次比对代次，防止撤权在校验过程中生效。
     * @param local 模块白名单和详情路由
     * @param appId 明确绑定的原来源应用
     * @param edit 本次更正，保存和启用配置时为空
     * @param actor 实际操作人，保存和启用配置时为空
     * @return 仅验证通过时返回密封所需的权限快照，授权不足时为空
     */
    Authority authorize(Local local, String appId, LocalEdit edit, Long actor) {
        // 禁止通过另一个应用的配置代收。仅允许本地更正确认的原应用。
        if (local == null || appId == null || appId.isBlank() || (edit == null) != (actor == null)
                || edit != null && (!appId.equals(edit.appId()) || !local.module().name().equals(edit.kind())
                || edit.fields() == null || edit.fields().isEmpty())) return null;
        var app = dao.receiver(appId);
        if (app == null || !appId.equals(app.appId()) || edit != null && !app.account().equals(edit.account())) return null;
        // 专用账号必须与唯一的应用标识一致，不能使用可代办的员工或管理员替代。
        var generation = redis.getOrInitLoginGeneration(app.account());
        var receiver = enabled(app.account());
        if (receiver == null || !Boolean.FALSE.equals(receiver.getAdministratorFlag())
                || !("open:" + appId).equals(receiver.getUserUid())) return null;
        var permissions = login.getUserPermission(app.account(), generation);
        // 新旧路径同时存在时沿用网关字段白名单交集。
        var key = local.detail().key();
        var rows = endpoints.findRoute(app.id(), key, key.replace(" /openapi/", " /admin/"));
        if (!WebhookOperations.canReceive(local, permissions, rows, edit == null ? null : edit.fields())) return null;
        var recipientScope = scope(local, receiver, permissions);
        if (recipientScope == null || recipientScope.kind() == ResolvedDataScope.Kind.NONE
                || recipientScope.kind() == ResolvedDataScope.Kind.WAREHOUSES) return null;
        // 配置检查没有业务单据，不借用配置人的身份发送任何事件。
        String actorGeneration = null;
        if (edit != null) {
            actorGeneration = redis.getOrInitLoginGeneration(actor);
            var actorScope = sender(local, actor, actorGeneration, edit);
            if (actorScope == null || !records.currentLocalEdit(edit, recipientScope, actorScope)
                    || !actorGeneration.equals(redis.getOrInitLoginGeneration(actor))) return null;
        }
        // 应用授权、停用、轮换密钥或账号权限发生变化时拒绝旧结果。
        if (!generation.equals(redis.getOrInitLoginGeneration(app.account())) || !app.equals(dao.receiver(appId))) return null;
        return new Authority(edit, actor, actorGeneration, generation, app.version());
    }

    /**
     * 步骤一 -> 核实本地操作人仍为启用的管理端身份 -> 步骤二 -> 检查模块、编辑、发送和差异字段授权。
     * @param local 业务模块
     * @param actor 本地操作人
     * @param generation 当前人员权限代次
     * @param edit 实际更正
     * @return 当前记录范围，人员停用或权限不足时为空
     */
    private ResolvedDataScope sender(Local local, Long actor, String generation, LocalEdit edit) {
        // 调度任务不依赖 RequestUtil，也不切换线程身份。
        var user = enabled(actor);
        if (user == null || user.getUserUid().startsWith("open:")) return null;
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return scope(local, user, null);
        var grants = login.getUserPermission(actor, generation);
        if (grants == null || grants.getPermissionList() == null || grants.getFieldPermissions() == null
                || !grants.getPermissionList().containsAll(local.module().queryPermissions())
                || !grants.getPermissionList().containsAll(List.of("system:externalRecord:query",
                "system:externalRecord:edit", "system:webhook:send"))) return null;
        // 明细操作除了实际修改的列，还必须保留整个明细组的编辑权。
        var editable = grants.getFieldPermissions().stream()
                .filter(field -> "externalRecord".equals(field.getResourceCode())
                        && Boolean.TRUE.equals(field.getCanView()) && Boolean.TRUE.equals(field.getCanEdit()))
                .map(UserPermission.FieldGrant::getFieldCode).toList();
        if (!editable.containsAll(edit.fields()) || !editable.contains("lines")
                && !List.of("docNo", "title", "referenceNo", "completedAt").containsAll(edit.fields())) return null;
        return scope(local, user, grants);
    }

    /**
     * 根据模块配置显式展开范围，保持与外部已办查询相同的无范围模块语义。
     * @param local 模块白名单
     * @param user 目标身份
     * @param grants 该身份单独持有的授权
     * @return 该身份可读取的原始部门或建档人范围
     */
    private ResolvedDataScope scope(Local local, UserEntity user, UserPermission grants) {
        // 无单独数据范围的模块仍受账号、查询权和应用来源约束。
        return local.module().scope() == null
                ? new ResolvedDataScope(ResolvedDataScope.Kind.ALL, user.getId(), List.of())
                : scopes.resolveFor(user, local.module().scope(), grants);
    }

    /**
     * 读取当前账号状态，禁用、删除或标识缺失时拒绝。
     * @param id 服务器保存的用户主键
     * @return 通过校验的账号，否则为空
     */
    private UserEntity enabled(Long id) {
        // 不使用会话缓存中的用户状态判断是否停用。
        var user = users.getById(id);
        return user != null && Objects.equals(id, user.getId()) && Integer.valueOf(0).equals(user.getDeleted())
                && Boolean.FALSE.equals(user.getDisabledFlag()) && user.getUserUid() != null ? user : null;
    }
}
