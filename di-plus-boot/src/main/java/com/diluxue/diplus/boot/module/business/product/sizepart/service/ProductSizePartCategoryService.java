package com.diluxue.diplus.boot.module.business.product.sizepart.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartCategoryVO;

import java.util.List;

/**
 * 尺寸部位分类树业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductSizePartCategoryService extends IService<ProductSizePartCategoryEntity> {

    /**
     * 查询无虚拟根完整尺寸部位分类树（附尺码组名称与正背面图元数据，支持关键字定位）。
     *
     * @param keyword 可选定位关键字
     * @return 顶级分类节点树列表
     */
    List<ProductSizePartCategoryVO> queryTree(String keyword);

    /**
     * 查询单条尺寸部位分类详情（附尺码组名称、基准尺码与正背面图元数据）。
     *
     * @param id 分类主键 ID
     * @return 分类详情视图
     */
    ProductSizePartCategoryVO queryDetail(Long id);

    /**
     * 新建尺寸部位分类（留空发 ZC 码，校验启用尺码组与正背面图防盗绑）。
     *
     * @param input 新增请求参数
     * @return 新建分类雪花主键 ID
     */
    Long create(ProductSizePartCategoryAddDTO input);

    /**
     * 编辑尺寸部位分类（更换或清空尺码组时按 D01 校验权限后事务清空基准尺码与分类尺码明细）。
     *
     * @param input 编辑请求参数
     */
    void update(ProductSizePartCategoryUpdateDTO input);

    /**
     * 同级上移或下移调整尺寸部位分类排序号。
     *
     * @param input 调序请求参数
     */
    void sort(ProductSizePartCategoryOrderMoveDTO input);

    /**
     * 跨级子树移动尺寸部位分类至目标上级（防环、同名校验、排目标末尾）。
     *
     * @param input 移动请求参数
     */
    void move(ProductSizePartCategoryActionDTO.Move input);

    /**
     * 单条逻辑删除尺寸部位分类（锁检无未删除子分类且无归属未删除尺寸部位）。
     *
     * @param input 单条删除定位参数
     */
    void delete(ProductSizePartCategoryActionDTO input);

    /**
     * 分页查询指定尺寸部位分类的受控变更摘要日志。
     *
     * @param id    分类主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductSizePartCategoryLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
