package com.diluxue.diplus.boot.module.business.material.technique.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.technique.constant.MaterialTechniqueKind;
import com.diluxue.diplus.boot.module.business.material.technique.dao.MaterialTechniqueDao;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueAddDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.entity.MaterialTechniqueEntity;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueExcelVO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 面料工艺目录独立授权、父级锁和二次来源范围校验，不需要真实数据库。
 * @author Codex
 * @since 2026/12/31
 */
class MaterialTechniqueServiceTest {
    /** 按场景模拟撤权、版本和重复校验。 */
    private final MaterialTechniqueDao dao = mock(MaterialTechniqueDao.class);
    /** 真实数据范围包装器只读取本用例提供的有效范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 逐项改变关联、创建与查询的字段权限。 */
    private final FieldAccess access = mock(FieldAccess.class);
    /** 不写实际业务动态值。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 独立用户的菜单授权，不借超级管理员绕过检查。 */
    private final UserPermission rights = new UserPermission();
    /** 各测试不共享用户范围或持久化上下文。 */
    private final MaterialTechniqueService service = new MaterialTechniqueService(dao, design, mock(UserService.class),
            access, new DataScopeOperations(resolver), resolver);

    /** 注册实体元数据 -> 设置当前用户、范围与可见字段 -> 保证测试在内存中完成。 */
    @BeforeEach
    void setup() {
        // 仅加载实体与列映射，不启动 Web 服务或数据库。
        if (TableInfoHelper.getTableInfo(MaterialTechniqueEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "technique"),
                    MaterialTechniqueEntity.class);
        }
        // 默认只有本人范围。后续用例显式撤销局部授权。
        var user = mock(RequestUser.class);
        when(user.getDepartmentId()).thenReturn(4L);
        when(user.getUserId()).thenReturn(8L);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        rights.setPermissionList(List.of("material:technique:query", "material:technique:add",
                "material:technique:update", "material:technique:delete"));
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

    /** 创建目录行 -> 设置可区分的主键与固定版本 -> 保留同名条件。 */
    private MaterialTechniqueEntity record(Long id, Long parent) {
        // 不同上级刻意同名，证明后续按键选择。
        var row = new MaterialTechniqueEntity();
        row.setId(id);
        row.setParentId(parent);
        row.setVersion(2);
        row.setKind("TYPE");
        row.setName("同名目录");
        return row;
    }

    /** 创建合法子级输入 -> 不同测试分别修改父键、版本和类别。 */
    private MaterialTechniqueAddDTO child() {
        // 同一类型主级的实际键及版本必须成对提交。
        var input = new MaterialTechniqueAddDTO();
        input.setKind("TYPE");
        input.setParentId(41L);
        input.setParentVersion(2);
        input.setName(" 汗布 ");
        input.setCode(" J1 ");
        input.setNameEn(" Jersey ");
        input.setCommonName("平纹布");
        return input;
    }

    /** 构造真实字段目录 -> 核对不可改的类别、上级、独立新增和导出配置。 */
    @Test
    void registerFields() {
        // 使用实际组件的字段声明以捕捉重复映射、漏注册和授权串用。
        var registry = new FieldAccess(MaterialTechniqueVO.class, MaterialTechniqueVO.Create.class,
                MaterialTechniqueAddDTO.class, MaterialTechniqueUpdateDTO.class, MaterialTechniqueExcelVO.class);
        for (var key : List.of("kind", "parentId", "name", "code", "nameEn", "commonName", "remark")) {
            assertTrue(registry.definition("materialTechniqueCreate", key).editable());
            assertEquals(!Set.of("kind", "parentId").contains(key), registry.definition("materialTechnique", key).editable());
        }
        // 技术定位信息不单独授予业务角色。
        assertTrue(registry.catalog().stream().noneMatch(field ->
                Set.of("id", "version", "parentVersion", "parentName").contains(field.fieldCode())));
        assertEquals(5, MaterialTechniqueKind.values().length);
        assertEquals(Set.of(PageModule.materialTechnique), service.referenceModules());
    }

    /** 使用可见主级和精确版本新增 -> 验证归属、主键和动态字段同记录。 */
    @Test
    void createChild() {
        // 父级取真实记录，新增主键由持久化层返回。
        when(dao.selectOne(any())).thenReturn(record(41L, null));
        when(dao.insert(any(MaterialTechniqueEntity.class))).thenAnswer(call -> {
            // 模拟返回超出浏览器安全整数范围的真实主键。
            call.getArgument(0, MaterialTechniqueEntity.class).setId(9007199254740993L);
            return 1;
        });
        // 新建结果必须为无损十进制字符串，英文名与通用名不能错列。
        assertEquals("9007199254740993", service.create(child()));
        var saved = ArgumentCaptor.forClass(MaterialTechniqueEntity.class);
        verify(dao).insert(saved.capture());
        assertEquals(41L, saved.getValue().getParentId());
        assertEquals(4L, saved.getValue().getDepartmentId());
        assertEquals("J1", saved.getValue().getCode());
        assertEquals("Jersey", saved.getValue().getNameEn());
        assertEquals("平纹布", saved.getValue().getCommonName());
        verify(design).validateRequired("materialTechnique", saved.getValue(), null);
        verify(design).save("materialTechnique", 9007199254740993L, null, true);
    }

