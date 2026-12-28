package com.diluxue.diplus.boot.module.business.partner.factory.controller.admin;

import com.diluxue.diplus.boot.module.system.design.PartnerRows;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerConfigurationVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.vo.PartnerLogVO;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryActionDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryExportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.query.PartnerFactoryQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryExcelVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryLineVO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryImporter;
import com.diluxue.diplus.boot.module.business.partner.factory.service.PartnerFactoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
 * 加工厂档案与生产线管理端控制器。
 *
 * <p>固定基址 {@code /admin/partner/factory}，身份恒定为 {@link PartnerArchiveEnum#FACTORY}，
 * 严禁客户端通过请求参数切换往来单位身份；控制器仅负责参数绑定、鉴权、防重与响应包装。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "往来单位·加工厂档案")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/partner/factory")
public class PartnerFactoryController {

    /** 加工厂当前页导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "加工厂档案_";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final PartnerFactoryService partnerFactoryService;
    private final PartnerArchiveService partnerArchiveService;
    private final PartnerFactoryImporter partnerFactoryImporter;

    /**
     * 读取加工厂档案入口生效配置与 26 列导入模板契约。
     *
     * <p>执行流程：步骤一 -> 校验加工厂查询权限 ->
     * 步骤二 -> 调用共用档案服务固定按 FACTORY 身份返回配置。</p>
     *
     * @return 加工厂档案生效配置视图
     */
    @GetMapping("/configuration")
    @SaCheckPermission(value = "partner:factory:query", type = "admin")
    @Operation(summary = "查询加工厂档案配置")
    public ResponseDTO<PartnerConfigurationVO> queryConfiguration() {
        // 固定传入加工厂身份与非分类入口标记，不暴露底层系统参数原文
        return ResponseDTO.ok(partnerArchiveService.queryConfiguration(PartnerArchiveEnum.FACTORY, false));
    }

