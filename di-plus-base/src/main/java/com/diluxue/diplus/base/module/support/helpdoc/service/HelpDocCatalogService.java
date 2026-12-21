package com.diluxue.diplus.base.module.support.helpdoc.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocCatalogDao;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocCatalogEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocCatalogAddDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocCatalogUpdateDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocCatalogVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import java.util.List;
import java.util.Optional;
import org.apache.commons.collections4.CollectionUtils;

/**
 * 帮助文档 目录
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface HelpDocCatalogService extends IService<HelpDocCatalogEntity> {

    List<HelpDocCatalogVO> getAll();

    String add(HelpDocCatalogAddDTO helpDocCatalogAddDTO);

    String update(HelpDocCatalogUpdateDTO updateDTO);

    String delete(Long helpDocCatalogId);
}
