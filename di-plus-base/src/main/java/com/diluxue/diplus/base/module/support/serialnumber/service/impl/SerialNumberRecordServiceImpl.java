package com.diluxue.diplus.base.module.support.serialnumber.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.serialnumber.dao.SerialNumberRecordDao;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberRecordEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.dto.query.SerialNumberRecordQueryDTO;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.serialnumber.service.SerialNumberRecordService;

import java.util.List;

/**
 * 单据序列号 记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class SerialNumberRecordServiceImpl extends ServiceImpl<SerialNumberRecordDao, SerialNumberRecordEntity> implements SerialNumberRecordService {
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    public PageResult<SerialNumberRecordEntity> queryPage(SerialNumberRecordQueryDTO queryDTO) {
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        Page page = PageUtil.convert2PageQuery(queryDTO);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<SerialNumberRecordEntity> recordList = super.baseMapper.queryPage(page, queryDTO);
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
        return PageUtil.convert2PageResult(page, recordList);
    }
}

