package com.diluxue.diplus.boot.module.system.position.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.system.position.dao.PositionDao;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionAddDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.query.PositionQueryDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionUpdateDTO;
import com.diluxue.diplus.boot.module.system.position.domain.vo.PositionVO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;

/**
 * 职务表 Service
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface PositionService extends IService<PositionEntity> {

    PageResult<PositionVO> queryPage(PositionQueryDTO queryDTO);

    String add(PositionAddDTO addDTO);

    String update(PositionUpdateDTO updateDTO);

    String batchDelete(List<Long> idList);

    String delete(Long positionId);

    List<PositionVO> queryList();
}
