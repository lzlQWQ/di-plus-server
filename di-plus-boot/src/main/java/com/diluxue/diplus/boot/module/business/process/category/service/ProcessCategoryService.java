package com.diluxue.diplus.boot.module.business.process.category.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryLogVO;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;

import java.util.List;

/**
 * 工序分类树业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProcessCategoryService extends IService<ProcessCategoryEntity> {

    /**
     * 查询无虚拟根完整工序分类树（支持关键字定位，命中子树保留祖先路径）。
     *
     * @param keyword 可选关键字（按当前有权查看的编码与名称匹配）
     * @return 顶级分类节点列表（子节点挂载在 {@code children} 中）
     */
    List<ProcessCategoryVO> queryTree(String keyword);

    /**
     * 查询单条工序分类详情（含按来源权限与数据范围受控解析的关联名称）。
     *
     * @param id 工序分类主键 ID
     * @return 工序分类详情视图
     */
    ProcessCategoryVO queryDetail(Long id);

    /**
     * 新建工序分类节点（留空发 PC 码并锁定，校验款号全局独占与外部来源权限范围）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序分类主键 ID
     */
    Long create(ProcessCategoryAddDTO input);

    /**
     * 编辑工序分类节点（差异更新、自动编码锁定、防环校验、款号全局独占与不可见/停用历史关联保护）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ProcessCategoryUpdateDTO input);

    /**
     * 同级上移或下移调整工序分类排序号。
     *
     * @param input 调序请求参数
     */
    void moveOrder(ProcessCategoryOrderMoveDTO input);

    /**
     * 跨级子树移动工序分类至目标上级（防环校验，移入后默认排目标上级末尾）。
     *
     * @param input 子树移动请求参数
     */
    void move(ProcessCategoryMoveDTO input);

    /**
     * 单条逻辑删除工序分类（锁内核验无未删除子分类且无归属未删除工序）。
     *
     * @param input 单条删除定位参数
     */
    void delete(ProcessCategoryActionDTO input);

    /**
     * 分页查询指定工序分类的受控变更摘要日志（强制绑定业务类型 402 与路径主键）。
     *
     * @param id    工序分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProcessCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 收集指定工序分类及其全部未删除子孙分类的主键集合（含自身），供工序档案包含子分类查询复用。
     *
     * @param categoryId 目标工序分类主键 ID
     * @return 自身与全部未删除后代主键列表
     */
    List<Long> listSelfAndDescendantIds(Long categoryId);
}
