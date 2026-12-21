package com.diluxue.diplus.boot.module.system.usergroup.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 系统管理用户分组持久层接口。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Mapper
public interface UserGroupDao extends BaseMapper<UserGroupEntity> {

    /**
     * 按名称与启用状态分页查询用户分组列表并汇总各组成员人数。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 用户分组筛选条件
     * @return 当前页用户分组展示视图列表
     */
    List<UserGroupVO> selectAdminPage(Page<UserGroupVO> page, @Param("query") UserGroupQueryDTO query);
}
