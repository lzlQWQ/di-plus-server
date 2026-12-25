package com.diluxue.diplus.boot.module.business.product.sizepart.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartActionDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartImportDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.ProductSizePartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query.ProductSizePartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartExcelVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartLogVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartMatrixVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo.ProductSizePartVO;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartImporter;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 尺寸部位档案管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/size-part}，承载汇总分页、单分类动态尺码矩阵、整分类原子保存、
 * 调序、启停、跨分类移动、独立删除、受保护测量图流式读取、13 列同步导入与动态尺码列导出。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·尺寸部位档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/size-part")
public class ProductSizePartController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "尺寸部位档案_";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProductSizePartService productSizePartService;
    private final ProductSizePartImporter productSizePartImporter;

    /**
     * 汇总分页查询尺寸部位档案列表（未选定具体分类时使用）。
     *
     * <p>执行流程：步骤一 -> 校验查询权与分页参数 -> 步骤二 -> 委托服务层执行汇总分页查询并返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 尺寸部位分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_QUERY, type = "admin")
    @Operation(summary = "汇总分页查询尺寸部位档案")
    public ResponseDTO<PageResult<ProductSizePartVO>> queryPage(@Valid @ModelAttribute ProductSizePartQueryDTO query) {
        return ResponseDTO.ok(productSizePartService.queryPage(query));
    }

    /**
     * 查询单分类动态尺码矩阵（返回分类配置、有序启用尺码列及部位行与尺码明细）。
     *
     * <p>执行流程：步骤一 -> 校验查询权与 categoryId 参数 -> 步骤二 -> 委托服务层返回动态矩阵视图。</p>
     *
     * @param categoryId 所属尺寸部位分类 ID（必填）
     * @param query      可选筛选参数
     * @return 动态尺码矩阵视图
     */
    @GetMapping("/matrix")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位动态尺码矩阵")
    public ResponseDTO<ProductSizePartMatrixVO> queryMatrix(@RequestParam Long categoryId,
                                                            @Validated(PageParam.Filter.class) @ModelAttribute ProductSizePartQueryDTO query) {
        // 委托服务层按指定分类与非分页筛选条件组装动态尺码矩阵
        return ResponseDTO.ok(productSizePartService.queryMatrix(categoryId, query));
    }

    /**
     * 整分类矩阵单事务原子保存（按实际提交的增/改/删及分类配置变动在服务层精确鉴权）。
     *
     * <p>执行流程：步骤一 -> 校验防重、至少具备一项写权限及基础入参 -> 步骤二 -> 委托服务层单事务原子落库。</p>
     *
     * @param input 整分类批量保存请求参数
     * @return 空成功响应
     */
    @PutMapping("/batch")
    @RepeatSubmit
    @SaCheckPermission(
            value = {
                    ProductArchiveEnums.PERM_SIZE_PART_CREATE,
                    ProductArchiveEnums.PERM_SIZE_PART_UPDATE,
                    ProductArchiveEnums.PERM_SIZE_PART_DELETE,
                    ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_UPDATE
            },
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "整分类原子保存尺寸部位矩阵")
    public ResponseDTO<Void> batchSave(@Valid @RequestBody ProductSizePartBatchSaveDTO input) {
        productSizePartService.saveBatch(input);
        return ResponseDTO.ok();
    }

    /**
     * 同分类内上移或下移调整尺寸部位排序。
     *
     * <p>执行流程：步骤一 -> 校验防重、排序权与入参 -> 步骤二 -> 委托服务层原子重排。</p>
     *
     * @param input 调序请求参数
     * @return 空成功响应
     */
    @PutMapping("/sort")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_SORT, type = "admin")
    @Operation(summary = "调整尺寸部位排序")
    public ResponseDTO<Void> updateSort(@Valid @RequestBody ProductSizePartOrderMoveDTO input) {
        productSizePartService.sort(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量启停尺寸部位档案（服务层按目标状态二次精确鉴权 enable/disable 与 status 修改权）。
     *
     * <p>执行流程：步骤一 -> 校验防重与启停权限之一 -> 步骤二 -> 委托服务层按前置状态与版本批量条件更新。</p>
     *
     * @param input 批量启停请求参数
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(
            value = {ProductArchiveEnums.PERM_SIZE_PART_ENABLE, ProductArchiveEnums.PERM_SIZE_PART_DISABLE},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "批量启停尺寸部位档案")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody ProductSizePartActionDTO.Status input) {
        productSizePartService.updateStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量带版本跨分类移动尺寸部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、移动权与入参 -> 步骤二 -> 委托服务层核验版本、编码唯一及异组清空权限后移动。</p>
     *
     * @param input 跨分类移动请求参数
     * @return 空成功响应
     */
    @PutMapping("/move")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_MOVE, type = "admin")
    @Operation(summary = "跨分类移动尺寸部位档案")
    public ResponseDTO<Void> updateMove(@Valid @RequestBody ProductSizePartActionDTO.Move input) {
        productSizePartService.move(input);
        return ResponseDTO.ok();
    }

    /**
     * 汇总列表独立批量删除尺寸部位档案（与整分类保存复用统一内部删除逻辑）。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与带版本定位列表 -> 步骤二 -> 委托服务层级联软删。</p>
     *
     * @param input 带版本批量定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_DELETE, type = "admin")
    @Operation(summary = "删除尺寸部位档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductSizePartActionDTO input) {
        productSizePartService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 流式读取尺寸部位分类正背面测量示意图或部位测量图（支持 {@code ?download=true} 下载）。
     *
     * <p>执行流程：步骤一 -> 校验分类或部位查询权之一 -> 步骤二 -> 委托服务层精确核验归属与字段查看权后输出文件流。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载头返回
     * @param response HTTP 响应对象
     * @throws IOException 流写入失败时抛出
     */
    @GetMapping("/files/{fileId}/content")
    @SaCheckPermission(
            value = {ProductArchiveEnums.PERM_SIZE_PART_CATEGORY_QUERY, ProductArchiveEnums.PERM_SIZE_PART_QUERY},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "流式读取尺寸部位受保护测量图")
    public void previewFile(@PathVariable Long fileId,
                           @RequestParam(defaultValue = "false") boolean download,
                           HttpServletResponse response) throws IOException {
        productSizePartService.streamFile(fileId, download, response);
    }

    /**
     * 下载尺寸部位档案 13 列标准导入模板。
     *
     * <p>执行流程：步骤一 -> 校验导入权 -> 步骤二 -> 委托公共导入器生成并写出标准 Excel 模板。</p>
     *
     * @param response HTTP 下载响应
     * @throws IOException 响应写入失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_IMPORT, type = "admin")
    @Operation(summary = "下载尺寸部位导入模板")
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        productSizePartImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 执行尺寸部位 13 列同步仅新增导入（1–1,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器解析、全批校验并在零错误时单事务落库。</p>
     *
     * @param file 上传的 Excel 文件
     * @return 导入校验与保存结果
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_IMPORT, type = "admin")
    @Operation(summary = "从 Excel 导入尺寸部位档案")
    public ResponseDTO<ExcelImportResultVO<ProductSizePartImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseDTO.ok(productSizePartImporter.importExcel(file));
    }

    /**
     * 修正错误行后全量重传 JSON 执行尺寸部位同步仅新增导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权 -> 步骤二 -> 委托导入器复验全批并在零错误时单事务落库。</p>
     *
     * @param request 全量导入行请求
     * @return 导入校验与保存结果
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_IMPORT, type = "admin")
    @Operation(summary = "修正重传导入尺寸部位档案")
    public ResponseDTO<ExcelImportResultVO<ProductSizePartImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<ProductSizePartImportDTO> request) {
        return ResponseDTO.ok(productSizePartImporter.importRows(request));
    }

    /**
     * 跨页全量导出尺寸部位档案（上限 10,000 行；选中绑定尺码组的分类且有权时追加动态尺码列）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与筛选条件 -> 步骤二 -> 服务层组装受控固定行与已鉴权动态尺码列 ->
     * 步骤三 -> 调用 ExcelUtil.exportExcelWithDynamicColumns 同步裁剪固定列并写出工作簿。</p>
     *
     * @param query    筛选与排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_EXPORT, type = "admin")
    @Operation(summary = "导出尺寸部位档案")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ProductSizePartQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 委托服务层按非分页筛选条件查询受控固定列与动态尺码列导出数据包
        ProductSizePartService.ExportData exportData = productSizePartService.queryExportData(query);
        // 拼接上海时区业务日期导出文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 交由 ExcelUtil 同步裁剪无查看权固定列并追加动态尺码列写出工作簿
        ExcelUtil.exportExcelWithDynamicColumns(
                response, fileName, ProductSizePartExcelVO.class, exportData.rows(), exportData.dynamicColumns());
    }

    /**
     * 查询尺寸部位下拉选项列表（可选按分类过滤启用状态部位）。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项。</p>
     *
     * @param categoryId 可选所属分类 ID
     * @return 尺寸部位下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) Long categoryId) {
        return ResponseDTO.ok(productSizePartService.queryOptions(categoryId));
    }

    /**
     * 分页查询指定尺寸部位的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层强制绑定业务类型 106 查询受控摘要。</p>
     *
     * @param id    尺寸部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SIZE_PART_LOG_QUERY, type = "admin")
    @Operation(summary = "查询尺寸部位变更记录")
    public ResponseDTO<PageResult<ProductSizePartLogVO>> queryLogs(@PathVariable Long id,
                                                                   @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(productSizePartService.queryLogs(id, query));
    }
}
