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

/** 招投标项目独立入口。流程、单号与范围只按此控制器对应的类别解析。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/project/bid")
@RequiredArgsConstructor
@Tag(name="招投标项目")
@OperateLog(recordResponseData=false)
public class BidProjectController {
    private final ProjectService service;
    private final PageWorkbook workbook;

    /** 固定受控入口，禁止用请求参数切换。 */
    private static final ProjectKind KIND=ProjectKind.bid;

    /** 查询招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/page")
    @Operation(summary="查询招投标项目")
    @SaCheckPermission(value={"project:bid:query"},type="admin")
    public ResponseDTO<PageResult<ProjectVO>> queryPage(@Valid @ModelAttribute ProjectQueryDTO query) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.page(KIND,query));
    }

    /** 查询招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}")
    @Operation(summary="查询招投标项目")
    @SaCheckPermission(value={"project:bid:query"},type="admin")
    public ResponseDTO<ProjectVO> queryDetail(@PathVariable Long id) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.detail(KIND,id));
    }

    /** 查询变更记录招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询变更记录招投标项目")
    @SaCheckPermission(value={"project:bid:query","support:dataChangeLog:query"},type="admin")
    public ResponseDTO<List<ProjectVO.History>> queryHistory(@PathVariable Long id) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.history(KIND,id));
    }

    /** 新增招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新增招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:add"},type="admin")
    public ResponseDTO<String> create(@Valid @RequestBody ProjectUpdateDTO input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.save(KIND,input,true));
    }

    /** 修改招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:update"},type="admin")
    public ResponseDTO<String> update(@Valid @RequestBody ProjectUpdateDTO input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.save(KIND,input,false));
    }

    /** 提交招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/submit")
    @RepeatSubmit
    @Operation(summary="提交招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:submit"},type="admin")
    public ResponseDTO<String> executeSubmit(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"submit",input));
    }

    /** 撤回招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/withdraw")
    @RepeatSubmit
    @Operation(summary="撤回招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:withdraw"},type="admin")
    public ResponseDTO<String> executeWithdraw(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"withdraw",input));
    }

    /** 审核招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary="审核招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:approve"},type="admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"approve",input));
    }

    /** 投标立项特批。独立授权，服务复核版本、待审状态及特批原因。 */
    @PutMapping("/special-approval")
    @RepeatSubmit
    @Operation(summary="招投标项目立项特批")
    @SaCheckPermission(value={"project:bid:query","project:bid:special"},type="admin")
    public ResponseDTO<String> executeApproveSpecial(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        return ResponseDTO.ok(service.transition(KIND,"special",input));
    }

    /** 驳回招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/reject")
    @RepeatSubmit
    @Operation(summary="驳回招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:reject"},type="admin")
    public ResponseDTO<String> executeReject(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"reject",input));
    }

    /** 撤审招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/revoke")
    @RepeatSubmit
    @Operation(summary="撤审招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:revoke"},type="admin")
    public ResponseDTO<String> executeRevoke(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"revoke",input));
    }

    /** 生成款号招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/item")
    @RepeatSubmit
    @Operation(summary="生成款号招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:item","product:item:query","product:item:add"},type="admin")
    public ResponseDTO<String> createItem(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"item",input));
    }

    /** 生成报价单招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/transfer")
    @RepeatSubmit
    @Operation(summary="生成报价单招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:transfer","sample:quote:query","sample:quote:add"},type="admin")
    public ResponseDTO<String> executeTransfer(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"transfer",input));
    }

    /** 撤销转单招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/reverse")
    @RepeatSubmit
    @Operation(summary="撤销转单招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:reverse","sample:quote:query","sample:quote:void"},type="admin")
    public ResponseDTO<String> executeReverse(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"reverse",input));
    }

    /** 确认投标招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/confirm")
    @RepeatSubmit
    @Operation(summary="确认投标招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:confirm"},type="admin")
    public ResponseDTO<String> executeConfirm(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"confirm",input));
    }

    /** 登记结果招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/award")
    @RepeatSubmit
    @Operation(summary="登记结果招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:award"},type="admin")
    public ResponseDTO<String> executeAward(@Valid @RequestBody ProjectUpdateDTO.Award input) {
        return ResponseDTO.ok(service.award(input));
    }

    /** 对已登记中标的项目建立或更正合同。 */
    @PutMapping("/contract")
    @RepeatSubmit
    @Operation(summary="登记中标合同")
    @SaCheckPermission(value={"project:bid:query","project:bid:contract"},type="admin")
    public ResponseDTO<String> executeRegisterContract(@Valid @RequestBody ProjectUpdateDTO.Contract input) {
        return ResponseDTO.ok(service.registerContract(input));
    }

    /** 附凭据登记保证金的单次退回。 */
    @PostMapping("/deposit-returns")
    @RepeatSubmit
    @Operation(summary="登记投标保证金退回")
    @SaCheckPermission(value={"project:bid:query","project:bid:deposit","support:file:upload"},type="admin")
    public ResponseDTO<String> addDepositReturn(@Valid @RequestBody ProjectUpdateDTO.Deposit input) {
        return ResponseDTO.ok(service.addDepositReturn(input));
    }

    /** 撤销一笔保证金退回记录。 */
    @PutMapping("/deposit-returns/reversal")
    @RepeatSubmit
    @Operation(summary="撤销投标保证金退回")
    @SaCheckPermission(value={"project:bid:query","project:bid:reverseDeposit"},type="admin")
    public ResponseDTO<String> executeReverseDepositReturn(@Valid @RequestBody ProjectUpdateDTO.Reversal input) {
        return ResponseDTO.ok(service.reverseDepositReturn(input));
    }

    /** 归档招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/archive")
    @RepeatSubmit
    @Operation(summary="归档招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:archive"},type="admin")
    public ResponseDTO<String> executeArchive(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"archive",input));
    }

    /** 撤销归档招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/unarchive")
    @RepeatSubmit
    @Operation(summary="撤销归档招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:unarchive"},type="admin")
    public ResponseDTO<String> executeUnarchive(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"unarchive",input));
    }

    /** 作废招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PutMapping("/cancel")
    @RepeatSubmit
    @Operation(summary="作废招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:cancel"},type="admin")
    public ResponseDTO<String> executeCancel(@Valid @RequestBody ProjectUpdateDTO.Action input) {
        // 只使用控制器绑定的招投标项目范围。
        return ResponseDTO.ok(service.transition(KIND,"cancel",input));
    }

    /** 导出招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/exports")
    @Operation(summary="导出招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:export"},type="admin")
    public void exportExcel(@Valid @ModelAttribute ProjectQueryDTO query,HttpServletResponse response) throws IOException {
        // 只使用控制器绑定的招投标项目范围。
        var sheet=service.export(KIND,query);
        // 固定列走原始导出模型授权，追加同一入口的授权主表动态列。
        ExcelUtil.exportExcelWithDynamicColumns(response,"招投标项目.xlsx",ProjectExcelVO.Bid.class,
                sheet.rows(),sheet.columns());
    }

    /** 导出动态明细招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary="导出动态明细招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:export"},type="admin")
    public void exportRowFields(@PathVariable Long id,@RequestParam String section,HttpServletResponse response) throws IOException {
        // 只使用控制器绑定的招投标项目范围。
        var doc=service.workbook(KIND,id,section,false);
        workbook.exportRows(PageModule.valueOf(KIND.resource),section,doc,doc.version,response);
    }

    /** 导入动态明细招投标项目。核对授权 -> 交由项目服务检查原单和来源 -> 返回处理结果。 */
    @PostMapping(value="/{id}/row-fields/import",consumes="multipart/form-data")
    @RepeatSubmit
    @Operation(summary="导入动态明细招投标项目")
    @SaCheckPermission(value={"project:bid:query","project:bid:update","project:bid:import"},type="admin")
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(@PathVariable Long id,
            @RequestParam String section,@RequestParam("file") MultipartFile file) {
        // 只使用控制器绑定的招投标项目范围。
        var doc=service.workbook(KIND,id,section,true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(KIND.resource),section,doc,doc.version,file));
    }
}
