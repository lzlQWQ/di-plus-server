package com.diluxue.diplus.base.module.support.heartbeat;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.heartbeat.domain.dto.query.HeartBeatRecordQueryDTO;
import com.diluxue.diplus.base.module.support.heartbeat.domain.HeartBeatRecordVO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 心跳记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Service
public class HeartBeatService {

    @Resource
    private HeartBeatRecordDao heartBeatRecordDao;

    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param pageParam 业务请求参数
     * @return 资源处理结果
     */
    public PageResult<HeartBeatRecordVO> queryPage(HeartBeatRecordQueryDTO pageParam) {
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        Page pageQueryInfo = PageUtil.convert2PageQuery(pageParam);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<HeartBeatRecordVO> recordVOList = heartBeatRecordDao.queryPage(pageQueryInfo,pageParam);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        PageResult<HeartBeatRecordVO> pageResult = PageUtil.convert2PageResult(pageQueryInfo, recordVOList);
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
        return pageResult;
    }
}
