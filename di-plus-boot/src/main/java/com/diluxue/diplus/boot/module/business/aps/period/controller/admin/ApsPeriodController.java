package com.diluxue.diplus.boot.module.business.aps.period.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodActionDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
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
import java.util.Map;

/**
 * 排产档案生产周期管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/aps/period}，统一承接主档增改删查、启禁用流转、周期明细与子流程参数查询及保存、
 * 供生产订单选方案复用的 {@code /{id}/rows?forOrder=true}、节点列表导出及两类明细动态列工作簿导出与草稿导入预览。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "排产档案·生产周期")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/aps/period")
public class ApsPeriodController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "生产周期节点_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "周期节点";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ApsPeriodService apsPeriodService;
    private final PageWorkbook rowWorkbook;

    /**
     * 分页查询生产周期主档列表。
     *
     * <p>执行流程：接收查询参数 -> 委托服务层按数据范围、动态字段与表头筛选分页 -> 包装统一响应返回。</p>
     *
     * @param query 分页与筛选参数
     * @return 生产周期分页视图结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ApsPeriodEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "分页查询生产周期")
    public ResponseDTO<PageResult<ApsPeriodVO>> queryPage(@Valid @ModelAttribute ApsPeriodQueryDTO query) {
        // 调用服务层执行受控分页查询
        return ResponseDTO.ok(apsPeriodService.queryPage(query));
    }

    /**
     * 查询单条生产周期主档详情。
     *
     * <p>执行流程：接收周期主键 -> 委托服务层按范围与字段权限装配详情 -> 包装统一响应返回。</p>
     *
     * @param id 生产周期主键 ID
     * @return 生产周期详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ApsPeriodEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产周期详情")
    public ResponseDTO<ApsPeriodVO> queryDetail(@PathVariable Long id) {
        // 调用服务层查询单条受控详情
        return ResponseDTO.ok(apsPeriodService.queryDetail(id));
    }

    /**
     * 查询生产周期下拉候选选项。
     *
     * <p>执行流程：接收候选过滤参数 -> 委托服务层按订单类型、启用态与范围查询选项 -> 包装统一响应返回。</p>
     *
     * @param query 候选查询参数（支持 {@code name}、{@code orderType}、{@code onlyEnabled}）
     * @return 下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ApsPeriodEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产周期下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@Validated(PageParam.Filter.class) @ModelAttribute ApsPeriodQueryDTO query) {
        // 调用服务层查询裁剪后的下拉候选
        return ResponseDTO.ok(apsPeriodService.queryOptions(query));
    }

    /**
     * 新建生产周期主档并按流程全序初始化周期参数行。
     *
     * <p>执行流程：接收并校验新增请求体 -> 委托服务层事务建档与初始化参数 -> 返回新建主键 ID。</p>
     *
     * @param input 新增请求参数
     * @return 新建生产周期主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsPeriodEntity.PERM_ADD, type = "admin")
    @Operation(summary = "新建生产周期")
    public ResponseDTO<Long> create(@Valid @RequestBody ApsPeriodAddDTO input) {
        // 委托服务层创建生产周期并返回主键
        return ResponseDTO.ok(apsPeriodService.create(input));
    }

    /**
     * 编辑生产周期主档（差异更新标量与款号分类）。
     *
     * <p>执行流程：接收并校验编辑请求体 -> 委托服务层校验启用状态、版本与差异落库 -> 返回空成功响应。</p>
     *
     * @param input 编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsPeriodEntity.PERM_UPDATE, type = "admin")
    @Operation(summary = "编辑生产周期")
    public ResponseDTO<Void> update(@Valid @RequestBody ApsPeriodUpdateDTO input) {
        // 委托服务层执行主档差异更新
        apsPeriodService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量逻辑删除生产周期主档。
     *
     * <p>执行流程：按删除分组校验配对列表 -> 委托服务层锁行复核订单引用并逻辑删除 -> 返回空成功响应。</p>
     *
     * @param input 批量删除定位与版本号配对参数
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ApsPeriodEntity.PERM_DELETE, type = "admin")
    @Operation(summary = "删除生产周期")
    public ResponseDTO<Void> delete(@Validated(ApsPeriodActionDTO.Delete.class) @RequestBody ApsPeriodActionDTO input) {
        // 委托服务层执行批量引用检查与删除
        apsPeriodService.delete(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定生产周期的节点明细与子流程参数（含父版本与流程版本；{@code forOrder=true} 时返回订单候选投影）。
     *
     * <p>执行流程：将路径周期主键绑定到查询对象 -> 委托服务层计算或执行订单选方案完整授权校验 -> 返回视图。</p>
     *
     * @param id    生产周期主键 ID
     * @param query 可选节点筛选条件或 {@code forOrder=true}
     * @return 周期明细及版本视图对象
     */
    @GetMapping("/{id}/rows")
    @SaCheckPermission(value = ApsPeriodEntity.PERM_QUERY, type = "admin")
    @Operation(summary = "查询生产周期节点列表")
    public ResponseDTO<ApsPeriodVO> queryRows(@PathVariable Long id,
                                              @Validated(PageParam.Filter.class) @ModelAttribute ApsPeriodQueryDTO query) {
        // 归一查询参数对象并将路径主键写入周期 ID
        ApsPeriodQueryDTO bound = query == null ? new ApsPeriodQueryDTO() : query;
        bound.setPeriodId(id);
        // 调用服务层查询明细或委托订单选方案投影
        return ResponseDTO.ok(apsPeriodService.queryRows(bound));
    }

    /**
     * 保存周期节点参数及类型 7 子流程子节点参数（服务层按实际变动行与子项精确复核对应操作权与字段修改权）。
     *
     * <p>执行流程：按行保存分组校验入参 -> 委托服务层核对启用状态、双版本与权限后保存 -> 返回空成功响应。</p>
     *
     * @param input 周期行与子节点参数保存入参
     * @return 空成功响应
     */
    @PutMapping("/rows")
    @RepeatSubmit
    @SaCheckPermission(
            value = {ApsPeriodEntity.PERM_ROW_UPDATE, ApsPeriodEntity.PERM_CHILD_UPDATE},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "保存生产周期节点与子节点参数")
    public ResponseDTO<Void> updateRows(@Validated(ApsPeriodActionDTO.SaveRows.class) @RequestBody ApsPeriodActionDTO input) {
        // 委托服务层事务保存周期行、子节点参数与动态列
        apsPeriodService.saveRows(input);
        return ResponseDTO.ok();
    }

    /**
     * 切换生产周期启禁用状态（服务层按目标状态分别校验启用/停用操作权与 {@code disabledFlag} 修改权）。
     *
     * <p>执行流程：按启禁用分组校验原状态、目标状态与版本 -> 委托服务层条件更新 -> 返回空成功响应。</p>
     *
     * @param input 启禁用状态流转入参
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(
            value = {ApsPeriodEntity.PERM_ENABLE, ApsPeriodEntity.PERM_DISABLE},
            mode = SaMode.OR,
            type = "admin"
    )
    @Operation(summary = "启用或停用生产周期")
    public ResponseDTO<Void> updateStatus(
            @Validated(ApsPeriodActionDTO.ChangeStatus.class) @RequestBody ApsPeriodActionDTO input) {
        // 委托服务层执行带前置状态和版本号的条件状态切换
        apsPeriodService.changeStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 导出指定生产周期当前筛选条件下的节点列表（基于完整结构计算后筛选，上限 10,000 行）。
     *
     * <p>执行流程：调用服务层按完整筛选条件查询导出行 -> 组装含当日日期的导出文件名 -> 交由 ExcelUtil 裁剪并写出文件流。</p>
     *
     * @param query    筛选参数（须带 {@code periodId}）
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ApsPeriodEntity.PERM_EXPORT, type = "admin")
    @Operation(summary = "导出生产周期节点列表")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute ApsPeriodQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 查询基于完整结构计算后的全量筛选导出数据
        List<ApsPeriodExcelVO> rows = apsPeriodService.queryExport(query);
        // 生成符合平台日期格式的导出文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 委托统一导出工具按字段查看权裁剪列并写出响应流
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ApsPeriodExcelVO.class, rows);
    }

    /**
     * 导出当前生产周期指定明细分组的已保存动态列工作簿（支持 rows、children）。
     *
     * <p>执行流程：查询已落库的周期明细工作簿详情 -> 委托 PageWorkbook 校验分组与权限后导出 xlsx 文件流。</p>
     *
     * @param id       生产周期主键 ID
     * @param section  明细分组编码（{@code rows} 或 {@code children}）
     * @param response HTTP 下载响应
     * @throws IOException 响应流写出失败时抛出
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {ApsPeriodEntity.PERM_QUERY, ApsPeriodEntity.PERM_EXPORT}, mode = SaMode.AND, type = "admin")
    @Operation(summary = "导出当前生产周期明细动态列")
    public void exportRowFields(@PathVariable Long id,
                                @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        // 读取当前周期已落库的明细分组与动态列详情
        ApsPeriodVO detail = apsPeriodService.queryWorkbookDetail(id);
        // 委托平台工作簿工具导出指定分组的明细动态列
        rowWorkbook.exportRows(PageModule.apsPeriod, section, detail, detail.getVersion(), response);
    }

    /**
     * 预览当前生产周期明细动态列工作簿导入补丁（仅返回草稿补丁，由原页面保存生效）。
     *
     * <p>执行流程：查询当前周期工作簿详情 -> 委托 PageWorkbook 解析并校验工作簿文件 -> 返回草稿补丁映射。</p>
     *
     * @param id      生产周期主键 ID
     * @param section 明细分组编码（{@code rows} 或 {@code children}）
     * @param file    上传的 xlsx 工作簿文件
     * @return 按明细主键索引的动态列草稿补丁
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(
            value = {ApsPeriodEntity.PERM_QUERY, ApsPeriodEntity.PERM_IMPORT, ApsPeriodEntity.PERM_UPDATE},
            mode = SaMode.AND,
            type = "admin"
    )
    @OperateLog(recordResponseData = false)
    @Operation(summary = "预览生产周期明细动态列导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id,
            @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        // 读取当前周期已落库的明细分组详情（禁用态在服务层拦截导入预览）
        ApsPeriodVO detail = apsPeriodService.queryWorkbookDetail(id, true);
        // 委托平台工作簿工具解析并返回草稿补丁
        return ResponseDTO.ok(rowWorkbook.previewRows(PageModule.apsPeriod, section, detail, detail.getVersion(), file));
    }
}
