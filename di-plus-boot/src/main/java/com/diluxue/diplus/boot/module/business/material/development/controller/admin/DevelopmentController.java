package com.diluxue.diplus.boot.module.business.material.development.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentLineVO;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 面料开发单管理和审核。
 * @author Codex
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/material/development")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "面料开发单")
@OperateLog(recordResponseData = false)
public class DevelopmentController {
    private final DevelopmentService service;
    private final PageWorkbook workbook;

    /**
     * 校验临时档案录入权 -> 由服务分配临时码 -> 返回独立临时主键。
     * @param input 待开发资料
     * @return 新增临时面料主键
     */
    @PostMapping("/temporaries")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:temporary",
            "material:item:query", "material:category:query"}, type = "admin")
    @Operation(summary = "新建待开发临时面料")
    public ResponseDTO<String> createTemporary(@Valid @RequestBody DevelopmentTemporaryAddDTO input) {
        // 不直接创建正式面料。
        return ResponseDTO.ok(service.createTemporary(input));
    }

    /**
     * 按主键重新打开临时资料 -> 检查选料、维护或创建人权限 -> 返回实际版本及可用状态。
     * @param id 临时资料主键
     * @return 授权可见的当前资料
     */
    @GetMapping("/temporaries/{id}")
    @SaCheckPermission(value = {"material:development:query", "material:item:query"}, type = "admin")
    @Operation(summary = "查询临时面料资料")
    public ResponseDTO<DevelopmentLineVO> queryTemporary(@PathVariable Long id) {
        // 根据登录人和原始归属复核，不按最新单号猜测。
        return ResponseDTO.ok(service.queryTemporary(id));
    }

    /**
     * 按独立修改权提交变更 -> 锁内检查未转单和版本 -> 仅更新授权字段。
     * @param input 原临时主键和实际修改的字段
     * @return 更新成功后由页面按原主键回读
     */
    @PutMapping("/temporaries")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:temporaryEdit", "material:item:query"}, type = "admin")
    @Operation(summary = "修改待开发临时面料")
    public ResponseDTO<Void> updateTemporary(@Valid @RequestBody DevelopmentTemporaryUpdateDTO input) {
        // 不允许通过临时资料改变已转单的原始数据。
        service.updateTemporary(input);
        return ResponseDTO.ok();
    }

    /**
     * 核实待开发选择或维护权 -> 默认排除已转单来源 -> 在授权范围分页。
     * @param input 受控筛选条件
     * @return 待开发临时面料分页
     */
    @GetMapping("/temporaries/page")
    @SaCheckPermission(value = {"material:development:query", "material:item:query"}, type = "admin")
    @Operation(summary = "分页选择待开发临时面料")
    public ResponseDTO<PageResult<DevelopmentLineVO>> queryTemporaries(@ModelAttribute @Valid DevelopmentTemporaryQueryDTO input) {
        // 分页信息和数据均受临时来源范围控制。
        return ResponseDTO.ok(service.queryTemporaries(input));
    }

    /**
     * 校验独立审批权 -> 锁定同一开发单已保存明细 -> 整批审批或回滚。
     * @param input 已保存单头与实际行的主键和版本
     * @return 成功时无业务数据，失败由统一异常处理返回
     */
    @PutMapping("/lines/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:lineApprove"}, type = "admin")
    @Operation(summary = "审批面料开发明细")
    public ResponseDTO<Void> executeApproveLines(@Valid @RequestBody DevelopmentLineActionDTO input) {
        // 服务端逐行核实本次动作、权限和来源。
        service.approveLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 校验独立驳回权 -> 锁定同一开发单已保存明细 -> 整批驳回或回滚。
     * @param input 已保存单头与实际行的主键和版本
     * @return 成功时无业务数据，失败由统一异常处理返回
     */
    @PutMapping("/lines/rejections")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:lineReject"}, type = "admin")
    @Operation(summary = "驳回面料开发明细")
    public ResponseDTO<Void> executeRejectLines(@Valid @RequestBody DevelopmentLineActionDTO input) {
        // 服务端逐行核实本次动作、权限和来源。
        service.rejectLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 校验独立正式建档权 -> 锁定同一开发单已保存明细 -> 整批正式建档或回滚。
     * @param input 已保存单头与实际行的主键和版本
     * @return 成功时无业务数据，失败由统一异常处理返回
     */
    @PutMapping("/lines/archives")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:archive",
            "material:item:query", "material:item:add"}, type = "admin")
    @Operation(summary = "逐行正式建档面料开发明细")
    public ResponseDTO<Void> executeArchiveLines(@Valid @RequestBody DevelopmentLineActionDTO input) {
        // 服务端逐行核实本次动作、权限和来源。
        service.archiveLines(input);
        return ResponseDTO.ok();
    }

    /**
     * 核实已保存行及原单权限 -> 交给通用明细工作簿按授权导出。
     * @param id 开发单主键
     * @param section 开发明细组
     * @param response 文件响应，校验失败时不打开下载流
     * @throws IOException 工作簿输出失败
     */
    @GetMapping("/{id}/row-fields/export")
    @SaCheckPermission(value = {"material:development:query", "material:development:export"}, type = "admin")
    @Operation(summary = "导出面料开发明细动态字段")
    public void exportRowFields(@PathVariable Long id, @RequestParam String section, HttpServletResponse response)
            throws IOException {
        // 不接收前端提供的原行集合。
        var document = service.lineDocument(id, section, false);
        workbook.exportRows(PageModule.materialDevelopment, section, document, document.getVersion(), response);
    }

    /**
     * 核对草稿原行 -> 校验工作簿 -> 返回预览，由原开发单的保存动作最终写入。
     * @param id 开发单主键
     * @param section 开发明细组
     * @param file 已授权的明细工作簿
     * @return 公共预览结构，行键不匹配或导入权限失效时拒绝
     */
    @RepeatSubmit
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @SaCheckPermission(value = {"material:development:query", "material:development:import",
            "material:development:update"}, type = "admin")
    @Operation(summary = "预览面料开发明细动态字段导入")
    public ResponseDTO<Map<String, Map<String, List<String>>>> previewRowFields(@PathVariable Long id,
            @RequestParam String section, @RequestParam("file") MultipartFile file) {
        // 按原工作簿协议返回草稿预览，不在文件上传阶段保存业务值。
        var document = service.lineDocument(id, section, true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.materialDevelopment, section, document, document.getVersion(), file));
    }

    /**
     * 校验开发单和面料入口 -> 过滤不可填写的业务值 -> 返回选料预览。
     * @param id 正式面料主键
     * @param editing 已有开发单草稿用修改授权，新增用独立填写授权
     * @return 可勾选的预览资料，无来源权时拒绝
     */
    @GetMapping("/sources/{id}")
    @SaCheckPermission(value = {"material:development:query", "material:item:query"}, type = "admin")
    @Operation(summary = "预览可带入开发单的面料资料")
    public ResponseDTO<DevelopmentVO.Source> querySource(@PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean editing) {
        // 只读预览，不在查询时改动开发单。
        return ResponseDTO.ok(service.querySource(id, editing));
    }

    /** 分页查询面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/page")
    @SaCheckPermission(value = {"material:development:query"}, type = "admin")
    @Operation(summary = "分页查询面料开发单")
    public ResponseDTO<PageResult<DevelopmentVO>> queryPage(@Valid @ModelAttribute DevelopmentQueryDTO input) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.queryPage(input));
    }

    /** 查看面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/{id}")
    @SaCheckPermission(value = {"material:development:query"}, type = "admin")
    @Operation(summary = "查看面料开发单")
    public ResponseDTO<DevelopmentVO> queryDetail(@PathVariable Long id) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.queryDetail(id));
    }

    /** 查看变更历史面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"material:development:query", "material:development:history"}, type = "admin")
    @Operation(summary = "查看变更历史面料开发单")
    public ResponseDTO<List<DevelopmentVO.History>> queryHistory(@PathVariable Long id) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.history(id));
    }

    /** 新增面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PostMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:add"}, type = "admin")
    @Operation(summary = "新增面料开发单")
    public ResponseDTO<String> create(@Valid @RequestBody DevelopmentAddDTO input) {
        // 领域校验失败直接返回统一业务错误。
        return ResponseDTO.ok(service.create(input));
    }

    /** 修改面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:update"}, type = "admin")
    @Operation(summary = "修改面料开发单")
    public ResponseDTO<Void> update(@Valid @RequestBody DevelopmentUpdateDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.update(input);
        return ResponseDTO.ok();
    }

    /** 审核面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/approvals")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:approve"}, type = "admin")
    @Operation(summary = "审核面料开发单")
    public ResponseDTO<Void> executeApprove(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.approve(input);
        return ResponseDTO.ok();
    }

    /** 撤审面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/revocations")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:revoke"}, type = "admin")
    @Operation(summary = "撤审面料开发单")
    public ResponseDTO<Void> executeRevoke(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.revoke(input);
        return ResponseDTO.ok();
    }

    /** 结案面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:close"}, type = "admin")
    @Operation(summary = "结案面料开发单")
    public ResponseDTO<Void> executeClose(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.close(input);
        return ResponseDTO.ok();
    }

    /** 重开面料开发单。授权校验 -> 由服务复核范围 -> 返回结果。 */
    @PutMapping("/reopenings")
    @RepeatSubmit
    @SaCheckPermission(value = {"material:development:query", "material:development:reopen"}, type = "admin")
    @Operation(summary = "重开面料开发单")
    public ResponseDTO<Void> executeReopen(@Valid @RequestBody DevelopmentActionDTO input) {
        // 领域校验失败直接返回统一业务错误。
        service.reopen(input);
        return ResponseDTO.ok();
    }

    /** 导出全部匹配单据。复核条件 -> 取全部可见记录 -> 裁剪工作簿列。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"material:development:query", "material:development:export"}, type = "admin")
    @Operation(summary = "导出面料开发单")
    public void export(@Validated(PageParam.Filter.class) @ModelAttribute DevelopmentQueryDTO input,
            HttpServletResponse response) throws IOException {
        // 无数据时服务抛出业务错误，开流前终止。
        var data = service.exportRows(input);
        // 固定字段由通用导出工具按授权列裁剪。
        ExcelUtil.exportExcelWithDynamicColumns(response, "面料开发单.xlsx", DevelopmentExcelVO.class,
                data.rows(), data.columns());
    }
}
