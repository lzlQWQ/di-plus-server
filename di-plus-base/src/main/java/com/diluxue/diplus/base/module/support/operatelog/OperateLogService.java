package com.diluxue.diplus.base.module.support.operatelog;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogVO;
import com.diluxue.diplus.base.module.support.operatelog.domain.dto.query.OperateLogQueryDTO;

import java.util.List;

/**
 * 请求操作审计日志业务服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface OperateLogService extends IService<OperateLogEntity> {

    /**
     * 按筛选条件与可见商户范围分页查询请求操作审计日志。
     *
     * @param queryDTO 分页与筛选参数（含服务端注入的可见商户集合）
     * @return 分页操作日志视图结果
     */
    PageResult<OperateLogVO> queryPage(OperateLogQueryDTO queryDTO);

    /**
     * 查询单条操作审计日志详情（不限制商户范围）。
     *
     * @param operateLogId 操作日志主键
     * @return 操作日志详情视图
     */
    OperateLogVO detail(Long operateLogId);

    List<OperateLogVO> queryExport(OperateLogQueryDTO queryDTO);
}
