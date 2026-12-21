package com.diluxue.diplus.base.module.support.securityprotect.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.securityprotect.domain.LoginFailEntity;
import com.diluxue.diplus.base.module.support.securityprotect.domain.dto.query.LoginFailQueryDTO;
import com.diluxue.diplus.base.module.support.securityprotect.domain.LoginFailVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 登录失败
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface LoginFailDao extends BaseMapper<LoginFailEntity> {

    /**
     * 根据用户id和类型查询
     *
     * @param userId
     * @param userType
     * @return
     */
    LoginFailEntity selectByUserIdAndUserType(@Param("userId") Long userId, @Param("userType") Integer userType);

    /**
     * 根据用户id和类型查询 进行删除
     *
     * @param userId
     * @param userType
     * @return
     */
    void deleteByUserIdAndUserType(@Param("userId") Long userId, @Param("userType") Integer userType);

    /**
     * 物理清除指定的登录失败状态记录，确保后续同用户类型可重新创建失败计数。
     *
     * 执行流程：按主键集合定位暂态登录失败记录 -> 直接物理删除记录 -> 返回数据库影响结果。
     *
     * @param idList 需要物理清除的登录失败记录主键集合
     */
    void physicalDeleteByIds(@Param("idList") List<Long> idList);

    /**
     * 分页 查询
     *
     * @param page
     * @param queryDTO
     * @return
     */
    List<LoginFailVO> queryPage(Page page, @Param("queryDTO") LoginFailQueryDTO queryDTO);
}
