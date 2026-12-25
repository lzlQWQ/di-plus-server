package com.diluxue.diplus.boot.module.business.product.suitpart.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.query.ProductSuitPartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.entity.ProductSuitPartEntity;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartExcelVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartLogVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;

import java.util.List;

/**
 * 套装部位档案业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductSuitPartService extends IService<ProductSuitPartEntity> {

    /**
     * 分页查询套装部位档案列表。
     *
     * @param query 分页与筛选查询参数
     * @return 套装部位分页视图结果
     */
    PageResult<ProductSuitPartVO> queryPage(ProductSuitPartQueryDTO query);

    /**
     * 查询单条套装部位档案详情。
     *
     * @param id 套装部位主键 ID
     * @return 套装部位详情视图
     */
    ProductSuitPartVO queryDetail(Long id);

    /**
     * 新建套装部位档案（编码留空自动发 SP 码并锁定，手填编码全局唯一）。
     *
     * @param input 新增请求参数
     * @return 新建记录的雪花主键 ID
     */
    Long create(ProductSuitPartAddDTO input);

    /**
     * 编辑套装部位档案（自动编码锁码、字段权限差异合并与乐观锁更新）。
     *
     * @param input 编辑请求参数
     */
    void update(ProductSuitPartUpdateDTO input);

    /**
     * 单条或批量带版本逻辑删除套装部位档案（任一记录不存在或版本冲突整批拒绝）。
     *
     * @param input 带版本定位列表
     */
    void delete(ProductSuitPartBatchVersionDTO input);

    /**
     * 按当前筛选与排序条件跨页全量查询导出数据（上限 10,000 行）。
     *
     * @param query 筛选与排序参数
     * @return 受控导出模型列表
     */
    List<ProductSuitPartExcelVO> queryExport(ProductSuitPartQueryDTO query);

    /**
     * 查询套装部位下拉选项列表（按字段查看权安全拼接标签，均无权回退主键 ID）。
     *
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 分页查询指定套装部位的受控变更摘要日志。
     *
     * @param id    套装部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductSuitPartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
