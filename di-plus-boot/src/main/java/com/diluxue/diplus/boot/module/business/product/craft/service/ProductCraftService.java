package com.diluxue.diplus.boot.module.business.product.craft.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.query.ProductCraftQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftExcelVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 工艺说明业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductCraftService extends IService<ProductCraftEntity> {

    /**
     * 分页查询工艺说明列表（选中分类自动展开含子孙分类）。
     *
     * @param query 分页与筛选参数
     * @return 工艺说明分页视图结果
     */
    PageResult<ProductCraftVO> queryPage(ProductCraftQueryDTO query);

    /**
     * 查询单条工艺说明详情（含受保护图片与附件元数据）。
     *
     * @param id 工艺说明主键 ID
     * @return 工艺说明详情视图
     */
    ProductCraftVO queryDetail(Long id);

    /**
     * 新建工艺说明（编码留空自动发 CR 码，校验受保护文件归属 craft/ 防跨记录盗绑）。
     *
     * @param input 新增请求参数
     * @return 新建记录的雪花主键 ID
     */
    Long create(ProductCraftAddDTO input);

    /**
     * 编辑工艺说明（自动编码锁码、字段权限差异合并与受保护文件防盗绑）。
     *
     * @param input 编辑请求参数
     */
    void update(ProductCraftUpdateDTO input);

    /**
     * 单条或批量带版本逻辑删除工艺说明。
     *
     * @param input 带版本定位列表
     */
    void delete(ProductCraftBatchVersionDTO input);

    /**
     * 经业务与字段权限校验后，通过 {@code IFileStorageService.openStream} 流式输出工艺说明受保护图片或附件。
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载头返回
     * @param response HTTP 响应对象
     * @throws IOException 流写入失败时抛出
     */
    void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException;

    /**
     * 按当前选中分类（含子孙）与筛选排序跨页全量查询导出数据（上限 10,000 行，不含原文件）。
     *
     * @param query 筛选与排序参数
     * @return 受控导出模型列表
     */
    List<ProductCraftExcelVO> queryExport(ProductCraftQueryDTO query);

    /**
     * 查询工艺说明下拉选项列表（按查看权安全拼接标签，均无权回退主键 ID）。
     *
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 分页查询指定工艺说明的受控变更摘要日志。
     *
     * @param id    工艺说明主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductCraftLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
