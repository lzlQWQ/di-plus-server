package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.diluxue.diplus.boot.module.business.finance.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 请求路径只接受往来财务业务枚举，各方法在服务层校验独立操作和范围。
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/finance/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="往来财务管理")
@OperateLog(recordResponseData=false)
public class FinanceController {
    private final FinanceService service;
    private final FinanceMatchService matching;
    private final PageWorkbook workbook;

    /** 按单据方向核对来源、往来单位、币种和可用余额。 */
    @GetMapping("/origins")
    @Operation(summary="选择预付、对账或核销来源")
    public ResponseDTO<List<FinanceVO.Origin>> queryOrigins(@PathVariable FinanceKind kind,
             @RequestParam @NotBlank @Size(max=32) String sourceType,
             @RequestParam @NotBlank @Size(max=16) String partnerType,
             @RequestParam @Positive Long partnerId, @RequestParam @Positive Long currencyId,
             @RequestParam(required=false) @Size(max=100) String keyword) {
        return ResponseDTO.ok(service.origins(kind, sourceType, partnerType, partnerId, currencyId, keyword));
    }

    /** 绑定分页与筛选条件 -> 按授权范围返回单据及总数。 */
    @GetMapping("/page")
    @Operation(summary="查询往来财务业务单据列表")
    public ResponseDTO<FinanceVO.Listing> queryPage(@PathVariable FinanceKind kind, @Valid @ModelAttribute FinanceQueryDTO query) {
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.page(kind,query));
    }

    /** 读取原单 -> 汇总已授权的单头、行和关联标签。 */
    @GetMapping("/{id}")
    @Operation(summary="查询往来财务业务单据详情")
    public ResponseDTO<FinanceVO> queryDetail(@PathVariable FinanceKind kind, @PathVariable Long id) {
        // 只输出已裁剪的单头、关联名称与明细。
        return ResponseDTO.ok(new FinanceVO(service.detail(kind,id)));
    }

    /** 绑定关联字段和已选主键 -> 读取有权选择的有效候选。 */
    @GetMapping("/{field}/options")
    @Operation(summary="查询财务单据的关联选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@PathVariable FinanceKind kind, @PathVariable String field,
            @RequestParam(required=false) String partnerType, @RequestParam(required=false) @Size(max=100) String keyword,
            @RequestParam(required=false) @Positive Long partnerId, @RequestParam(required=false) @Positive Long processId,
            @RequestParam(required=false) @Positive Long selectedId) {
        if (FinanceExpenseSources.extra(field)) {
            return ResponseDTO.ok(service.expenseOptions(kind, field, partnerType, partnerId, processId, keyword, selectedId));
        }
        // 来源类型只适用于往来档案，服务层按模块核对。
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.options(kind, field, partnerType, keyword, selectedId));
    }

    /** 核对对象和来源字段 -> 仅返回档案中可选的有效科目。 */
    @GetMapping("/partners/{id}/subject")
    @Operation(summary="查询往来对象默认凭证科目")
    public ResponseDTO<FinanceVO.Subject> queryPartnerSubject(@PathVariable FinanceKind kind, @PathVariable @Positive Long id,
                                                             @RequestParam String partnerType) {
        return ResponseDTO.ok(service.partnerSubject(kind, id, partnerType));
    }

    /** 核验双方范围 -> 展示有效与历史关联。 */
    @GetMapping("/{id}/matches")
    @Operation(summary="查询双向核销明细及可用额")
    public ResponseDTO<FinanceVO.MatchPage> queryMatches(@PathVariable FinanceKind kind, @PathVariable @Positive Long id) {
        return ResponseDTO.ok(matching.page(kind, id));
    }

    /** 按原单匹配目标类型、对象和币种 -> 排除无可用额的单据。 */
    @GetMapping("/{id}/matches/candidates")
    @Operation(summary="查询可用于异常费用挂账、预收或预付核销的单据")
    public ResponseDTO<List<FinanceVO.Match>> queryCandidates(@PathVariable FinanceKind kind, @PathVariable @Positive Long id,
                                                              @RequestParam(required=false) @Size(max=100) String keyword) {
        return ResponseDTO.ok(matching.candidates(kind, id, keyword));
    }

    /** 检查双边额度 -> 草稿预占。 */
    @PostMapping("/matches")
    @RepeatSubmit
    @Operation(summary="新增核销草稿")
    public ResponseDTO<String> createMatch(@PathVariable FinanceKind kind, @Valid @RequestBody FinanceUpdateDTO.Match input) {
        return ResponseDTO.ok(matching.save(kind, input, true));
    }

    /** 复核版本和剩余额度 -> 修改核销草稿。 */
    @PutMapping("/matches")
    @RepeatSubmit
    @Operation(summary="修改核销草稿")
    public ResponseDTO<String> updateMatch(@PathVariable FinanceKind kind, @Valid @RequestBody FinanceUpdateDTO.Match input) {
        return ResponseDTO.ok(matching.save(kind, input, false));
    }

    /** 锁定原单与目标 -> 按独立授权流转核销。 */
    @PostMapping("/matches/transitions/{matchAction}")
    @RepeatSubmit
    @Operation(summary="确认、撤回或作废核销")
    public ResponseDTO<String> executeMatch(@PathVariable FinanceKind kind, @PathVariable String matchAction,
                                            @Valid @RequestBody FinanceUpdateDTO.Transition input) {
        return ResponseDTO.ok(matching.transition(kind, matchAction, input));
    }

    /** 按详情范围核验原单 -> 返回该单近期的变更摘要。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询往来财务单据变更记录")
    public ResponseDTO<List<FinanceVO.History>> queryHistory(@PathVariable FinanceKind kind, @PathVariable Long id) {
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.history(kind,id));
    }

    /** 绑定草稿 -> 保存财务单据 -> 返回字符串主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新建往来财务业务单据")
    public ResponseDTO<String> createRecord(@PathVariable FinanceKind kind, @Valid @RequestBody FinanceUpdateDTO input) {
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.save(kind,input,true));
    }

    /** 绑定原版本 -> 锁定草稿并保存头、行和动态字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改往来财务业务单据")
    public ResponseDTO<String> updateRecord(@PathVariable FinanceKind kind, @Valid @RequestBody FinanceUpdateDTO input) {
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.save(kind,input,false));
    }

    /** 读取单据标识和版本 -> 按独立授权执行审核、作废、过账或冲销。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary="流转往来财务业务单据")
    public ResponseDTO<String> executeTransition(@PathVariable FinanceKind kind, @PathVariable String transition,
            @Valid @RequestBody FinanceUpdateDTO.Transition input) {
        // 按路径指定的财务模块执行授权和范围校验。
        return ResponseDTO.ok(service.transition(kind,transition,input));
    }

    /**
     * 执行流程：核对单据和明细可见范围 -> 校验导出权限和可见动态列 -> 写入固定行键、版本和授权单元格。
     * @param kind 单据类型
     * @param id 已保存单据主键
     * @param section 已登记的明细组
     * @param response 接收工作簿的下载响应
     * @throws IOException 写入下载流失败
     */
    @GetMapping("/{id}/row-fields/export")
    @Operation(summary = "导出往来财务单据明细动态列")
    public void exportRowFields(@PathVariable FinanceKind kind, @PathVariable Long id,
                                @RequestParam String section, HttpServletResponse response) throws IOException {
        // 原始实体只在服务端提供已验证的行身份与版本，不直接序列化。
        var document = service.workbook(kind, id, false);
        // 由通用工作簿筛选授权动态列，禁止输出原始业务字段。
        workbook.exportRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), response);
    }

    /**
     * 执行流程：核对修改范围和状态 -> 复核页面版本、单据版本和稳定行键 -> 返回可编辑列的草稿补丁。
     * @param kind 单据类型
     * @param id 已保存单据主键
     * @param section 已登记的明细组
     * @param file 该单导出的工作簿
     * @return 明细主键、动态字段键和值的映射，任一越权或版本不符拒绝整批
     */
    @PostMapping(value = "/{id}/row-fields/import", consumes = "multipart/form-data")
    @Operation(summary = "预览往来财务单据明细动态列，随原单保存生效")
    @RepeatSubmit
    public ResponseDTO<Map<String,Map<String,List<String>>>> previewRowFields(
            @PathVariable FinanceKind kind, @PathVariable Long id, @RequestParam String section,
            @RequestParam("file") MultipartFile file) {
        // 不允许用本人关联带来的只读范围导入明细。
        var document = service.workbook(kind, id, true);
        // 导入仅回传按原行主键定位的动态列修改内容。
        return ResponseDTO.ok(workbook.previewRows(PageModule.valueOf(kind.resource), section, document, document.getVersion(), file));
    }
}
