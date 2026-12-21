package com.diluxue.diplus.base.module.support.serialnumber.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.serialnumber.dao.SerialNumberRecordDao;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberRecordEntity;
import com.diluxue.diplus.base.module.support.serialnumber.domain.dto.query.SerialNumberRecordQueryDTO;
import java.util.List;

/**
 * 单据序列号 记录
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface SerialNumberRecordService extends IService<SerialNumberRecordEntity> {

    PageResult<SerialNumberRecordEntity> queryPage(SerialNumberRecordQueryDTO queryDTO);
}
