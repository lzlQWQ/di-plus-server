package com.diluxue.diplus.boot.module.business.workpay.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.workpay.domain.dto.WorkpayQueryDTO;
import com.diluxue.diplus.boot.module.business.workpay.domain.dto.WorkpayUpdateDTO;
import com.diluxue.diplus.boot.module.business.workpay.domain.vo.WorkpayVO;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayAction;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 工票工资按动作分别授权，金额与工票详情不记录到响应日志。 */
@RestController
@RequestMapping("/admin/workpay/sheet")
@RequiredArgsConstructor
@Tag(name="工票计件与工资月结")
@OperateLog(recordResponseData=false)
public class WorkpayController {
    private final WorkpayService service;
    private final ResponseUtil responses;
    private final PageWorkbook workbook;

    /** 复核筛选字段 -> 返回授权范围分页。 */
    @GetMapping("/page")
    @Operation(summary="查询工资单列表")
    @SaCheckPermission(value={"workpay:sheet:query"},type="admin")
    public ResponseDTO<PageResult<WorkpayVO>> queryPage(@Valid @ModelAttribute WorkpayQueryDTO input) {
        return ResponseDTO.ok(service.page(input));
    }

    /** 复核工资及来源 -> 按行返回工票。 */
    @GetMapping("/{id}")
    @Operation(summary="查询工资单和工票")
    @SaCheckPermission(value={"workpay:sheet:query"},type="admin")
    public ResponseDTO<WorkpayVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(id));
    }

    /** 复核单据及审计权限 -> 返回调价和过账历史。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询工资单变更历史")
    @SaCheckPermission(value={"workpay:sheet:query","support:dataChangeLog:query"},type="admin")
    public ResponseDTO<List<WorkpayVO.History>> queryHistory(@PathVariable Long id) {
        return ResponseDTO.ok(service.history(id));
    }

    /** 新建工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新建工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:add"},type="admin")
    public ResponseDTO<String> create(@Valid @RequestBody WorkpayUpdateDTO input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.save(input,true));
    }

    /** 修改工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:update"},type="admin")
    public ResponseDTO<String> update(@Valid @RequestBody WorkpayUpdateDTO input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.save(input,false));
    }

    /** 计件调价工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/adjust")
    @RepeatSubmit
    @Operation(summary="计件调价工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:adjust"},type="admin")
    public ResponseDTO<String> executeAdjust(@Valid @RequestBody WorkpayUpdateDTO.Adjustment input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.adjust(input));
    }

    /** 审核工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/approve")
    @RepeatSubmit
    @Operation(summary="审核工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:approve"},type="admin")
    public ResponseDTO<String> executeApprove(@Valid @RequestBody WorkpayUpdateDTO.Transition input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.transition(input,WorkpayAction.APPROVE));
    }

    /** 撤审工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/revoke")
    @RepeatSubmit
    @Operation(summary="撤审工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:revoke"},type="admin")
    public ResponseDTO<String> executeRevoke(@Valid @RequestBody WorkpayUpdateDTO.Transition input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.transition(input,WorkpayAction.REVOKE));
    }

    /** 月结过账工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/post")
    @RepeatSubmit
    @Operation(summary="月结过账工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:post"},type="admin")
    public ResponseDTO<String> executePost(@Valid @RequestBody WorkpayUpdateDTO.Transition input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.transition(input,WorkpayAction.POST));
    }

    /** 冲销月结工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/reverse")
    @RepeatSubmit
    @Operation(summary="冲销月结工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:reverse"},type="admin")
    public ResponseDTO<String> executeReverse(@Valid @RequestBody WorkpayUpdateDTO.Transition input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.transition(input,WorkpayAction.REVERSE));
    }

    /** 作废工资单 -> 复核当前单头、工票及授权 -> 返回单号对应的主键。 */
    @PutMapping("/void")
    @RepeatSubmit
    @Operation(summary="作废工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:void"},type="admin")
    public ResponseDTO<String> executeVoidSheet(@Valid @RequestBody WorkpayUpdateDTO.Transition input) {
        // 在工资服务内完成状态验证与事务持久化。
        return ResponseDTO.ok(service.transition(input,WorkpayAction.VOID));
    }

    /** 复核完整筛选 -> 空结果返回业务错误，否则仅输出允许的工资列。 */
    @GetMapping("/exports")
    @Operation(summary="导出工资单")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:export"},type="admin")
    public void exportExcel(@ModelAttribute @Validated(PageParam.Filter.class) WorkpayQueryDTO query,
                            HttpServletResponse response) throws IOException {
        var output=service.export(query);
        if (output.rows().isEmpty()) {
            responses.write(response,ResponseDTO.userErrorParam("当前筛选没有可导出的工资单"));
            return;
        }
        ExcelUtil.exportExcelWithDynamicColumns(response,"工票计件与工资月结.xlsx",null,output.rows(),output.columns());
    }

    /** 复核来源 -> 按持久化工票生成含单据版本的工作簿。 */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary="导出工资工票动态列")
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:export"},type="admin")
    public void exportRows(@PathVariable Long id,@RequestParam @Pattern(regexp="items") String section,
                           HttpServletResponse response) throws IOException {
        var doc=service.workbook(id,false);
        workbook.exportRows(PageModule.workpaySheet,section,doc,doc.version,response);
    }

    /** 复核来源及草稿 -> 返回原行补丁，持久化仍走单据更新。 */
    @PostMapping(value="/{id}/row-fields/import",consumes="multipart/form-data")
    @Operation(summary="预览工资工票动态列导入")
    @RepeatSubmit
    @SaCheckPermission(value={"workpay:sheet:query","workpay:sheet:update","workpay:sheet:import"},type="admin")
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRows(@PathVariable Long id,
            @RequestParam @Pattern(regexp="items") String section,@RequestParam("file") MultipartFile file) {
        var doc=service.workbook(id,true);
        return ResponseDTO.ok(workbook.previewRows(PageModule.workpaySheet,section,doc,doc.version,file));
    }
}
