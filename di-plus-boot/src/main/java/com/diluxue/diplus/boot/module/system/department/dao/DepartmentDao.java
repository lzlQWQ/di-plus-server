package com.diluxue.diplus.boot.module.system.department.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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
     * 查询全部未删除部门，仅在负责人位于当前员工数据范围内时关联返回负责人姓名。
     *
     * @param dataScope 服务端解析后的用户管理数据权限范围
     * @return 全部未删除部门视图列表，按排序号和主键升序排列
     */
    List<DepartmentVO> listAll(@Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按主键查询未删除部门详情，仅在负责人位于当前员工数据范围内时关联返回负责人姓名。
     *
     * @param id        目标部门主键标识
     * @param dataScope 服务端解析后的用户管理数据权限范围
     * @return 部门详情视图；部门不存在或已逻辑删除时返回 {@code null}
     */
    DepartmentVO selectDetailById(@Param("id") Long id, @Param("dataScope") ResolvedDataScope dataScope);

    /** 锁定待删除部门，已删除或不存在时返回空。 */
    Long lockId(@Param("id") Long id);

    /** 根锁内检查当前有效仓库是否仍引用该部门。 */
    boolean referencedByWarehouse(@Param("id") Long id);

    /**
     * 在部门行锁内核验库存、供应及财务单据是否保留该建档归属。
     * @param id 已锁定的部门主键
     * @return 任一未删除单据引用即返回真，查询失败向上抛出并中止删除
     */
    boolean referencedByDocuments(@Param("id") Long id);

    /**
     * 统计指定部门下未删除的子部门数量。
     */
    long countChildren(@Param("parentId") Long parentId);

    /**
     * 统计指定部门下未删除的关联用户数量。
     */
    long countUsersByDepartmentId(@Param("departmentId") Long departmentId);
}
