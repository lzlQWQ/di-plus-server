package com.diluxue.diplus.boot.module.system.department.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentCreateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.dto.DepartmentUpdateDTO;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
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

    /** 查询部门树。 */
    List<DepartmentTreeVO> queryTree();

    /** 查询全部部门平铺列表。 */
    List<DepartmentVO> queryList();

    /** 查询单个部门详情。 */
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
