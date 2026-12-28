package com.diluxue.diplus.boot.module.system.department.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentOptionVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 部门管理服务、负责人员工范围传递与精简部门选项树单元测试。
 *
 * @author lzl
 */
class DepartmentServiceImplTest {

    private DepartmentDao departmentDao;
    private DataScopeResolver dataScopeResolver;
    private DepartmentServiceImpl departmentService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DepartmentEntity.class);
        departmentDao = mock(DepartmentDao.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        departmentService = new DepartmentServiceImpl();
        // 显式注入仓库根锁，与实际删除事务使用相同入口。
        ReflectionTestUtils.setField(departmentService, "warehouseDao", mock(BasicWarehouseDao.class));
        ReflectionTestUtils.setField(departmentService, "baseMapper", departmentDao);
        ReflectionTestUtils.setField(departmentService, "dataScopeResolver", dataScopeResolver);
    }

    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    @Test
    void queryTreeListAndDetailPassUserDataScope() {
        ResolvedDataScope scope = new ResolvedDataScope(Kind.DEPARTMENTS, 100L, List.of(1L));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.USER)).thenReturn(scope);
        DepartmentVO root = new DepartmentVO();
        root.setId(1L);
        root.setParentId(0L);
        root.setDepartmentName("总公司");
        root.setManagerId(99L);
        root.setManagerName(null);
        DepartmentVO child = new DepartmentVO();
        child.setId(2L);
        child.setParentId(1L);
        child.setDepartmentName("研发部");
        when(departmentDao.listAll(scope)).thenReturn(List.of(root, child));
        when(departmentDao.selectDetailById(1L, scope)).thenReturn(root);

        List<DepartmentTreeVO> tree = departmentService.queryTree();
        assertEquals(1, tree.size());
        assertEquals("总公司", tree.get(0).getDepartmentName());
        assertEquals(99L, tree.get(0).getManagerId());
        assertEquals(1, tree.get(0).getChildren().size());
        assertEquals("研发部", tree.get(0).getChildren().get(0).getDepartmentName());

        List<DepartmentVO> flat = departmentService.queryList();
        assertEquals(2, flat.size());

        DepartmentVO detail = departmentService.queryDetail(1L);
        assertEquals(99L, detail.getManagerId());
        verify(departmentDao).selectDetailById(1L, scope);
    }

    @Test
    void queryOptionsBuildsSlimTreeWithoutManagerOrScopeLookup() {
        DepartmentEntity root = DepartmentEntity.builder().id(1L).parentId(0L).departmentName("总公司").sort(1).build();
        DepartmentEntity child = DepartmentEntity.builder().id(2L).parentId(1L).departmentName("研发部").sort(1).build();
        when(departmentDao.selectList(any())).thenReturn(List.of(root, child));

        List<DepartmentOptionVO> options = departmentService.queryOptions();
        assertEquals(1, options.size());
        assertEquals(1L, options.get(0).getId());
        assertEquals("总公司", options.get(0).getDepartmentName());
        assertEquals(1, options.get(0).getChildren().size());
        DepartmentOptionVO leaf = options.get(0).getChildren().get(0);
        assertEquals(2L, leaf.getId());
        assertEquals("研发部", leaf.getDepartmentName());
        assertNotNull(leaf.getChildren());
        assertTrue(leaf.getChildren().isEmpty(), "叶子节点必须返回空列表 []");

        // 选项接口不关联员工、不调用管理树 listAll、不解析 USER 数据范围
        verify(departmentDao, never()).listAll(any());
        verifyNoInteractions(dataScopeResolver);
    }

    @Test
    void managerNameOmittedWhenOutOfScopeOrNoRealNameViewPermission() throws Exception {
        FieldAccess fieldAccess = new FieldAccess(UserVO.class, DepartmentVO.class, DepartmentTreeVO.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(fieldAccess.jacksonModule());

        // 1. 负责人越界（SQL LEFT JOIN 未匹配 -> managerName=null），即使有姓名查看权也省略 managerName 键但保留 managerId
        AdminRequestUser user = new AdminRequestUser();
        user.setId(100L);
        user.setAdministratorFlag(Boolean.FALSE);
        RequestUtil.setRequestUser(user);
        UserPermission canViewName = new UserPermission();
        canViewName.setFieldPermissions(List.of(new UserPermission.FieldGrant("systemUser", "realName", true, false)));
        RequestUtil.setPermissionSource(() -> canViewName);

        DepartmentVO outOfScopeManager = new DepartmentVO();
        outOfScopeManager.setId(1L);
        outOfScopeManager.setDepartmentName("总公司");
        outOfScopeManager.setManagerId(888L);
        outOfScopeManager.setManagerName(null);
        JsonNode json1 = mapper.readTree(mapper.writeValueAsString(outOfScopeManager));
        assertEquals("888", json1.get("managerId").asText());
        assertFalse(json1.has("managerName"), "负责人越界未匹配时必须省略 managerName 键");

        // 2. 负责人在范围内（有 managerName），但无 systemUser.realName 查看权 -> 省略 managerName 键，保留 managerId
        UserPermission noViewName = new UserPermission();
        noViewName.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> noViewName);

        DepartmentVO hiddenName = new DepartmentVO();
        hiddenName.setId(1L);
        hiddenName.setDepartmentName("总公司");
        hiddenName.setManagerId(888L);
        hiddenName.setManagerName("王总");
        JsonNode json2 = mapper.readTree(mapper.writeValueAsString(hiddenName));
        assertEquals("888", json2.get("managerId").asText());
        assertFalse(json2.has("managerName"), "无姓名查看权时必须省略 managerName 键");
    }

    @Test
    void createValidatesParentAndDuplicateName() {
        DepartmentCreateDTO dto = new DepartmentCreateDTO();
        dto.setParentId(1L);
        dto.setDepartmentName("研发部");

        when(departmentDao.selectById(1L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> departmentService.create(dto));

        when(departmentDao.selectById(1L)).thenReturn(DepartmentEntity.builder().id(1L).build());
        when(departmentDao.selectCount(any())).thenReturn(1L);
        assertThrows(BusinessException.class, () -> departmentService.create(dto));

        when(departmentDao.selectCount(any())).thenReturn(0L);
        departmentService.create(dto);
        verify(departmentDao).insert(any(DepartmentEntity.class));
    }

    @Test
    void updateRejectsSelfOrDescendantAsParent() {
        DepartmentEntity dept1 = DepartmentEntity.builder().id(1L).parentId(0L).departmentName("总公司").build();
        DepartmentEntity dept2 = DepartmentEntity.builder().id(2L).parentId(1L).departmentName("研发部").build();
        when(departmentDao.selectById(1L)).thenReturn(dept1);
        when(departmentDao.selectById(2L)).thenReturn(dept2);
        when(departmentDao.selectList(any())).thenReturn(List.of(dept1, dept2));

        DepartmentUpdateDTO selfParent = new DepartmentUpdateDTO();
        selfParent.setParentId(1L);
        selfParent.setDepartmentName("总公司");
        assertThrows(BusinessException.class, () -> departmentService.update(1L, selfParent));

        DepartmentUpdateDTO childParent = new DepartmentUpdateDTO();
        childParent.setParentId(2L);
        childParent.setDepartmentName("总公司");
        assertThrows(BusinessException.class, () -> departmentService.update(1L, childParent));
    }

    /** 执行流程：依次命中下级、员工、仓库与单据引用 -> 校验拒绝时不回显单号 -> 解除所有引用后只删除一次。 */
    @Test
    void deleteRejectsWhenChildrenOrUsersExist() {
        // 先取得部门行锁，再依次核对子部门、用户和仓库。
        when(departmentDao.lockId(1L)).thenReturn(1L);
        when(departmentDao.countChildren(1L)).thenReturn(1L);
        assertThrows(BusinessException.class, () -> departmentService.delete(1L));

        when(departmentDao.countChildren(1L)).thenReturn(0L);
        when(departmentDao.countUsersByDepartmentId(1L)).thenReturn(2L);
        assertThrows(BusinessException.class, () -> departmentService.delete(1L));

        when(departmentDao.countUsersByDepartmentId(1L)).thenReturn(0L);
        // 存在仓库引用时阻止删除，解除后才成功。
        when(departmentDao.referencedByWarehouse(1L)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> departmentService.delete(1L));
        // 仓库解绑后，未删除单据仍需保留建档归属。
        when(departmentDao.referencedByDocuments(1L)).thenReturn(true, false);
        // 记录范围外的单据也会阻止删除，只能给出不含具体业务数据的固定提示。
        var failure = assertThrows(BusinessException.class, () -> departmentService.delete(1L));
        // 限制错误文本与附加响应，避免跨部门泄露单号。
        assertEquals("已有单据引用该部门，无法删除", failure.getMessage());
        assertNull(failure.getData());
        // 此前任一检查失败均不得尝试删除。
        verify(departmentDao, never()).deleteById(1L);
        // 最后一次调用是唯一一次实际写入。
        when(departmentDao.deleteById(1L)).thenReturn(1);
        departmentService.delete(1L);
        verify(departmentDao).deleteById(1L);
    }

    @Test
    void listDescendantDepartmentIdsReturnsSelfAndSubtree() {
        DepartmentEntity d1 = DepartmentEntity.builder().id(1L).parentId(0L).build();
        DepartmentEntity d2 = DepartmentEntity.builder().id(2L).parentId(1L).build();
        DepartmentEntity d3 = DepartmentEntity.builder().id(3L).parentId(2L).build();
        DepartmentEntity d4 = DepartmentEntity.builder().id(4L).parentId(0L).build();
        when(departmentDao.selectList(any())).thenReturn(List.of(d1, d2, d3, d4));

        assertEquals(List.of(1L, 2L, 3L), departmentService.listDescendantDepartmentIds(1L));
        assertEquals(List.of(4L), departmentService.listDescendantDepartmentIds(4L));
        assertEquals(List.of(), departmentService.listDescendantDepartmentIds(999L));
    }
}
