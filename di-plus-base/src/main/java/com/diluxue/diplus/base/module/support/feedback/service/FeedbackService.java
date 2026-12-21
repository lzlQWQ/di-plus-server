package com.diluxue.diplus.base.module.support.feedback.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.feedback.dao.FeedbackDao;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.FeedbackAddDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackEntity;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.query.FeedbackQueryDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackVO;
import java.util.List;

/**
 * 意见反馈
 *
 * @author lzl
 * @date 2026-08-19
 */
public interface FeedbackService extends IService<FeedbackEntity> {

    PageResult<FeedbackVO> queryPage(FeedbackQueryDTO queryDTO);

    String add(FeedbackAddDTO addDTO, RequestUser requestUser);
}
