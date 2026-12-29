package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Scope;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import static com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind.*;

/** 不签发网页登录令牌。复用权限代次，在业务写入和读取返回前重新核验。 */
@Component
@RequiredArgsConstructor
public class OpenIdentity {
    private final UserService users;
    private final LoginManager manager;
    private final RedisService redis;
    private final DataScopeResolver scopes;

    private record Principal(UserEntity user,String generation,UserPermission grants) {}

    private Principal load(Long id, boolean service) {
        String generation = redis.getOrInitLoginGeneration(id);
        UserEntity user = users.getById(id);
        require(user != null && Integer.valueOf(0).equals(user.getDeleted()) && Boolean.FALSE.equals(user.getDisabledFlag())
                && Boolean.FALSE.equals(user.getAdministratorFlag()) && user.getUserUid() != null
                && user.getUserUid().startsWith("open:") == service);
        return new Principal(user,generation,manager.getUserPermission(id,generation));
    }

    private void verify(Principal who) {
        Long id = who.user.getId();
        require(who.generation.equals(redis.getOrInitLoginGeneration(id)));
        UserEntity now = users.getById(id);
        require(now != null && Boolean.FALSE.equals(now.getDisabledFlag()) && Boolean.FALSE.equals(now.getAdministratorFlag())
                && Integer.valueOf(0).equals(now.getDeleted()) && Objects.equals(who.user.getUserUid(),now.getUserUid())
                && Objects.equals(who.user.getDepartmentId(),now.getDepartmentId()));
    }

    AdminRequestUser bind(Long account, Long actor, OpenRoutes.Route route, Runnable current) {
        Principal app = load(account,true);
        Principal target = account.equals(actor) ? app : load(actor,false);
        UserPermission rights = target == app ? app.grants : intersect(app,target);
        require(route.allowed(rights.getPermissionList()));
        AdminRequestUser user = BeanUtil.copy(manager.getRequestAdminUser(actor,target.generation),AdminRequestUser.class);
        require(user != null && !Boolean.TRUE.equals(user.getAdministratorFlag()));
        user.setDepartmentId(target.user.getDepartmentId());
        user.setRealName(target.user.getRealName());
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        RequestUtil.setOpenAccount(account);
        RequestUtil.setSessionVerifier(() -> {
            current.run();
            verify(app);
            if (target != app) verify(target);
        });
        RequestUtil.verifyCurrentSession();
        return user;
    }

    private static void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }

    /**
     * 将接口限制与当前请求权限求交。只复制本请求的有效身份，不修改登录缓存。
     * 下游操作继续从上游交集收窄，避免响应序列化、动态字段或筛选读取更宽的原始授权。
     * @param route 网关实际匹配的授权键
     * @param rows 当前及历史路径对应的授权
     * @throws BusinessException 路径不匹配或身份缺失时终止
     */
    static void restrict(String route, List<Endpoint> rows) {
        // 路径来自服务器路由注册表，不能由客户端自报资源名。
        Map<String, Scope> resources = OpenFields.restrictions(rows).get(route);
        require(resources != null);
        if (resources.isEmpty()) return;
        UserPermission base = RequestUtil.getUserPermission();
        require(base != null && base.getFieldPermissions() != null);
        // 只遍历账号和代办实际拥有的权限，接口白名单不能产生新的字段授权。
        List<UserPermission.FieldGrant> narrowed = new ArrayList<>();
        for (var field : base.getFieldPermissions()) {
            Scope rule = resources.get(field.getResourceCode());
            if (rule == null) {
                narrowed.add(field);
            } else if (Boolean.TRUE.equals(field.getCanView()) && rule.view().contains(field.getFieldCode())) {
                boolean edit = Boolean.TRUE.equals(field.getCanEdit()) && rule.edit().contains(field.getFieldCode());
                narrowed.add(new UserPermission.FieldGrant(field.getResourceCode(), field.getFieldCode(), true, edit));
            }
        }
        // 重置请求级缓存，通用字段校验、动态字段和响应裁剪统一从新权限源读取。
        UserPermission effective = BeanUtil.copy(base, UserPermission.class);
        effective.setFieldPermissions(narrowed);
        RequestUtil.setPermissionSource(() -> effective);
    }

    private static <T> List<T> common(List<T> left,List<T> right) {
        return left.stream().filter(right::contains).toList();
    }

    private UserPermission intersect(Principal app, Principal target) {
        var left = app.grants;
        var right = target.grants;
        var out = new UserPermission();
        out.setPermissionList(common(left.getPermissionList(),right.getPermissionList()));
        out.setMenuIdList(common(left.getMenuIdList(),right.getMenuIdList()));
        out.setRoleList(common(left.getRoleList(),right.getRoleList()));
        List<UserPermission.FieldGrant> fields = new ArrayList<>();
        Map<List<String>,UserPermission.FieldGrant> appFields = new HashMap<>();
        for (var field : left.getFieldPermissions())
            appFields.put(List.of(field.getResourceCode(),field.getFieldCode()),field);
        for (var field : right.getFieldPermissions()) {
            var grant = appFields.get(List.of(field.getResourceCode(),field.getFieldCode()));
            if (grant != null && Boolean.TRUE.equals(grant.getCanView()) && Boolean.TRUE.equals(field.getCanView()))
                fields.add(new UserPermission.FieldGrant(field.getResourceCode(),field.getFieldCode(),true,
                        Boolean.TRUE.equals(grant.getCanEdit()) && Boolean.TRUE.equals(field.getCanEdit())));
        }
        out.setFieldPermissions(fields);
        var rules = new ArrayList<UserPermission.ScopeRule>();
        for (var type : DataScopeTypeEnum.values()) {
            // 普通规则按业务类型直接匹配；仓库操作本身也授予查询，不能只检查原始查询规则。
            if (!DataScopeTypeEnum.isWarehouse(type.getValue())
                    && (left.getDataScopeItemList().stream().noneMatch(r -> type.getValue().equals(r.getDataScopeType()))
                    || right.getDataScopeItemList().stream().noneMatch(r -> type.getValue().equals(r.getDataScopeType())))) continue;
            // 先分别展开两个身份，再按业务类型求交；操作交集不能从查询交集反推。
            var a = scopes.resolveFor(app.user,type,left);
            var b = scopes.resolveFor(target.user,type,right);
            rules.addAll(scopes.toEffectiveScopeRules(type,intersection(a,b)));
        }
        out.setDataScopeItemList(rules);
        return out;
    }

    /** 代办时不能把应用的“仅本人”翻译为被代办人员的“仅本人”。混合范围保守取共同部门。 */
    static ResolvedDataScope intersection(ResolvedDataScope a,ResolvedDataScope b) {
        if (a.kind() == ALL) return b;
        // 应用仅限指定仓库时，代办人有全部权限也不能扩展仓库集合。
        if (a.kind() == WAREHOUSES) {
            // 仓库操作和查询分别使用所属仓库编号，不能按部门求交或把应用身份传给业务服务。
            var ids = b.kind() == ALL ? a.warehouseIds() : common(a.warehouseIds(), b.warehouseIds());
            return ids.isEmpty() ? new ResolvedDataScope(NONE,b.userId(),List.of())
                    : new ResolvedDataScope(WAREHOUSES,b.userId(),List.of(),null,ids);
        }
        // 仅本人授权始终绑定原账号，禁止代办时把应用本人的权限移给员工。
        List<Long> departments = b.kind() == ALL ? a.departmentIds() : common(a.departmentIds(),b.departmentIds());
        return new ResolvedDataScope(departments.isEmpty() ? NONE : DEPARTMENTS,b.userId(),departments);
    }
}
