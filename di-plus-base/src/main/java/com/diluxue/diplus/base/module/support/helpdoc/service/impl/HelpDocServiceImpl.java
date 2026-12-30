package com.diluxue.diplus.base.module.support.helpdoc.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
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
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.helpdoc.service.HelpDocService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 后台管理业务
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class HelpDocServiceImpl extends ServiceImpl<HelpDocDao, HelpDocEntity> implements HelpDocService {
    @Resource
    private HelpDocManager helpDaoManager;


    /**
     * 查询 帮助文档
     *
     * @param queryDTO
     * @return
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    public PageResult<HelpDocVO> queryPage(HelpDocQueryDTO queryDTO) {
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<HelpDocVO> list = super.baseMapper.queryPage(page, queryDTO);
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
        return PageUtil.convert2PageResult(page, list);
    }

    /**
     * 添加
     *
     * @param addDTO
     * @return
     */
    public String add(HelpDocAddDTO addDTO) {
        HelpDocEntity helpDaoEntity = BeanUtil.copy(addDTO, HelpDocEntity.class);
        helpDaoManager.save(helpDaoEntity, addDTO.getRelationList());
        return helpDaoEntity.getId().toString();
    }


    /**
     * 更新
     *
     * @param updateDTO
     * @return
     */
    public String update(HelpDocUpdateDTO updateDTO) {
        // 更新
        HelpDocEntity helpDaoEntity = BeanUtil.copy(updateDTO, HelpDocEntity.class);
        helpDaoManager.update(helpDaoEntity, updateDTO.getRelationList());
        return null;
    }


    /**
     * 删除
     *
     * @param helpDocId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public String delete(Long helpDocId) {
        HelpDocEntity helpDaoEntity = super.baseMapper.selectById(helpDocId);
        if (helpDaoEntity != null) {
            super.baseMapper.deleteById(helpDocId);
            super.baseMapper.deleteRelation(helpDocId);
        }
        return null;
    }

    /**
     * 获取详情
     *
     * @param helpDocId
     * @return
     */
    public HelpDocDetailVO getDetail(Long helpDocId) {
        HelpDocEntity helpDaoEntity = super.baseMapper.selectById(helpDocId);
        HelpDocDetailVO detail = BeanUtil.copy(helpDaoEntity, HelpDocDetailVO.class);
        if (detail != null) {
            detail.setRelationList(super.baseMapper.queryRelationByHelpDoc(helpDocId));
        }
        return detail;
    }

    /**
     * 获取详情
     *
     * @param relationId
     * @return
     */
    public List<HelpDocVO> queryHelpDocByRelationId(Long relationId) {
        return super.baseMapper.queryHelpDocByRelationId(relationId);
    }
}
