package com.diluxue.diplus.boot.module.business.product.sizepart.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.bo.ProductSizePartPreparedBO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query.ProductSizePartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartEntity;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 尺寸部位档案业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProductSizePartService extends IService<ProductSizePartEntity> {

    /**
     * 查询单条尺寸部位已保存记录，用于授权页面按钮。
     * @param id 主记录标识
     * @return 尺寸部位视图
     */
    ProductSizePartVO queryDetail(Long id);

    /**
     * 汇总分页查询尺寸部位档案（未选定具体分类时使用）。
     *
     * @param query 分页与筛选参数
     * @return 尺寸部位分页视图结果
     */
    PageResult<ProductSizePartVO> queryPage(ProductSizePartQueryDTO query);

    /**
     * 查询单分类动态尺码矩阵（含分类配置、有序启用尺码列及部位与尺码明细）。
     *
     * @param categoryId 所属尺寸部位分类 ID（必填）
     * @param query      可选筛选参数（编码、名称、状态）
     * @return 动态尺码矩阵视图
     */
    ProductSizePartMatrixVO queryMatrix(Long categoryId, ProductSizePartQueryDTO query);

    /**
     * 整分类矩阵单事务原子保存（分类基码/跳码配置 + 部位新增/修改/删除 + 尺码明细）。
     *
     * @param input 整分类批量保存请求参数
     */
    void saveBatch(ProductSizePartBatchSaveDTO input);

    /**
     * 同分类内上移或下移调整尺寸部位排序号。
     *
     * @param input 调序请求参数
     */
    void sort(ProductSizePartOrderMoveDTO input);

    /**
     * 单条或批量启停尺寸部位（精确二次鉴权 enable/disable 与 status 修改权，前置状态不符整批拒绝）。
     *
     * @param input 批量启停请求参数
     */
    void updateStatus(ProductSizePartActionDTO.Status input);

    /**
     * 单条或批量带版本跨分类移动尺寸部位（源/目标尺码组不同且存在非空明细时按 D01 校验 sizeValues 修改权后清空明细）。
     *
     * @param input 跨分类移动请求参数
     */
    void move(ProductSizePartActionDTO.Move input);

    /**
     * 汇总列表独立批量删除入口（与 {@link #saveBatch} 复用同一内部删除校验与级联软删逻辑）。
     *
     * @param input 带版本批量定位参数
     */
    void delete(ProductSizePartActionDTO input);

    /**
     * 经受保护目录、草稿上传人或分类正背面图/部位测量图字段查看权校验后流式输出文件。
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载头返回
     * @param response HTTP 响应对象
     * @throws IOException 流写入失败时抛出
     */
    void streamFile(Long fileId, boolean download, HttpServletResponse response) throws IOException;

    /**
     * 整批单事务保存 13 列同步导入准备对象（仅新增导入，任一失败整体回滚）。
     *
     * @param prepared 校验通过的导入准备对象列表
     */
    void saveImported(List<ProductSizePartPreparedBO> prepared);

    /**
     * 按当前筛选与排序条件组装跨页全量导出数据及已鉴权的动态尺码列清单。
     *
     * @param query 筛选与排序参数
     * @return 固定列与动态尺码列导出数据包
     */
    ExportData queryExportData(ProductSizePartQueryDTO query);

    /**
     * 查询尺寸部位下拉选项列表（可选按分类过滤启用状态部位）。
     *
     * @param categoryId 可选所属分类 ID
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Long categoryId);

    /**
     * 分页查询指定尺寸部位的受控变更摘要日志。
     *
     * @param id    尺寸部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProductSizePartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 尺寸部位受控导出数据包（固定受控行 + 业务层已鉴权动态尺码列）。
     *
     * @param rows           固定列导出模型列表
     * @param dynamicColumns 动态尺码列清单（无动态列时为空列表）
     * @author lzl
     * @since 2026/12/24
     */
    record ExportData(List<ProductSizePartExcelVO> rows, List<ExcelUtil.DynamicColumn> dynamicColumns) {
    }
}
