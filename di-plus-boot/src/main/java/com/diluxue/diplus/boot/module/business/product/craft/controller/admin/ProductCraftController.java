package com.diluxue.diplus.boot.module.business.product.craft.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftAddDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.ProductCraftUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.query.ProductCraftQueryDTO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftExcelVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftLogVO;
import com.diluxue.diplus.boot.module.business.product.craft.domain.vo.ProductCraftVO;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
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

import java.io.IOException;
import java.util.List;

/**
 * 工艺说明管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/craft}，包含受保护图片/附件流式预览与下载端点。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·工艺说明")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/craft")
public class ProductCraftController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "工艺说明_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "工艺说明";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProductCraftService productCraftService;

    /**
     * 分页查询工艺说明列表（选中分类自动展开子孙分类）。
     *
     * <p>执行流程：步骤一 -> 校验查询权与筛选参数 -> 步骤二 -> 委托服务层执行分页查询并返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 工艺说明分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_QUERY, type = "admin")
    @Operation(summary = "分页查询工艺说明")
    public ResponseDTO<PageResult<ProductCraftVO>> queryPage(@Valid @ModelAttribute ProductCraftQueryDTO query) {
        return ResponseDTO.ok(productCraftService.queryPage(query));
    }

    /**
     * 查询单条工艺说明详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层查询详情并返回。</p>
     *
     * @param id 工艺说明主键 ID
     * @return 工艺说明详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明详情")
    public ResponseDTO<ProductCraftVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(productCraftService.queryDetail(id));
    }

    /**
     * 新建工艺说明。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层建档并返回主键 ID。</p>
     *
     * @param input 新增请求参数
     * @return 新建记录的雪花主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_CREATE, type = "admin")
    @Operation(summary = "新建工艺说明")
    public ResponseDTO<Long> create(@Valid @RequestBody ProductCraftAddDTO input) {
        return ResponseDTO.ok(productCraftService.create(input));
    }

    /**
     * 编辑工艺说明。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层差异更新。</p>
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_UPDATE, type = "admin")
    @Operation(summary = "编辑工艺说明")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductCraftUpdateDTO input) {
        productCraftService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量逻辑删除工艺说明。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与带版本定位列表 -> 步骤二 -> 委托服务层核验版本并批量软删。</p>
     *
     * @param input 带版本批量定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_DELETE, type = "admin")
    @Operation(summary = "删除工艺说明")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductCraftBatchVersionDTO input) {
        productCraftService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 流式读取工艺说明受保护图片或附件（支持 {@code ?download=true} 附件下载）。
     *
     * <p>执行流程：步骤一 -> 校验工艺说明查询权 -> 步骤二 -> 委托服务层校验草稿归属或字段查看权后输出文件流。</p>
     *
     * @param fileId   公共文件主键 ID
     * @param download 是否以附件下载头返回
     * @param response HTTP 响应对象
     * @throws IOException 流写入失败时抛出
     */
    @GetMapping("/files/{fileId}/content")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_QUERY, type = "admin")
    @Operation(summary = "流式读取工艺说明受保护文件")
    public void previewFile(@PathVariable Long fileId,
                           @RequestParam(defaultValue = "false") boolean download,
                           HttpServletResponse response) throws IOException {
        productCraftService.streamFile(fileId, download, response);
    }

    /**
     * 跨页全量导出工艺说明（上限 10,000 行，不含二进制图片与附件原文件）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与筛选条件 -> 步骤二 -> 委托服务查数 ->
     * 步骤三 -> 调用 ExcelUtil 按字段查看权裁剪列并输出工作簿。</p>
     *
     * @param query    筛选与排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_EXPORT, type = "admin")
    @Operation(summary = "导出工艺说明")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ProductCraftQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 委托服务层按非分页筛选条件查询并组装受控工艺说明导出行
        List<ProductCraftExcelVO> rows = productCraftService.queryExport(query);
        // 拼接上海时区业务日期导出文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 交由 ExcelUtil 按字段查看权裁剪列并输出工作簿
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProductCraftExcelVO.class, rows);
    }

    /**
     * 查询工艺说明下拉选项列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项。</p>
     *
     * @return 工艺说明下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        return ResponseDTO.ok(productCraftService.queryOptions());
    }

    /**
     * 分页查询指定工艺说明的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层强制绑定业务类型 104 查询受控摘要。</p>
     *
     * @param id    工艺说明主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_CRAFT_LOG_QUERY, type = "admin")
    @Operation(summary = "查询工艺说明变更记录")
    public ResponseDTO<PageResult<ProductCraftLogVO>> queryLogs(@PathVariable Long id,
                                                                @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        return ResponseDTO.ok(productCraftService.queryLogs(id, query));
    }
}
