package com.diluxue.diplus.base.module.support.loginlog;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogVO;
import com.diluxue.diplus.base.module.support.loginlog.domain.dto.query.LoginLogQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 登录审计日志数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface LoginLogDao extends BaseMapper<LoginLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询登录审计日志。
     *
     * @param page 分页参数对象
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 当前页登录日志视图列表
     */
    List<LoginLogVO> queryPage(Page<?> page, @Param("query") LoginLogQueryDTO queryDTO);

    /**
     * 查询指定用户在指定登录结果下的最近一条登录日志记录。
     *
     * @param userId 用户主键标识
     * @param userType 用户类型编码
     * @param loginLogResult 登录结果编码
     * @return 最近一条匹配的登录日志视图；无记录时返回 {@code null}
     */
    LoginLogVO queryLastByUserId(
            @Param("userId") Long userId,
            @Param("userType") Integer userType,
            @Param("loginLogResult") Integer loginLogResult
    );

    List<LoginLogVO> queryExport(@Param("query") LoginLogQueryDTO queryDTO);
}
