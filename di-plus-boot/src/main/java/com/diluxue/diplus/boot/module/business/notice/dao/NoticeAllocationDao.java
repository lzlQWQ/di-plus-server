package com.diluxue.diplus.boot.module.business.notice.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 领料通知记录持久层。所有操作先由服务层验证通知所属部门及仓库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface NoticeAllocationDao extends BaseMapper<NoticeAllocation> {}
