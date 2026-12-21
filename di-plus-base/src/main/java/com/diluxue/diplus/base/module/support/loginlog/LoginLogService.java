package com.diluxue.diplus.base.module.support.loginlog;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogVO;
import com.diluxue.diplus.base.module.support.loginlog.domain.dto.query.LoginLogQueryDTO;

import java.util.List;

/**
 * 登录审计日志业务服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface LoginLogService extends IService<LoginLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询登录审计日志。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页登录日志视图结果
     */
    PageResult<LoginLogVO> queryPage(LoginLogQueryDTO queryDTO);

    /**
     * 查询单条登录审计日志详情（不限制商户范围）。
     *
     * @param id 日志记录主键
     * @return 登录日志详情视图
     */
    LoginLogVO queryDetail(Long id);

    List<LoginLogVO> queryExport(LoginLogQueryDTO queryDTO);

    /**
     * 异步发布登录/退出审计事件；登录失败时同步派生认证类错误审计事件。
     *
     * @param loginLogEntity 携带登录结果、身份与商户归属快照的登录日志载体
     */
    void log(LoginLogEntity loginLogEntity);

    /**
     * 查询指定用户在指定登录结果下的最近一条登录日志。
     *
     * @param userId 用户主键标识
     * @param userTypeEnum 用户类型枚举
     * @param loginLogResultEnum 登录结果枚举
     * @return 最近一条登录日志视图；无记录时返回 {@code null}
     */
    LoginLogVO queryLastByUserId(Long userId, UserTypeEnum userTypeEnum, LoginLogResultEnum loginLogResultEnum);
}
