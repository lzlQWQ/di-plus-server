package com.diluxue.diplus.base.module.support.helpdoc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocAddDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocUpdateDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocDetailVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import com.diluxue.diplus.base.module.support.helpdoc.manager.HelpDocManager;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;

/**
 * 后台管理业务
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface HelpDocService extends IService<HelpDocEntity> {

    PageResult<HelpDocVO> queryPage(HelpDocQueryDTO queryDTO);

    String add(HelpDocAddDTO addDTO);

    String update(HelpDocUpdateDTO updateDTO);

    String delete(Long helpDocId);

    HelpDocDetailVO getDetail(Long helpDocId);

    List<HelpDocVO> queryHelpDocByRelationId(Long relationId);
}
