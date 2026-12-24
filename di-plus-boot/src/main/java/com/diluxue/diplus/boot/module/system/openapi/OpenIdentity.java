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
            if (left.getDataScopeItemList().stream().noneMatch(r -> type.getValue().equals(r.getDataScopeType()))
                    || right.getDataScopeItemList().stream().noneMatch(r -> type.getValue().equals(r.getDataScopeType()))) continue;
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
        List<Long> departments = b.kind() == ALL ? a.departmentIds() : common(a.departmentIds(),b.departmentIds());
        return new ResolvedDataScope(departments.isEmpty() ? NONE : DEPARTMENTS,b.userId(),departments);
    }
}