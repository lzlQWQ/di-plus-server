package com.diluxue.diplus.boot.module.business.process.incoming.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.process.incoming.dao.ProcessIncomingDao;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingAddDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingExcelVO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingProcessLinkDao;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 来料加工工序独立授权、版本、启停和反向引用，不需要真实数据库。
 * @author DiPlus
 * @since 2026/12/31
 */
class ProcessIncomingServiceTest {
    /** 按场景模拟撤权、版本和重复校验。 */
    private final ProcessIncomingDao dao = mock(ProcessIncomingDao.class);
    /** 真实数据范围包装器只读取本用例提供的有效范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 逐项改变关联、创建与查询的字段权限。 */
    private final FieldAccess access = mock(FieldAccess.class);
    /** 不写实际业务动态值。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 独立用户的菜单授权，不借超级管理员绕过检查。 */
    private final UserPermission rights = new UserPermission();
    /** 反向关联不得以当前档案可见范围裁剪。 */
    private final IncomingProcessLinkDao links = mock(IncomingProcessLinkDao.class);
    /** 各测试不共享用户范围或持久化上下文。 */
    private final ProcessIncomingService service = new ProcessIncomingService(dao, design, mock(UserService.class),
            access, new DataScopeOperations(resolver), resolver, links);

    /** 注册实体元数据 -> 设置当前用户、范围与可见字段 -> 保证测试在内存中完成。 */
    @BeforeEach
    void setup() {
        // 仅加载实体与列映射，不启动 Web 服务或数据库。
        if (TableInfoHelper.getTableInfo(ProcessIncomingEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "incoming"),
                    ProcessIncomingEntity.class);
        }
        // 默认只有本人范围。后续用例显式撤销局部授权。
        var user = mock(RequestUser.class);
        when(user.getDepartmentId()).thenReturn(4L);
        when(user.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        rights.setPermissionList(List.of("process:incoming:query", "process:incoming:add",
                "process:incoming:update", "process:incoming:delete", "process:incoming:availability"));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of(), 4L));
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
    }

    /** 清理请求上下文 -> 不向后续场景传递授权。 */
    @AfterEach
    void release() {
        // 真实授权和测试授权都不能跨请求留存。
        RequestUtil.remove();
    }

    /** 初始化同名不同键的原档 -> 设定可识别的档案版本。 */
    private ProcessIncomingEntity row(long id) {
        // 用有意相同的名称验证选择完全由主键决定。
        var row = new ProcessIncomingEntity();
        row.setId(id);
        row.setVersion(4);
        row.setCode("IP" + id);
        row.setName("包边");
        row.setEnabled(true);
        return row;
    }

    /** 构造真实字段目录 -> 验证新增和编辑权限独立 -> 状态只允许独立启停动作。 */
    @Test
    void recordsSeparateWriteAndAvailabilityPermissions() {
        // 注册遗漏会在应用启动前影响所有模块。
        var registry = new FieldAccess(ProcessIncomingVO.class, ProcessIncomingVO.Create.class,
                ProcessIncomingAddDTO.class, ProcessIncomingUpdateDTO.class, ProcessIncomingExcelVO.class);
        for (var key : List.of("code", "name", "remark")) {
            assertTrue(registry.definition("processIncomingCreate", key).editable());
            assertTrue(registry.definition("processIncoming", key).editable());
        }
        assertFalse(registry.definition("processIncoming", "enabled").editable());
        assertNull(registry.definition("processIncomingCreate", "enabled"));
        assertEquals(Set.of(PageModule.processIncoming), service.referenceModules());
    }

    /** 验证新增记录的真实部门、初始状态和版本 -> 撤销新增填写权 -> 验证编码冲突转换。 */
    @Test
    void createRequiresPermissionAndReturnsGeneratedKey() {
        // 业务编码与名称取提交值，归属和版本由服务负责。
        var input = new ProcessIncomingAddDTO();
        input.setCode("  IP101 ");
        input.setName(" 包边  ");
        when(dao.insert(any(ProcessIncomingEntity.class))).thenAnswer(call -> {
            var row = call.<ProcessIncomingEntity>getArgument(0);
            assertEquals("IP101", row.getCode());
            assertEquals("包边", row.getName());
            assertEquals(4L, row.getDepartmentId());
            assertTrue(row.getEnabled());
            assertEquals(0, row.getVersion());
            row.setId(401L);
            return 1;
        }).thenThrow(new DuplicateKeyException("hidden process key"));
        assertEquals("401", service.create(input));
        verify(design).save("processIncoming", 401L, null, true);
        // 唯一性异常不能原样返回受控值。
        var failure = assertThrows(BusinessException.class, () -> service.create(input));
        assertFalse(failure.getMessage().contains("hidden process key"));
        when(access.canEdit("processIncomingCreate", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(input));
        verify(dao, times(2)).insert(any(ProcessIncomingEntity.class));
    }

    /** 源档按授权主键与部门复查 -> 任一缺权整批锁定失败 -> 外部账号缺少原档详情授权时拒绝。 */
    @Test
    void sourcesRequireExactIdsScopeAndOpenRoute() {
        // 本人及指定部门合并范围，档案 12 不在其中，读操作可收窄，写操作不得少取。
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(4L)));
        when(dao.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<ProcessIncomingEntity> filter = call.getArgument(0);
            var sql = filter.getSqlSegment().replaceAll("\\s+", "");
            assertTrue(sql.contains("create_by=") && sql.contains("department_idIN") && sql.contains("idIN"));
            assertTrue(filter.getParamNameValuePairs().values().containsAll(List.of(8L, 4L, 11L, 12L)));
            return List.of(row(11L));
        });
        assertEquals(Set.of(11L), service.sources(Set.of(11L, 12L), false).keySet());
        assertThrows(BusinessException.class, () -> service.sources(Set.of(11L, 12L), true));
        when(access.canView("processIncoming", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options("包边"));
        when(access.canView("processIncoming", "code")).thenReturn(true);
        RequestUtil.setOpenAccount(100L);
        assertThrows(BusinessException.class, () -> service.sources(Set.of(11L), true));
        verify(dao, times(2)).selectList(any());
    }

    /** 核过期版本和独立操作 -> 已有关联时拒绝删除 -> 合法停用只推进当前版本。 */
    @Test
    void deleteAndAvailabilityProtectTheOriginalDocument() {
        // 允许查询和修改但不隐含启停权，后面对照独立授权。
        var toggle = new ProcessIncomingUpdateDTO.Availability();
        toggle.setId(11L);
        toggle.setVersion(4);
        toggle.setEnabled(false);
        var action = new ProcessIncomingUpdateDTO.Action();
        action.setId(11L);
        action.setVersion(3);
        when(dao.selectOne(any())).thenReturn(row(11L));
        assertThrows(BusinessException.class, () -> service.delete(action));
        verifyNoInteractions(links);
        action.setVersion(4);
        when(links.inUse(11L)).thenReturn(1);
        assertThrows(BusinessException.class, () -> service.delete(action));
        verify(links).inUse(11L);
        rights.setPermissionList(List.of("process:incoming:query", "process:incoming:update"));
        assertThrows(BusinessException.class, () -> service.availability(toggle));
        verify(dao, never()).update(any(ProcessIncomingEntity.class), any());
        // 停用不要求删除现有引用，但主键与版本冲突仍会阻断。
        rights.setPermissionList(List.of("process:incoming:query", "process:incoming:availability"));
        when(dao.update(any(ProcessIncomingEntity.class), any())).thenReturn(1, 0);
        service.availability(toggle);
        assertThrows(BusinessException.class, () -> service.availability(toggle));
        verify(dao, times(2)).update(any(ProcessIncomingEntity.class), any());
        verifyNoMoreInteractions(links);
    }
}
