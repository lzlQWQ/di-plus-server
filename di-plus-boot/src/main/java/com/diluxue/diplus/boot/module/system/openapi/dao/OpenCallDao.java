package com.diluxue.diplus.boot.module.system.openapi.dao;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.OpenCall;
import com.diluxue.diplus.boot.module.system.openapi.domain.dto.query.OpenCallQueryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 跨应用与员工档案读取调用摘要，禁止关联应用密钥和请求正文。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Mapper
public interface OpenCallDao {
    /**
     * 筛选与排序使用同一组授权表达式，员工范围仅影响姓名，不删除历史调用。
     *
     * @param page 表头校验通过后的分页边界
     * @param query 精确条件和已授权表头
     * @param employeeScope 执行人姓名的可读范围，空值拒绝关联员工
     * @param seeCode 具备结果码查看权时才区分待确认和失败
     * @return 请求页的日志摘要，查询异常向上抛出
     */
    List<OpenCall> queryPage(Page<OpenCall> page, @Param("query") OpenCallQueryDTO query,
                            @Param("employeeScope") ResolvedDataScope employeeScope, @Param("seeCode") boolean seeCode);
}
