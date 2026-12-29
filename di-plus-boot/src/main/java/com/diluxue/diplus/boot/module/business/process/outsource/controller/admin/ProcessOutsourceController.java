package com.diluxue.diplus.boot.module.business.process.outsource.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceActionDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceAddDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceSwitchDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.ProcessOutsourceUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.dto.query.ProcessOutsourceQueryDTO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceExcelVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceLogVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.outsource.service.ProcessOutsourceService;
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

import java.io.IOException;
import java.util.List;

/**
 * 外发工序管理端 RESTful 控制器。
 *
 * <p>固定基址 {@code /admin/process/outsource}，仅负责参数绑定、鉴权、防重、操作审计语义与响应包装，
 * 所有业务规则校验、行内开关字段修改权核验、删前加工厂引用拦截与受控导出均下沉至服务层。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "工序档案·外发工序")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/process/outsource")
public class ProcessOutsourceController {

    /** 导出文件名前缀。 */
    private static final String EXPORT_FILE_PREFIX = "外发工序_";

    /** 导出工作表名称。 */
    private static final String EXPORT_SHEET_NAME = "外发工序";

    /** 导出文件扩展名。 */
    private static final String EXPORT_FILE_SUFFIX = ".xlsx";

    private final ProcessOutsourceService processOutsourceService;

    /**
     * 分页查询外发工序列表。
     *
     * <p>执行流程：步骤一 -> 校验外发工序查询权限与查询参数 ->
     * 步骤二 -> 委托服务层执行同源分页查询并批量组装受控关联展示字段。</p>
     *
     * @param query 分页、加工类型、查询区与表头筛选排序参数
     * @return 外发工序分页结果
     */
    @GetMapping("/page")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_QUERY, type = "admin")
    @Operation(summary = "分页查询外发工序")
    public ResponseDTO<PageResult<ProcessOutsourceVO>> queryPage(@Valid @ModelAttribute ProcessOutsourceQueryDTO query) {
        // 委托服务层执行表头校验、同源分页及关联字段按权补齐
        return ResponseDTO.ok(processOutsourceService.queryPage(query));
    }

    /**
     * 查询单个外发工序详情。
     *
     * <p>执行流程：步骤一 -> 校验外发工序查询权限 ->
     * 步骤二 -> 委托服务层读取详情并按查看权补齐加工厂分类、工序组与工序明细。</p>
     *
     * @param id 外发工序主键 ID
     * @return 外发工序详情视图对象
     */
    @GetMapping("/{id}")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_QUERY, type = "admin")
    @Operation(summary = "查询外发工序详情")
    public ResponseDTO<ProcessOutsourceVO> queryDetail(@PathVariable Long id) {
        // 委托服务层按主键读取有效记录并裁剪受控关联明细
        return ResponseDTO.ok(processOutsourceService.queryDetail(id));
    }

    /**
     * 新建外发工序。
     *
     * <p>执行流程：步骤一 -> 校验防重、新建权限与受控请求体 ->
     * 步骤二 -> 委托服务层执行自动发 OW 码、联动校验与落库并返回主键 ID。</p>
     *
     * @param input 外发工序新增请求参数
     * @return 新建外发工序主键 ID
     */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_CREATE, type = "admin")
    @Operation(summary = "新建外发工序")
    public ResponseDTO<Long> create(@Valid @RequestBody ProcessOutsourceAddDTO input) {
        // 委托服务层在事务内校验同类型编码唯一性、交接点与关联项后保存
        return ResponseDTO.ok(processOutsourceService.create(input));
    }

    /**
     * 编辑外发工序。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑权限与定位版本号 ->
     * 步骤二 -> 委托服务层锁行合并差异并事务落库，返回空成功响应。</p>
     *
     * @param input 外发工序编辑请求参数
     * @return 空成功响应
     */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_UPDATE, type = "admin")
    @Operation(summary = "编辑外发工序")
    public ResponseDTO<Void> update(@Valid @RequestBody ProcessOutsourceUpdateDTO input) {
        // 委托服务层执行乐观锁、编码唯一性校验及受控差异保存
        processOutsourceService.update(input);
        return ResponseDTO.ok();
    }

    /**
     * 切换列表行内白名单 4 项开关之一并返回最新乐观锁版本号。
     *
     * <p>执行流程：步骤一 -> 校验防重、编辑操作权与白名单请求参数 ->
     * 步骤二 -> 委托服务层校验目标单字段修改权、加工类型边界与版本号，返回最新版本号。</p>
     *
     * @param input 行内开关更新请求参数
     * @return 最新乐观锁版本号
     */
    @PutMapping("/switch")
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_UPDATE, type = "admin")
    @Operation(summary = "切换外发工序行内开关")
    public ResponseDTO<Integer> updateSwitchField(@Valid @RequestBody ProcessOutsourceSwitchDTO input) {
        // 委托服务层精确核验单字段修改权与 @Version 乐观锁，返回供前端回填的最新版本号
        return ResponseDTO.ok(processOutsourceService.switchField(input));
    }

    /**
     * 批量逻辑删除外发工序（删前事务锁内校验无加工厂引用）。
     *
     * <p>执行流程：步骤一 -> 校验防重、删除权限与定位版本列表 ->
     * 步骤二 -> 委托服务层批量锁行校验版本与加工厂引用后整批逻辑删除，返回空成功响应。</p>
     *
     * @param input 批量删除定位请求体
     * @return 空成功响应
     */
    @DeleteMapping
    @RepeatSubmit
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_DELETE, type = "admin")
    @Operation(summary = "批量删除外发工序")
    public ResponseDTO<Void> delete(@Valid @RequestBody ProcessOutsourceActionDTO input) {
        // 委托服务层在事务内执行版本与加工厂引用拦截，任一冲突整批回滚
        processOutsourceService.deleteBatch(input);
        return ResponseDTO.ok();
    }

    /**
     * 按当前完整筛选条件与排序跨页全量导出外发工序（上限 10,000 行）。
     *
     * <p>执行流程：步骤一 -> 校验导出权限与筛选参数 ->
     * 步骤二 -> 委托服务层查数判界并转换导出文本 ->
     * 步骤三 -> 委托 ExcelUtil 按字段查看权裁列并写出自适应列宽工作簿。</p>
     *
     * @param query    外发工序筛选与表头排序参数
     * @param response HTTP 下载响应
     * @throws IOException 写入响应流失败时抛出
     */
    @GetMapping("/exports")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_EXPORT, type = "admin")
    @Operation(summary = "导出外发工序")
    public void exportExcel(@Valid @ModelAttribute ProcessOutsourceQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 服务层核验 10,000 行上限与非空数据集，并完成枚举/布尔/集合文本转换
        List<ProcessOutsourceExcelVO> rows = processOutsourceService.queryExport(query);
        // 按上海时区业务日期构造下载文件名
        String fileName = EXPORT_FILE_PREFIX
                + DateUtil.format(DateUtil.today(), DateFormatterEnum.YMD)
                + EXPORT_FILE_SUFFIX;
        // 开流前由 ExcelUtil 执行会话复核与字段查看权动态裁列（无可见列抛 30005）
        ExcelUtil.exportExcelWithAutoWidth(response, fileName, EXPORT_SHEET_NAME, ProcessOutsourceExcelVO.class, rows);
    }

    /**
     * 查询外发工序下拉可选项（供加工厂档案 B06、生产节点取数条件等跨模块选择器复用）。
     *
     * <p>执行流程：步骤一 -> 校验外发工序查询权限 ->
     * 步骤二 -> 委托服务层按加工类型、启用态、可选交接点集合及字段查看权组装防泄露选项列表。</p>
     *
     * @param outsourceType  可选加工类型（2/4/6）
     * @param onlyEnabled    是否仅返回启用态外发工序（默认 {@code true}）
     * @param handoverPoints 可选交接点编码列表（1–6，与加工类型独立筛选不混用）
     * @return 受控下拉选项列表
     */
    @GetMapping("/options")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_QUERY, type = "admin")
    @Operation(summary = "查询外发工序下拉选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(
            @RequestParam(required = false) Integer outsourceType,
            @RequestParam(required = false, defaultValue = "true") Boolean onlyEnabled,
            @RequestParam(required = false) List<Integer> handoverPoints) {
        // 委托服务层按加工类型、交接点与字段查看权拼装编码/名称或回退主键 ID
        return ResponseDTO.ok(processOutsourceService.queryOptions(outsourceType, onlyEnabled, handoverPoints));
    }

    /**
     * 查询加工厂分类下拉可选项（只读读取专管字典 {@code partner_factory_type} 启用项）。
     *
     * <p>执行流程：步骤一 -> 校验外发工序查询权限 ->
     * 步骤二 -> 委托服务层复核 factoryTypeId 查看权并返回专管字典启用项列表。</p>
     *
     * @return 加工厂分类下拉选项列表
     */
    @GetMapping("/factory-type-options")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_QUERY, type = "admin")
    @Operation(summary = "查询外发工序加工厂分类选项")
    public ResponseDTO<List<SelectOptionVO>> queryFactoryTypeOptions() {
        // 委托服务层校验 processOutsource.factoryTypeId 查看权后只读返回专管字典启用项
        return ResponseDTO.ok(processOutsourceService.queryFactoryTypeOptions());
    }

    /**
     * 分页查询指定外发工序的受控变更摘要日志。
     *
     * <p>执行流程：步骤一 -> 校验变更日志查询权限 ->
     * 步骤二 -> 委托服务层强制绑定业务类型 405 与路径主键读取受控变更摘要。</p>
     *
     * @param id    外发工序主键 ID
     * @param query 分页与日志筛选参数
     * @return 受控变更日志分页结果
     */
    @GetMapping("/{id}/logs")
    @SaCheckPermission(value = ProcessEnums.PERM_OUTSOURCE_LOG_QUERY, type = "admin")
    @Operation(summary = "查询外发工序变更记录")
    public ResponseDTO<PageResult<ProcessOutsourceLogVO>> queryLogs(
            @PathVariable Long id,
            @Valid @ModelAttribute DataChangeLogQueryDTO query) {
        // 强制绑定业务类型 405 与路径目标 ID，裁剪操作人信息返回
        return ResponseDTO.ok(processOutsourceService.queryLogs(id, query));
    }
}
