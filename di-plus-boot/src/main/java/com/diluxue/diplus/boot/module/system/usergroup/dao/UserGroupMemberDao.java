package com.diluxue.diplus.boot.module.system.usergroup.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query.UserGroupMemberQueryDTO;
import com.diluxue.diplus.boot.module.system.usergroup.domain.entity.UserGroupMemberEntity;
import com.diluxue.diplus.boot.module.system.usergroup.domain.vo.UserGroupMemberVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 系统管理用户分组成员持久层接口。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Mapper
public interface UserGroupMemberDao extends BaseMapper<UserGroupMemberEntity> {

    /**
     * 按分组主键与检索关键词分页查询成员及其顾客账号摘要信息。
     *
     * @param page    MyBatis-Plus 分页对象
     * @param groupId 目标用户分组主键
     * @param query   成员分页筛选条件
     * @return 当前页分组成员展示视图列表（姓名与手机号由服务层脱敏）
     */
    List<UserGroupMemberVO> selectMemberPage(Page<UserGroupMemberVO> page,
                                             @Param("groupId") Long groupId,
                                             @Param("query") UserGroupMemberQueryDTO query);
}
