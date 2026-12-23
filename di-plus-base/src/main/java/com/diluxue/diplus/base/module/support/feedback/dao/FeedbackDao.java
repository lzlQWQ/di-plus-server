package com.diluxue.diplus.base.module.support.feedback.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackEntity;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.query.FeedbackQueryDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 意见反馈 dao
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface FeedbackDao extends BaseMapper<FeedbackEntity> {

    /**
     * 分页查询
     */
    List<FeedbackVO> queryPage(Page page, @Param("query") FeedbackQueryDTO query, @Param("employeeScope") ResolvedDataScope employeeScope);
}