    /**
     * 分页查询加工厂档案列表。
     *
     * <p>执行流程：步骤一 -> 校验查询权限与查询条件 ->
     * 步骤二 -> 委托加工厂服务执行同源分页查询与受控组装并返回结果。</p>
     *
     * @param query 分页、筛选与表头条件
     * @return 加工厂档案分页结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = "partner:factory:query", type = "admin")
    @Operation(summary = "分页查询加工厂档案")
    public ResponseDTO<PageResult<PartnerFactoryVO>> queryPage(@Valid @ModelAttribute PartnerFactoryQueryDTO query) {
        // 委托服务层执行表头校验、分类子树展开与关联字段按权补齐
        return ResponseDTO.ok(partnerFactoryService.queryPage(query));
    }

    /**
     * 查询单个加工厂档案详情。
     *
     * <p>执行流程：步骤一 -> 校验详情查看权限 ->
     * 步骤二 -> 委托加工厂服务按主键查询有效工厂详情并返回。</p>
     *
     * @param id 加工厂档案主键 ID
     * @return 加工厂详情视图
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = "partner:factory:detail", type = "admin")
    @Operation(summary = "查询加工厂档案详情")
    public ResponseDTO<PartnerFactoryVO> queryDetail(@PathVariable Long id) {
        // 委托服务层校验身份归属并按字段查看权限裁剪敏感联系人与文件信息
        return ResponseDTO.ok(partnerFactoryService.queryDetail(id));
    }

    /**
     * 新增加工厂档案。
     *
     * <p>执行流程：步骤一 -> 校验防重、新增权限与受控请求体 ->
     * 步骤二 -> 委托加工厂服务事务建档并返回新建主键 ID。</p>
     *
     * @param input 加工厂新增请求参数
     * @return 新建加工厂档案主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:create", type = "admin")
    @Operation(summary = "新增加工厂档案")
    public ResponseDTO<Long> create(@Valid @RequestBody PartnerFactoryAddDTO input) {
        // 委托服务层在可重复读事务内完成发号、查重与主从写入
        return ResponseDTO.ok(partnerFactoryService.create(input));
    }

    /**
     * 编辑加工厂档案（实际修改名称或简称时服务层另验 {@code partner:factory:rename}）。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权限与定位版本号 ->
     * 步骤二 -> 委托加工厂服务锁行合并差异并事务落库，返回空成功响应。</p>
     *
     * @param input 加工厂编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:update", type = "admin")
    @Operation(summary = "编辑加工厂档案")
    public ResponseDTO<Void> update(@Valid @RequestBody PartnerFactoryUpdateDTO input) {
        // 委托服务层核对两级版本、改名权与受控差异合并
        partnerFactoryService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量启停加工厂档案（服务层按目标状态严格校验启用或停用操作权及状态字段修改权）。
     *
     * <p>执行流程：步骤一 -> 校验防重与启停任一入口权 ->
     * 步骤二 -> 委托加工厂服务按目标状态严格核权与条件更新，返回空成功响应。</p>
     *
     * @param input 仅含定位列表与目标状态的请求体
     * @return 空成功响应
     */
    @PutMapping("/status")
    @RepeatSubmit
    @SaCheckPermission(value = {"partner:factory:enable", "partner:factory:disable"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "启停加工厂档案")
    public ResponseDTO<Void> updateStatus(@Valid @RequestBody PartnerFactoryActionDTO input) {
        // 委托服务层按目标 status 复核精确操作权、状态字段修改权与对立前置状态
        partnerFactoryService.changeStatus(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量快捷修改加工厂备用字段 1。
     *
     * <p>执行流程：步骤一 -> 校验防重与修改备用字段权限 ->
     * 步骤二 -> 委托加工厂服务验权并仅更新备用字段 1，返回空成功响应。</p>
     *
     * @param input 仅含定位列表与备用字段 1 的请求体
     * @return 空成功响应
     */
    @PutMapping("/extension")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:extension", type = "admin")
    @Operation(summary = "修改加工厂备用字段1")
    public ResponseDTO<Void> updateExtension(@Valid @RequestBody PartnerFactoryActionDTO input) {
        // 委托服务层校验 extendStr1 字段修改权并按版本原子更新
        partnerFactoryService.changeExtension(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量移动加工厂所属加工类型（将原类型全部替换为单一目标类型，不动分类关系）。
     *
     * <p>执行流程：步骤一 -> 校验防重与移动类型权限 ->
     * 步骤二 -> 委托加工厂服务验权并替换加工类型关系，返回空成功响应。</p>
     *
     * @param input 仅含定位列表与目标单一加工类型 ID 的请求体
     * @return 空成功响应
     */
    @PutMapping("/types")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:move", type = "admin")
    @Operation(summary = "移动加工厂加工类型")
    public ResponseDTO<Void> updateTypes(@Valid @RequestBody PartnerFactoryActionDTO input) {
        // 委托服务层校验 typeIds 修改权并替换全部加工类型关系
        partnerFactoryService.moveTypes(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量将所选加工厂生成或复用绑定为客户档案（单事务逐厂执行双向绑定）。
     *
     * <p>执行流程：步骤一 -> 校验防重与生成客户操作权限 ->
     * 步骤二 -> 委托加工厂服务核验 isGenCustomer 字段修改权并在单事务内按序锁厂生成或绑定客户，返回空成功响应。</p>
     *
     * @param input 仅含定位列表的批量动作请求体
     * @return 空成功响应
     */
    @PutMapping("/gen-customer")
    @RepeatSubmit
    @SaCheckPermission(value = PartnerFactoryEnum.PERM_GEN_CUSTOMER, type = "admin")
    @Operation(summary = "批量生成客户")
    public ResponseDTO<Void> generateCustomer(@Valid @RequestBody PartnerFactoryActionDTO input) {
        // 委托服务层校验 isGenCustomer 字段修改权并单事务双向绑定客户档案
        partnerFactoryService.genCustomer(input);
        return ResponseDTO.ok();
    }

    /**
     * 查询指定加工厂下的有效生产线明细列表。
     *
     * <p>执行流程：步骤一 -> 校验生产线查询权限 ->
     * 步骤二 -> 委托加工厂服务按厂查询有序生产线列表并返回。</p>
     *
     * @param id 加工厂档案主键 ID
     * @return 生产线列表
     */
    @GetMapping("/{id}/lines")
    @SaCheckPermission(value = "partner:factory:lineQuery", type = "admin")
    @Operation(summary = "查询加工厂生产线列表")
    public ResponseDTO<List<PartnerFactoryLineVO>> queryLines(@PathVariable Long id) {
        // 委托服务层核验加工厂存在性并读取本厂有序生产线列表
        return ResponseDTO.ok(partnerFactoryService.queryLines(id));
    }

    /**
     * 批量新增加工厂生产线明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、生产线新建权限与请求参数 ->
     * 步骤二 -> 委托加工厂服务逐行验权并事务落库，返回空成功响应。</p>
     *
     * @param input 新增生产线请求体
     * @return 空成功响应
     */
    @PostMapping("/lines")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:lineCreate", type = "admin")
    @Operation(summary = "新增加工厂生产线")
    public ResponseDTO<Void> createLines(@Valid @RequestBody PartnerFactoryLineAddDTO input) {
        // 委托服务层锁定父档并逐行核验厂区、组别与字段修改权后写入
        partnerFactoryService.createLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量编辑（支持混合新增）加工厂生产线明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、生产线编辑权限与请求参数 ->
     * 步骤二 -> 委托加工厂服务逐行校验归属、版本与字段权并保存差异，返回空成功响应。</p>
     *
     * @param input 编辑生产线请求体
     * @return 空成功响应
     */
    @PutMapping("/lines")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:lineUpdate", type = "admin")
    @Operation(summary = "编辑加工厂生产线")
    public ResponseDTO<Void> updateLines(@Valid @RequestBody PartnerFactoryLineUpdateDTO input) {
        // 委托服务层按行级 setter 痕迹与字段权合并更新（混合新增行另验新建权）
        partnerFactoryService.updateLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 批量删除加工厂生产线明细。
     *
     * <p>执行流程：步骤一 -> 校验防重、生产线删除权限与定位参数 ->
     * 步骤二 -> 委托加工厂服务逐行校验归属与版本号并逻辑删除，返回空成功响应。</p>
     *
     * @param input 删除生产线请求体
     * @return 空成功响应
     */
    @DeleteMapping("/lines")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:lineDelete", type = "admin")
    @Operation(summary = "删除加工厂生产线")
    public ResponseDTO<Void> deleteLines(@Valid @RequestBody PartnerFactoryLineUpdateDTO input) {
        // 委托服务层核验父档与行版本后条件逻辑删除，不回写基本信息线数
        partnerFactoryService.deleteLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 分页查询指定加工厂档案的受控操作摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验日志查询权限 ->
     * 步骤二 -> 委托共用档案服务按固定 FACTORY 身份读取受控摘要日志。</p>
     *
     * @param id    加工厂档案主键 ID
     * @param query 分页与日志筛选条件
     * @return 受控操作日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = "partner:factory:logQuery", type = "admin")
    @Operation(summary = "查询加工厂操作日志")
    public ResponseDTO<PageResult<PartnerLogVO>> queryLogs(@PathVariable Long id,
                                                           @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 固定传入加工厂身份并强制覆盖日志查询目标 ID，防止跨身份查询
        return ResponseDTO.ok(partnerArchiveService.queryLogs(PartnerArchiveEnum.FACTORY, id, query));
    }

    /**
     * 下载加工厂档案 26 列 Excel 导入模板。
     *
     * <p>执行流程：步骤一 -> 校验加工厂导入权限 ->
     * 步骤二 -> 委托加工厂导入器直接向响应流输出 26 列模板工作簿。</p>
     *
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/import-template")
    @SaCheckPermission(value = "partner:factory:import", type = "admin")
    @Operation(summary = "下载加工厂导入模板")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        // 委托公共导入编排器生成固定 26 列模板及填写说明
        partnerFactoryImporter.downloadTemplate(response);
    }

    /**
     * 上传 Excel 文件执行加工厂整批校验与导入。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权限 ->
     * 步骤二 -> 委托加工厂导入器解析首表并整批校验，全部通过后单事务保存。</p>
     *
     * @param file 上传的 .xls 或 .xlsx 文件
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/imports/excel")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:import", type = "admin")
    @Operation(summary = "上传 Excel 导入加工厂")
    public ResponseDTO<ExcelImportResultVO<PartnerFactoryImportDTO>> importExcel(@RequestParam("file") MultipartFile file) {
        // 委托公共导入编排器执行文件限制、整批预检与事务保存
        return ResponseDTO.ok(partnerFactoryImporter.importExcel(file));
    }

    /**
     * 修正错误行后全量重新提交加工厂导入数据。
     *
     * <p>执行流程：步骤一 -> 校验防重与导入权限 ->
     * 步骤二 -> 委托加工厂导入器全量重验，无错误时单事务保存。</p>
     *
     * @param request 包含全部物理行号与原始文本行的重传请求
     * @return 全量校验与导入结果视图
     */
    @PostMapping("/imports")
    @RepeatSubmit
    @SaCheckPermission(value = "partner:factory:import", type = "admin")
    @Operation(summary = "全量修正重传导入加工厂")
    public ResponseDTO<ExcelImportResultVO<PartnerFactoryImportDTO>> importRows(
            @RequestBody ExcelImportRequestDTO<PartnerFactoryImportDTO> request) {
        // 不使用控制器级联 @Valid 提前截断，交由公共导入框架汇总全批逐行错误
        return ResponseDTO.ok(partnerFactoryImporter.importRows(request));
    }

    /**
     * 按当前页可见行与有序业务列键受控导出加工厂 Excel 文件。
     *
     * <p>执行流程：步骤一 -> 校验导出权限与当前页导出参数 ->
     * 步骤二 -> 委托服务层按同一页重查并核验行集有效性 ->
     * 步骤三 -> 委托 ExcelUtil 按请求列序裁剪字段查看权并写出工作簿。</p>
     *
     * @param exportDTO 当前页查询条件、有序行主键与有序导出列键
     * @param response  HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @PostMapping("/exports")
    @SaCheckPermission(value = "partner:factory:export", type = "admin")
    @Operation(summary = "导出加工厂当前页")
    public void exportExcel(@Valid @RequestBody PartnerFactoryExportDTO exportDTO,
                            HttpServletResponse response) throws IOException {
        // 服务层重查当前页并按提交行顺序投影为服务端转换后的导出模型
        List<PartnerFactoryExcelVO> rows = partnerFactoryService.queryExport(exportDTO);
        // 使用上海时区业务日期构造文件名，开流前由 ExcelUtil 执行会话复核与受控列裁剪
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        ExcelUtil.exportExcel(response, fileName, PartnerFactoryExcelVO.class, rows, exportDTO.getColumnKeys());
    }

    @jakarta.annotation.Resource
    private PageWorkbook rowWorkbook;

    /** 先查档案及实际分组，再导出当前身份可见的已保存明细列。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出加工厂生产线动态列")
    @SaCheckPermission(value = {"partner:factory:query", "partner:factory:export"}, type = "admin")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section,
                                HttpServletResponse response) throws IOException {
        var detail = rowSheet(id, section, false);
        rowWorkbook.exportRows(PageModule.partnerFactory, section, detail, detail.getVersion(), response);
    }

    /** 仅生成草稿补丁，保存仍须经过明细原接口的父档及行版本校验。 */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览加工厂生产线动态列导入")
    @SaCheckPermission(value = {"partner:factory:query", "partner:factory:import", "partner:factory:update"}, type = "admin")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(
            @PathVariable Long id, @RequestParam String section, @RequestParam("file") MultipartFile file) {
        var detail = rowSheet(id, section, true);
        return ResponseDTO.ok(detail.patches(rowWorkbook.previewRows(
                PageModule.partnerFactory, section, detail, detail.getVersion(), file)));
    }

    private PartnerRows.Sheet rowSheet(Long id, String section, boolean writing) {
        PartnerRows.authorize(PageModule.partnerFactory, section, writing);
        var detail = partnerFactoryService.queryDetail(id);
        return new PartnerRows.Sheet(id, detail.getVersion(), detail.getExtensionVersion(), partnerFactoryService.queryLines(id));
    }
}
