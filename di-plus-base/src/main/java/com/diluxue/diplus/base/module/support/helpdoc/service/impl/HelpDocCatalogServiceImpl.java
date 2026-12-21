package com.diluxue.diplus.base.module.support.helpdoc.service.impl;

import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocCatalogDao;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocCatalogEntity;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocCatalogAddDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocCatalogUpdateDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocCatalogVO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocVO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocCatalogService;

import java.util.List;
import java.util.Optional;

/**
 * 帮助文档 目录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class HelpDocCatalogServiceImpl extends ServiceImpl<HelpDocCatalogDao, HelpDocCatalogEntity> implements HelpDocCatalogService {
    @Resource
    private HelpDocDao helpDocDao;

    /**
     * 查询全部目录
     *
     * @return
     */
    public List<HelpDocCatalogVO> getAll() {
        return BeanUtil.copyList(super.baseMapper.selectList(null), HelpDocCatalogVO.class);
    }

    /**
     * 添加目录
     *
     * @param helpDocCatalogAddDTO
     * @return
     */
    public synchronized String add(HelpDocCatalogAddDTO helpDocCatalogAddDTO) {
        List<HelpDocCatalogVO> helpDocCatalogList = getAll();
        Optional<HelpDocCatalogVO> exist = helpDocCatalogList.stream().filter(e -> helpDocCatalogAddDTO.getName().equals(e.getName())).findFirst();
        if (exist.isPresent()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "存在相同名称的目录了");
        }

        HelpDocCatalogEntity entity = BeanUtil.copy(helpDocCatalogAddDTO, HelpDocCatalogEntity.class);
        super.baseMapper.insert(entity);
        return String.valueOf(entity.getId());
    }

    /**
     * 更新目录
     *
     * @param updateDTO
     * @return
     */
    public synchronized String update(HelpDocCatalogUpdateDTO updateDTO) {
        HelpDocCatalogEntity helpDocCatalogEntity = super.baseMapper.selectById(updateDTO.getId());
        if (helpDocCatalogEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "目录不存在");
        }

        List<HelpDocCatalogVO> helpDocCatalogList = getAll();
        Optional<HelpDocCatalogVO> exist = helpDocCatalogList.stream().filter(e -> updateDTO.getName().equals(e.getName())).findFirst();
        if (exist.isPresent() && !exist.get().getId().equals(updateDTO.getId())) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "存在相同名称的目录了");
        }
        super.baseMapper.updateById(BeanUtil.copy(updateDTO, HelpDocCatalogEntity.class));
        return null;
    }

    /**
     * 删除目录（如果有子目录、或者有帮助文档，则不能删除）
     *
     * @param helpDocCatalogId
     * @return
     */
    public synchronized String delete(Long helpDocCatalogId) {
        if (helpDocCatalogId == null) {
            return null;
        }

        HelpDocCatalogEntity helpDocCatalogEntity = super.baseMapper.selectById(helpDocCatalogId);
        if (helpDocCatalogEntity == null) {
            throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "目录不存在");
        }

        //如果有子目录，则不能删除
        Optional<HelpDocCatalogVO> existOptional = getAll().stream().filter(e -> helpDocCatalogId.equals(e.getParentId())).findFirst();
        if (existOptional.isPresent()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "存在子目录：" + existOptional.get().getName());
        }

        //查询是否有帮助文档
        List<HelpDocVO> helpDocVOList = helpDocDao.queryHelpDocByCatalogId(helpDocCatalogId);
        if (CollectionUtils.isNotEmpty(helpDocVOList)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "目录下存在文档，不能删除");
        }
        super.baseMapper.deleteById(helpDocCatalogId);
        return null;
    }

}
