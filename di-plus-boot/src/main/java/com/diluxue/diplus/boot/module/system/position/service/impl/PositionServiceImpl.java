package com.diluxue.diplus.boot.module.system.position.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.position.dao.PositionDao;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionAddDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.query.PositionQueryDTO;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionUpdateDTO;
import com.diluxue.diplus.boot.module.system.position.domain.vo.PositionVO;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.boot.module.system.position.service.PositionService;

import java.util.List;

/**
 * 职务表 Service
 *
 * @author lzl
 * @date 2026-08-19
 */

@Service
public class PositionServiceImpl extends ServiceImpl<PositionDao, PositionEntity> implements PositionService {
    /**
     * 分页查询
     *
     * @param queryDTO
     * @return
     */
    public PageResult<PositionVO> queryPage(PositionQueryDTO queryDTO) {
        queryDTO.setDeleted(DeletedEnum.NOT_DELETED.getValue());
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<PositionVO> list = super.baseMapper.queryPage(page, queryDTO);
        PageResult<PositionVO> pageResult = PageUtil.convert2PageResult(page, list);
        return pageResult;
    }

    /**
     * 添加
     */
    public String add(PositionAddDTO addDTO) {
        PositionEntity positionEntity = BeanUtil.copy(addDTO, PositionEntity.class);
        super.baseMapper.insert(positionEntity);
        return positionEntity.getId().toString();
    }

    /**
     * 更新
     *
     * @param updateDTO
     * @return
     */
    public String update(PositionUpdateDTO updateDTO) {
        PositionEntity positionEntity = BeanUtil.copy(updateDTO, PositionEntity.class);
        super.baseMapper.updateById(positionEntity);
        return null;
    }

    /**
     * 批量删除
     *
     * @param idList
     * @return
     */
    public String batchDelete(List<Long> idList) {
        if (CollectionUtils.isEmpty(idList)){
            return null;
        }

        super.baseMapper.deleteBatchIds(idList);
        return null;
    }

    /**
     * 单个删除
     */
    public String delete(Long positionId) {
        if (null == positionId){
            return null;
        }

        super.baseMapper.deleteById(positionId);
        return null;
    }

    /**
     * 分页查询
     *
     * @return
     */
    public List<PositionVO> queryList() {
        List<PositionVO> list = super.baseMapper.queryList(DeletedEnum.NOT_DELETED.getValue());
        return list;
    }
}
