package com.diluxue.diplus.boot.module.business.product.suitpart.controller.admin;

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
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartAddDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartBatchVersionDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.ProductSuitPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.query.ProductSuitPartQueryDTO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartExcelVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartLogVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.vo.ProductSuitPartVO;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.ProductSuitPartService;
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
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 套装部位档案管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/product/suit-part}，仅负责参数校验、鉴权、防重、操作审计与响应组装。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "产品档案·套装部位档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/product/suit-part")
public class ProductSuitPartController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "套装部位档案_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "套装部位档案";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProductSuitPartService productSuitPartService;

    /**
     * 分页查询套装部位档案列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权与分页筛选参数 -> 步骤二 -> 委托服务层执行分页查询并返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 套装部位分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_QUERY, type = "admin")
    @Operation(summary = "分页查询套装部位档案")
    public ResponseDTO<PageResult<ProductSuitPartVO>> queryPage(@Valid @ModelAttribute ProductSuitPartQueryDTO query) {
        // 委托服务层执行无数据权限全量分页与表头筛选排序
        return ResponseDTO.ok(productSuitPartService.queryPage(query));
    }

    /**
     * 查询单条套装部位档案详情。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按主键查询详情并返回。</p>
     *
     * @param id 套装部位主键 ID
     * @return 套装部位详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_QUERY, type = "admin")
    @Operation(summary = "查询套装部位档案详情")
    public ResponseDTO<ProductSuitPartVO> queryDetail(@PathVariable Long id) {
        // 委托服务层查询详情并按字段查看权裁剪
        return ResponseDTO.ok(productSuitPartService.queryDetail(id));
    }

    /**
     * 新建套装部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权与入参 -> 步骤二 -> 委托服务层留空发 SP 码落库并返回主键 ID。</p>
     *
     * @param input 新增请求参数
     * @return 新建记录的雪花主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_CREATE, type = "admin")
    @Operation(summary = "新建套装部位档案")
    public ResponseDTO<Long> create(@Valid @RequestBody ProductSuitPartAddDTO input) {
        // 委托服务层完成留空发 SP 码、全局唯一校验与落库
        return ResponseDTO.ok(productSuitPartService.create(input));
    }

    /**
     * 编辑套装部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权与定位版本 -> 步骤二 -> 委托服务层差异更新并返回空成功响应。</p>
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_UPDATE, type = "admin")
    @Operation(summary = "编辑套装部位档案")
    public ResponseDTO<Void> update(@Valid @RequestBody ProductSuitPartUpdateDTO input) {
        // 委托服务层锁行合并受控差异字段并带乐观锁更新
        productSuitPartService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 单条或批量逻辑删除套装部位档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权与带版本定位列表 -> 步骤二 -> 委托服务层锁行核验版本并批量软删。</p>
     *
     * @param input 带版本批量定位参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_DELETE, type = "admin")
    @Operation(summary = "删除套装部位档案")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProductSuitPartBatchVersionDTO input) {
        // 委托服务层按主键升序锁行核验版本后批量逻辑删除
        productSuitPartService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 按当前筛选与排序条件跨页全量导出套装部位档案（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权与筛选条件 -> 步骤二 -> 委托服务查数并格式化时间 ->
     * 步骤三 -> 调用 ExcelUtil 按字段查看权裁剪列并输出工作簿。</p>
     *
     * @param query    筛选与排序参数
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_EXPORT, type = "admin")
    @Operation(summary = "导出套装部位档案")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ProductSuitPartQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层核验非空与 10,000 行上限并组装受控导出行
        List<ProductSuitPartExcelVO> rows = productSuitPartService.queryExport(query);
        // 拼接上海时区业务日期文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 由 ExcelUtil 在开流前同步裁剪无查看权列（无可见列返回 30005）
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProductSuitPartExcelVO.class, rows);
    }

    /**
     * 查询套装部位下拉选项列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权 -> 步骤二 -> 委托服务层按字段查看权组装防泄露选项。</p>
     *
     * @return 套装部位下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_QUERY, type = "admin")
    @Operation(summary = "查询套装部位下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions() {
        // 委托服务层仅拼接有权查看的编码与名称，均无权回退主键 ID
        return ResponseDTO.ok(productSuitPartService.queryOptions());
    }

    /**
     * 分页查询指定套装部位的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权 -> 步骤二 -> 委托服务层强制绑定业务类型 102 查询受控摘要。</p>
     *
     * @param id    套装部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProductArchiveEnums.PERM_SUIT_PART_LOG_QUERY, type = "admin")
    @Operation(summary = "查询套装部位变更记录")
    public ResponseDTO<PageResult<ProductSuitPartLogVO>> queryLogs(@PathVariable Long id,
                                                                   @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 委托服务层强制绑定业务类型 102 与路径主键返回安全变更摘要
        return ResponseDTO.ok(productSuitPartService.queryLogs(id, query));
    }
}
