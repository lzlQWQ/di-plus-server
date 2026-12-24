package com.diluxue.diplus.base.module.support.datachangelog.service;

import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogExcelVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;

import java.util.List;
import java.util.Map;

/**
 * 数据变更审计日志业务服务接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface DataChangeLogService extends IService<DataChangeLogEntity> {

    PageResult<DataChangeLogVO> queryPage(DataChangeLogQueryDTO queryDTO);

    DataChangeLogVO queryDetail(Long id);

    DataChangeLogVO queryDetail(Long id, boolean includeRaw);

    List<DataChangeLogExcelVO> queryExport(DataChangeLogQueryDTO queryDTO);
}
