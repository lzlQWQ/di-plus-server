package com.diluxue.diplus.base.module.support.changelog.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.changelog.dao.ChangeLogDao;
import com.diluxue.diplus.base.module.support.changelog.domain.entity.ChangeLogEntity;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogAddDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.query.ChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.dto.ChangeLogUpdateDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.vo.ChangeLogVO;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;

/**
 * 系统更新日志 Service
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface ChangeLogService extends IService<ChangeLogEntity> {

    PageResult<ChangeLogVO> queryPage(ChangeLogQueryDTO queryDTO);

    String add(ChangeLogAddDTO addDTO);

    String update(ChangeLogUpdateDTO updateDTO);

    String batchDelete(List<Long> idList);

    String delete(Long id);

    ChangeLogVO getById(Long id);
}
