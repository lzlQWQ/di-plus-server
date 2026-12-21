package com.diluxue.diplus.boot.module.system.department.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.domain.vo.DepartmentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 部门数据访问接口。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Mapper
public interface DepartmentDao extends BaseMapper<DepartmentEntity> {

    /**
     * 查询全部未删除部门（含负责人姓名）。
     */
    List<DepartmentVO> listAll();

    /**
     * 按主键查询未删除部门详情（含负责人姓名）。
     */
    DepartmentVO selectDetailById(@Param("id") Long id);

    /**
     * 统计指定部门下未删除的子部门数量。
     */
    long countChildren(@Param("parentId") Long parentId);

    /**
     * 统计指定部门下未删除的关联用户数量。
     */
    long countUsersByDepartmentId(@Param("departmentId") Long departmentId);
}
