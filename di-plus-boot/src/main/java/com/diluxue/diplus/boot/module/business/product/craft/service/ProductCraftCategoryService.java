package com.diluxue.diplus.boot.module.business.product.craft.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftCategoryVO;

import java.util.List;

/**
 * 工艺说明分类树业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductCraftCategoryService extends IService<ProductCraftCategoryEntity> {

    /**
     * 查询无虚拟根完整工艺说明分类树（支持按有权查看的编码/名称关键字定位）。
     *
     * @param keyword 可选关键字
     * @return 顶级分类节点树列表
     */
    List<ProductCraftCategoryVO> queryTree(String keyword);

    /**
     * 查询单条工艺说明分类详情。
     *
     * @param id 分类主键 ID
     * @return 分类详情视图
     */
    ProductCraftCategoryVO queryDetail(Long id);

    /**
     * 新建工艺说明分类（编码留空自动发 CF 码，编码全局唯一、同级名称唯一）。
     *
     * @param input 新增请求参数
     * @return 新建分类雪花主键 ID
     */
    Long create(ProductCraftCategoryAddDTO input);

    /**
     * 编辑工艺说明分类（差异更新、自动编码锁码与乐观锁）。
     *
     * @param input 编辑请求参数
     */
    void update(ProductCraftCategoryUpdateDTO input);

    /**
     * 同级上移或下移调整分类排序号（撞号按最小连续行段重排）。
     *
     * @param input 调序请求参数
     */
    void sort(ProductCraftCategoryOrderMoveDTO input);

    /**
     * 跨级子树移动分类至目标上级（禁移入原上级、自身或子孙，移入后排目标末尾）。
     *
     * @param input 移动请求参数
     */
    void move(ProductCraftCategoryActionDTO.Move input);

    /**
     * 单条逻辑删除工艺说明分类（锁内核验无未删除子分类且无归属未删除工艺说明）。
     *
     * @param input 单条删除定位参数
     */
    void delete(ProductCraftCategoryActionDTO input);

    /**
     * 分页查询指定工艺说明分类的受控变更摘要日志。
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductCraftCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 收集指定工艺说明分类及其全部未删除子孙分类主键列表（含自身）。
     *
     * @param categoryId 分类主键 ID
     * @return 自身与全部子孙分类主键列表
     */
    List<Long> listSelfAndDescendantIds(Long categoryId);
}
