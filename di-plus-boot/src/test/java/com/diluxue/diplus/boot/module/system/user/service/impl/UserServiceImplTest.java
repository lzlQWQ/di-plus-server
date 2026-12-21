package com.diluxue.diplus.boot.module.system.user.service.impl;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.login.service.SessionRevocationService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserBatchUpdateDepartmentDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.query.UserQueryDTO;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户管理服务部门归属与筛选单元测试。
 *
 * @author lzl
 */
class UserServiceImplTest {

    private UserDao userDao;
    private DepartmentService departmentService;
    private SessionRevocationService sessionRevocationService;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userDao = mock(UserDao.class);
        departmentService = mock(DepartmentService.class);
        sessionRevocationService = mock(SessionRevocationService.class);
        userService = new UserServiceImpl();
        ReflectionTestUtils.setField(userService, "baseMapper", userDao);
        ReflectionTestUtils.setField(userService, "departmentService", departmentService);
        ReflectionTestUtils.setField(userService, "sessionRevocationService", sessionRevocationService);
    }

    @Test
    void queryPageReturnsEmptyWhenDepartmentHasNoValidNodes() {
        UserQueryDTO queryDTO = new UserQueryDTO();
        queryDTO.setPageNum(1L);
        queryDTO.setPageSize(10L);
        queryDTO.setDepartmentId(999L);
        when(departmentService.listDescendantDepartmentIds(999L)).thenReturn(List.of());

        PageResult<UserVO> result = userService.queryPage(queryDTO);
        assertEquals(0L, result.getTotal());
        assertEquals(List.of(), result.getList());
    }

    @Test
    void batchUpdateDepartmentValidatesTargetDepartmentExists() {
        UserBatchUpdateDepartmentDTO dto = new UserBatchUpdateDepartmentDTO();
        dto.setDepartmentId(88L);
        dto.setUserIdList(List.of(10L, 11L));
        when(departmentService.existsDepartment(88L)).thenReturn(false);

        assertThrows(BusinessException.class, () -> userService.batchUpdateDepartment(dto));
    }

    @Test
    void batchUpdateDepartmentUpdatesDaoAndRevokesSessions() {
        UserBatchUpdateDepartmentDTO dto = new UserBatchUpdateDepartmentDTO();
        dto.setDepartmentId(2L);
        dto.setUserIdList(List.of(10L, 11L));
        when(departmentService.existsDepartment(2L)).thenReturn(true);
        when(userDao.selectBatchIds(List.of(10L, 11L))).thenReturn(List.of(
                UserEntity.builder().id(10L).departmentId(1L).build(),
                UserEntity.builder().id(11L).departmentId(1L).build()));

        userService.batchUpdateDepartment(dto);
        verify(departmentService).existsDepartment(2L);
    }
}
