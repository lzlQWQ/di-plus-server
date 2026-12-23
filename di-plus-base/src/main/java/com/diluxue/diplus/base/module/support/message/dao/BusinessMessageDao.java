package com.diluxue.diplus.base.module.support.message.dao;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageEntity;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageVO;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
/** 消息持久化入口，保留既有内容检索 SQL。 @author lzl @since 2026/09/22 */
@Mapper
public interface BusinessMessageDao extends BaseMapper<BusinessMessageEntity> {
    /** 查询有效消息，SQL 固定创建时间降序。
     * @param page 分页控制 @param queryDTO 关键词、日期及接收者条件
     * @return 消息列表，数据库错误向调用方传播 */
    List<BusinessMessageVO> queryPage(Page<?> page, @Param("query") BusinessMessageQueryDTO queryDTO, @Param("employeeScope") ResolvedDataScope employeeScope);
}
