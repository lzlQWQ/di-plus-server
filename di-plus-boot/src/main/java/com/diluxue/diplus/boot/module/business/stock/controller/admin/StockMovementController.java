package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.query.StockMovementQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMovementVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMovementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 收发单据明细、待收发和分组汇总。单据来源权限由服务按实际类别复核。
 * @author DiPlus
 * @since 2026/12/29
 */
@RestController
@RequestMapping("/admin/stock/movement")
@RequiredArgsConstructor
@OperateLog(recordResponseData = false)
@Tag(name = "收发单据分析")
public class StockMovementController {
    private final StockMovementService service;
    private final ResponseUtil responses;

    /** 限制来源和筛选字段后返回当前页。 */
    @GetMapping("/page")
    @SaCheckPermission(value = "stock:movement:query", type = "admin")
    @Operation(summary = "查询收发单据分析")
    public ResponseDTO<StockMovementVO> queryPage(@Valid @ModelAttribute StockMovementQueryDTO query) {
        return ResponseDTO.ok(service.page(query));
    }

    /** 导出复用全部筛选条件及原单权限。 */
    @GetMapping("/exports")
    @SaCheckPermission(value = {"stock:movement:query", "stock:movement:export"}, type = "admin")
    @Operation(summary = "导出收发单据分析")
    public void exportExcel(@Valid @ModelAttribute StockMovementQueryDTO query, HttpServletResponse response) throws IOException {
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的收发明细"));
            return;
        }
        ExcelUtil.exportExcelWithDynamicColumns(response, query.getKind().title + "·收发分析.xlsx", null,
                sheet.rows(), sheet.columns());
    }
}
