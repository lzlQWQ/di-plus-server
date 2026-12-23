package com.diluxue.diplus.base.module.support.feedback.service.impl;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.feedback.dao.FeedbackDao;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.FeedbackAddDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackEntity;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.query.FeedbackQueryDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackVO;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.feedback.service.FeedbackService;

import java.util.List;


/**
 * 意见反馈
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
public class FeedbackServiceImpl extends ServiceImpl<FeedbackDao, FeedbackEntity> implements FeedbackService {
    @Resource
    private ResolvedDataScope.EmployeeNames employeeNames;

    /**
     * 分页查询
     *
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    public PageResult<FeedbackVO> queryPage(FeedbackQueryDTO queryDTO) {
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        Page page = PageUtil.convert2PageQuery(queryDTO);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<FeedbackVO> list = super.baseMapper.queryPage(page, queryDTO, employeeNames.employeeNameScope());
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        PageResult<FeedbackVO> pageResultDTO = PageUtil.convert2PageResult(page, list);
        if (pageResultDTO.getEmptyFlag()) {
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
            return pageResultDTO;
        }
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
        return pageResultDTO;
    }

    /**
     * 新建
     */
    public String add(FeedbackAddDTO addDTO, RequestUser requestUser) {
        FeedbackEntity feedback = BeanUtil.copy(addDTO, FeedbackEntity.class);
        feedback.setUserType(requestUser.getUserType().getValue());
        feedback.setUserId(requestUser.getUserId());
        feedback.setUserName(requestUser.getUserName());
        super.baseMapper.insert(feedback);
        return String.valueOf(feedback.getId());
    }
}
