package com.diluxue.diplus.boot.module.business.finance.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerExcelVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceLedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 以记账事件为唯一发生额依据的只读往来报表。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/finance/ledger")
@Tag(name = "往来台账与季度对账")
@OperateLog(recordResponseData = false)
public class FinanceLedgerController {
    private final FinanceLedgerService service;

    /** 核验记账流水归属与备注版本 -> 仅保存已授权的独立动态备注。 */
    @PutMapping("/notes")
    @Operation(summary = "保存往来台账扩展备注")
    @SaCheckPermission(value = "finance:ledger:query", type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> updateNote(@RequestBody @Valid ReportNoteDTO body) {
        service.saveNote(body);
        return ResponseDTO.ok();
    }

    /** 验证记账区间 -> 查询有权来源的发生额、余额、流水或自然季度汇总。 */
    @GetMapping("/page")
    @Operation(summary = "查询应收应付发生额、余额、台账与季度对账")
    @SaCheckPermission(value = "finance:ledger:query", type = "admin")
    public ResponseDTO<PageResult<FinanceLedgerVO>> queryPage(@Valid @ModelAttribute FinanceLedgerQueryDTO query) {
        // 先做来源裁剪与聚合，再返回分页结果。
        return ResponseDTO.ok(service.queryPage(query));
    }

    /** 复核导出范围 -> 将全部匹配的授权行交给受控工作簿，空结果由业务层拒绝。 */
    @GetMapping("/exports")
    @Operation(summary = "导出应收应付发生额、余额、台账与季度对账")
    @SaCheckPermission(value = {"finance:ledger:query", "finance:ledger:export"}, type = "admin")
    public void exportExcel(@Validated(PageParam.Filter.class) @ModelAttribute FinanceLedgerQueryDTO query,
                            HttpServletResponse response) throws IOException {
        // 无动态列时仅保留所选视图的实际列，来源动态值须在导出前按原单授权重新读取。
        var sheet = service.export(query);
        // 标题仅来自受控枚举。
        String file = query.getView().getDesc() + (query.getOpenAsOf() == null ? ""
                : "-" + query.getOpenAsOf().format(DateFormatterEnum.YMDHMS.getFormatter())) + ".xlsx";
        if (sheet.dynamic().isEmpty()) {
            // 由通用导出再复核列权限。
            ExcelUtil.exportExcel(response, file, FinanceLedgerExcelVO.class, sheet.rows(), sheet.columns());
        } else {
            // 来源动态值仅追加在本视图已有列之后，不重新引入其他视图或不可见来源的列。
            ExcelUtil.exportExcelWithDynamicColumns(response, file, FinanceLedgerExcelVO.class,
                    sheet.rows(), sheet.columns(), sheet.dynamic());
        }
    }
}
