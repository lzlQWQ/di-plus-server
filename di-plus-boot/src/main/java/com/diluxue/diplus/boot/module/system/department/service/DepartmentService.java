package com.diluxue.diplus.boot.module.system.department.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentOptionVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentTreeVO;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 部门管理服务接口。
 *
 * @author lzl
 * @since 2026-12-18
 */
public interface DepartmentService extends IService<DepartmentEntity> {

    /**
     * 查询部门管理树，部门范围不变，负责人姓名按员工数据权限范围条件关联。
     *
     * @return 部门管理树列表
     */
    List<DepartmentTreeVO> queryTree();

    /**
     * 查询全部部门平铺列表，负责人姓名按员工数据权限范围条件关联。
     *
     * @return 全部未删除部门平铺视图列表
     */
    List<DepartmentVO> queryList();

    /**
     * 查询不含负责人资料的部门精简树选项，供登录后各类选择场景共用。
     *
     * @return 按原部门顺序组装的精简选项树，叶子节点的 children 为空列表
     */
    List<DepartmentOptionVO> queryOptions();

    /**
     * 查询单个部门详情，负责人姓名按员工数据权限范围条件关联。
     *
     * @param id 目标部门主键标识
     * @return 部门详情视图
     */
    DepartmentVO queryDetail(Long id);

    /** 新增部门并返回新主键。 */
    Long create(DepartmentCreateDTO createDTO);

    /** 更新部门。 */
    void update(Long id, DepartmentUpdateDTO updateDTO);

    /** 删除部门（校验无子部门且无关联用户）。 */
    void delete(Long id);

    /** 查询本部门及所有下级子部门主键列表（包含自身）。 */
    List<Long> listDescendantDepartmentIds(Long departmentId);

    /** 校验部门主键是否存在且未删除。 */
    boolean existsDepartment(Long departmentId);

    /** 按部门主键集合批量查询部门名称映射。 */
    Map<Long, String> getDepartmentNameMap(Collection<Long> departmentIds);
}