    /** 改父版本、选孙级或类别不符 -> 均禁止保存。 */
    @Test
    void denyWrongParent() {
        // 按真实上级依次返回不同场景，均无法通过层级校验。
        when(dao.selectOne(any())).thenReturn(record(41L, null), record(41L, 4L), record(41L, null));
        var stale = child();
        stale.setParentVersion(1);
        assertThrows(BusinessException.class, () -> service.create(stale));
        assertThrows(BusinessException.class, () -> service.create(child()));
        var mismatched = child();
        mismatched.setKind("ELASTIC");
        assertThrows(BusinessException.class, () -> service.create(mismatched));
        // 未知类别与缺失父版本在读取前即拒绝。
        mismatched.setKind("UNKNOWN");
        assertThrows(BusinessException.class, () -> service.create(mismatched));
        stale.setParentVersion(null);
        assertThrows(BusinessException.class, () -> service.create(stale));
        verify(dao, never()).insert(any(MaterialTechniqueEntity.class));
        verifyNoInteractions(design);
    }

    /** 主级范围缺失、字段撤销或操作撤销 -> 明细不得从详情或引用恢复上级内容。 */
    @Test
    void revokedAccess() {
        // 查看二级时仍需真实父级，不能改借同名主级。
        when(dao.selectOne(any())).thenReturn(record(51L, 41L), null, record(51L, 41L));
        assertThrows(BusinessException.class, () -> service.queryDetail(51L));
        when(access.canView("materialTechnique", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryDetail(51L));
        assertThrows(BusinessException.class, () -> service.create(child()));
        // 即使只查结构或传空批次，撤销查询权后也拒绝。
        rights.setPermissionList(List.of("material:technique:add"));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.materialTechnique, List.of()));
        verifyNoInteractions(design);
    }

    /** 批量引用包含同名、错类及已越界的上级 -> 只返回确有权限的本级键。 */
    @Test
    void recheckAllReferenceKeys() {
        // 父键 42 的名称与 41 相同却已越界，43 的类别被错误关联。
        var other = record(43L, null);
        other.setKind("CUSTOM");
        when(dao.selectList(any())).thenReturn(
                List.of(record(51L,41L), record(52L,42L), record(53L,43L), record(44L,null)),
                List.of(record(41L,null), other));
        assertEquals(List.of(51L, 44L), service.referenceIds(PageModule.materialTechnique, List.of(51L,52L,53L,44L)));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.materialDevelopment, List.of(44L)));
    }

    /** 授权范围内主级仍有下级 -> 使用全范围反查保护 -> 不允许逻辑删除。 */
    @Test
    void denyDeleteWhenUsed() {
        // 假设使用人只能读本人建的主级，下级由其他人建立。
        when(dao.selectOne(any())).thenReturn(record(41L, null));
        when(dao.selectList(any())).thenReturn(List.of(record(51L, 41L)));
        var action = new MaterialTechniqueUpdateDTO.Action();
        action.setId(41L);
        action.setVersion(2);
        assertThrows(BusinessException.class, () -> service.delete(action));
        verify(dao, never()).update(any(MaterialTechniqueEntity.class), any());
    }

    /** 新增填写撤权 -> 即使拥有修改权也不能新增 -> 唯一索引冲突不写扩展。 */
    @Test
    void denyNewAndDuplicate() {
        // 通用名有值，必须授予对应新增填写权。
        when(access.canEdit("materialTechniqueCreate", "commonName")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(child()));
        verifyNoInteractions(dao);
        when(access.canEdit("materialTechniqueCreate", "commonName")).thenReturn(true);
        // 模拟两个页面竞争同级编码，数据库负责最后一层唯一约束。
        when(dao.selectOne(any())).thenReturn(record(41L, null));
        when(dao.insert(any(MaterialTechniqueEntity.class))).thenThrow(new DuplicateKeyException("duplicate"));
        var failure = assertThrows(BusinessException.class, () -> service.create(child()));
        assertFalse(failure.getMessage().contains("J1"));
        verify(design, never()).save(anyString(), anyLong(), any(), anyBoolean());
    }
}
