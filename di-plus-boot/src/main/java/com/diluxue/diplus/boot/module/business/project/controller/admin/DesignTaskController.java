package com.diluxue.diplus.boot.module.business.project.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectQueryDTO;
import com.diluxue.diplus.boot.module.business.project.domain.dto.ProjectUpdateDTO;
import com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectVO;
import com.diluxue.diplus.boot.module.business.project.domain.vo.ProjectExcelVO;
import com.diluxue.diplus.boot.module.business.project.service.ProjectKind;
import com.diluxue.diplus.boot.module.business.project.service.ProjectService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 设计师任务独立入口。流程、单号与范围只按此控制器对应的类别解析。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/project/design")
@RequiredArgsConstructor
@Tag(name="设计师任务")
@OperateLog(recordResponseData=false)
public class DesignTaskController {
    private final ProjectService service;
    private final PageWorkbook workbook;

    /** 固定受控入口，禁止用请求参数切换。 */
    private static final ProjectKind KIND=ProjectKind.design;

    /** 查询设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/page")
    @Operation(summary="查询设计师任务")
    @SaCheckPermission(value={"project:design:query"},type="admin")
    public ResponseDTO<PageResult<ProjectVO>> queryPage(@Valid @ModelAttribute ProjectQueryDTO query) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.page(KIND,query));
    }

    /** 查询设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}")
    @Operation(summary="查询设计师任务")
    @SaCheckPermission(value={"project:design:query"},type="admin")
    public ResponseDTO<ProjectVO> queryDetail(@PathVariable Long id) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.detail(KIND,id));
    }

    /** 查询变更记录设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询变更记录设计师任务")
    @SaCheckPermission(value={"project:design:query","support:dataChangeLog:query"},type="admin")
    public ResponseDTO<List<ProjectVO.History>> queryHistory(@PathVariable Long id) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.history(KIND,id));
    }

    /** 新增设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新增设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:add"},type="admin")
    public ResponseDTO<String> create(@Valid @RequestBody ProjectUpdateDTO input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.save(KIND,input,true));
    }

    /** 修改设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:update"},type="admin")
    public ResponseDTO<String> update(@Valid @RequestBody ProjectUpdateDTO input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.save(KIND,input,false));
    }

    /** 分配设计任务。只对当前草稿的原款式行按系列指定设计师。 */
    @PutMapping("/allocations")
    @RepeatSubmit
    @Operation(summary="设计师任务企划分配")
    @SaCheckPermission(value={"project:design:query","project:design:allocate"},type="admin")
    public ResponseDTO<String> executeAllocateDesigners(@Valid @RequestBody ProjectUpdateDTO.Allocation input) {
        return ResponseDTO.ok(service.allocateDesigners(input));
    }

    /** 提交设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @Operation(summary="提交设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:submit"},type="admin")
    public ResponseDTO<String> executeSubmit(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"submit",input));
    }

    /** 撤回设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @Operation(summary="撤回设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:withdraw"},type="admin")
    public ResponseDTO<String> executeWithdraw(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"withdraw",input));
    }

    /** 审核设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary="审核设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:approve"},type="admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"approve",input));
    }

    /** 驳回设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/reject")
    @RepeatSubmit
    @Operation(summary="驳回设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:reject"},type="admin")
    public ResponseDTO<String> executeReject(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"reject",input));
    }

    /** 撤审设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/revoke")
    @RepeatSubmit
    @Operation(summary="撤审设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:revoke"},type="admin")
    public ResponseDTO<String> executeRevoke(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"revoke",input));
    }

    /** 生成款号设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/item")
    @RepeatSubmit
    @Operation(summary="生成款号设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:item","product:item:query","product:item:add"},type="admin")
    public ResponseDTO<String> createItem(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"item",input));
    }

    /** 生成样品订单设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/transfer")
    @RepeatSubmit
    @Operation(summary="生成样品订单设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:transfer","sample:order:query","sample:order:add"},type="admin")
    public ResponseDTO<String> executeTransfer(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"transfer",input));
    }

    /** 撤销转单设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/reverse")
    @RepeatSubmit
    @Operation(summary="撤销转单设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:reverse","sample:order:query","sample:order:void"},type="admin")
    public ResponseDTO<String> executeReverse(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"reverse",input));
    }

    /** 完成打样设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/finish")
    @RepeatSubmit
    @Operation(summary="完成打样设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:finish"},type="admin")
    public ResponseDTO<String> executeFinish(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"finish",input));
    }

    /** 样衣评审设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/review")
    @RepeatSubmit
    @Operation(summary="样衣评审设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:review"},type="admin")
    public ResponseDTO<String> executeReview(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"review",input));
    }

    /** 作废设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/cancel")
    @RepeatSubmit
    @Operation(summary="作废设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:cancel"},type="admin")
    public ResponseDTO<String> executeCancel(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的设计师任务范围。
        return ResponseDTO.ok(service.transition(KIND,"cancel",input));
    }

    /** 导出设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/exports")
    @Operation(summary="导出设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:export"},type="admin")
    public void exportExcel(@Valid @ModelAttribute ProjectQueryDTO query,HttpServletResponse response) throws IOException {
        // 只使用控制器绑定的设计师任务范围。
        var sheet=service.export(KIND,query);
        // 固定列走原始导出模型授权，追加同一入口的授权主表动态列。
        ExcelUtil.exportExcelWithDynamicColumns(response,"设计师任务.xlsx",ProjectExcelVO.Design.class,
                sheet.rows(),sheet.columns());
    }

    /** 导出动态明细设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary="导出动态明细设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:export"},type="admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,HttpServletResponse response) throws IOException {
        // 只使用控制器绑定的设计师任务范围。
        var doc=service.workbook(KIND,id,section,false);
        workbook.exportRows(PageModule.valueOf(KIND.resource),section,doc,doc.version,response);
    }

    /** 导入动态明细设计师任务。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PostMapping(value="/{id}/row-fields/import",consumes="multipart/form-data")
    @RepeatSubmit
    @Operation(summary="导入动态明细设计师任务")
    @SaCheckPermission(value={"project:design:query","project:design:update","project:design:import"},type="admin")
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(@PathVariable Long id,
            @RequestParam String section,@RequestParam("file") MultipartFile file) {
        // 只使用控制器绑定的设计师任务范围。
        var doc=service.workbook(KIND,id,section,true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(KIND.resource),section,doc,doc.version,file));
    }
}
