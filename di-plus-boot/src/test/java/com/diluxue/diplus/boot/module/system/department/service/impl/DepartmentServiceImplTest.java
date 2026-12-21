package com.diluxue.diplus.boot.module.system.department.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 部门管理服务单元测试。
 *
 * @author lzl
 */
class DepartmentServiceImplTest {

    private DepartmentDao departmentDao;
    private DepartmentServiceImpl departmentService;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DepartmentEntity.class);
        departmentDao = mock(DepartmentDao.class);
        departmentService = new DepartmentServiceImpl();
        ReflectionTestUtils.setField(departmentService, "baseMapper", departmentDao);
    }

    @Test
    void queryTreeBuildsHierarchy() {
        DepartmentVO root = new DepartmentVO();
        root.setId(1L);
        root.setParentId(0L);
        root.setDepartmentName("总公司");
        DepartmentVO child = new DepartmentVO();
        child.setId(2L);
        child.setParentId(1L);
        child.setDepartmentName("研发部");
        when(departmentDao.listAll()).thenReturn(List.of(root, child));

        List<DepartmentTreeVO> tree = departmentService.queryTree();
        assertEquals(1, tree.size());
        assertEquals("总公司", tree.get(0).getDepartmentName());
        assertEquals(1, tree.get(0).getChildren().size());
        assertEquals("研发部", tree.get(0).getChildren().get(0).getDepartmentName());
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

    @Test
    void deleteRejectsWhenChildrenOrUsersExist() {
        when(departmentDao.selectById(1L)).thenReturn(DepartmentEntity.builder().id(1L).build());
        when(departmentDao.countChildren(1L)).thenReturn(1L);
        assertThrows(BusinessException.class, () -> departmentService.delete(1L));

        when(departmentDao.countChildren(1L)).thenReturn(0L);
        when(departmentDao.countUsersByDepartmentId(1L)).thenReturn(2L);
        assertThrows(BusinessException.class, () -> departmentService.delete(1L));

        when(departmentDao.countUsersByDepartmentId(1L)).thenReturn(0L);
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
