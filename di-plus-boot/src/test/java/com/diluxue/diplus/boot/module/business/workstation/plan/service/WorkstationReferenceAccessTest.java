package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationPlanDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 空动态引用只验证来源身份和权限，不访问业务数据。普通查询仍保留原制单、款类和归属范围。
 * @author DiPlus
 * @since 2027/01/01
 */
class WorkstationReferenceAccessTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final MpsService mps = mock(MpsService.class);
    private final WorkstationPlanDao plans = mock(WorkstationPlanDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final UserPermission rights = new UserPermission();
    private final Set<String> hidden = new HashSet<>();
    private final List<String> permissions = new ArrayList<>(List.of("workstation:plan:query", "mps:order:query",
            "personnel:team:query", "workstation:equipment:query", "product:item:queryFormalItem"));
    private WorkstationPlanReader reader;

    /** 模拟已登录的独立普通成员。未提供任何业务记录或其他来源。 */
    @BeforeEach
    void setup() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        rights.setPermissionList(permissions);
        RequestUtil.setPermissionSource(() -> rights);
        when(fields.canView(anyString(), anyString())).thenAnswer(call ->
                !hidden.contains(call.getArgument(0, String.class) + "." + call.getArgument(1, String.class)));
        when(mps.authorized(anyString())).thenAnswer(call -> !hidden.contains("mpsOrder." + call.getArgument(0, String.class)));
        var sources = new WorkstationSources(fields, scopes, null, mps, null, null, null, null, null, null);
        reader = new WorkstationPlanReader(plans, null, sources, fields, scopes, null);
    }

    /** 每种空引用和被拒绝的非空引用都不得扫描制单或方案。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
        verifyNoInteractions(plans, scopes);
        verify(mps, never()).visibleOrderIds(anyBoolean());
    }

    /** 主单没有关联授权时，带主键和不带主键都必须拒绝。 */
    private void denied() {
        assertThrows(BusinessException.class, () -> reader.referenceIds(PageModule.workstationPlan, List.of()));
        assertThrows(BusinessException.class, () -> reader.referenceIds(PageModule.workstationPlan, List.of(91L)));
    }

    /** 主页面动作、制单与款类按当前请求逐项核验。 */
    @Test
    void checksOrderAndStages() {
        for (String key : List.of("workstation:plan:query", "mps:order:query", "product:item:queryFormalItem")) {
            assertTrue(permissions.remove(key));
            denied();
            permissions.add(key);
        }
        for (String key : List.of("workstationPlan.mode", "workstationPlan.mpsId", "mpsOrder.number", "mpsOrder.status",
                "mpsOrder.productionId", "mpsOrder.lines")) {
            hidden.add(key);
            denied();
            hidden.clear();
        }
        permissions.remove("product:item:queryFormalItem");
        permissions.add("product:item:queryDesignItem");
        assertTrue(reader.referenceIds(PageModule.workstationPlan, List.of()).isEmpty());
    }

    /** 保留一条完整分支即可取得列定义。混合两个残缺分支不能补足授权。 */
    @Test
    void keepsTeamAndGroupIndependent() {
        assertTrue(reader.referenceIds(PageModule.workstationPlan, List.of()).isEmpty());
        permissions.remove("personnel:team:query");
        assertTrue(reader.referenceIds(PageModule.workstationPlan, List.of()).isEmpty());
        for (String key : List.of("workstationPlan.groupId", "workstationEquipment.name",
                "workstationEquipment.status", "workstationEquipment.parentId")) {
            hidden.add(key);
            denied();
            hidden.clear();
        }
        permissions.remove("workstation:equipment:query");
        denied();
        permissions.add("personnel:team:query");
        assertTrue(reader.referenceIds(PageModule.workstationPlan, List.of()).isEmpty());
        for (String key : List.of("workstationPlan.teamId", "personnelTeam.name")) {
            hidden.add(key);
            denied();
            hidden.clear();
        }
        permissions.add("workstation:equipment:query");
        hidden.addAll(List.of("workstationPlan.teamId", "workstationEquipment.parentId"));
        denied();
    }

    /** 模块错误时先拒绝，避免使用其他模块的原生主键。 */
    @Test
    void rejectsAnotherSource() {
        assertThrows(BusinessException.class, () -> reader.referenceIds(PageModule.annualPlan, List.of()));
        verifyNoInteractions(fields, mps);
    }
}
