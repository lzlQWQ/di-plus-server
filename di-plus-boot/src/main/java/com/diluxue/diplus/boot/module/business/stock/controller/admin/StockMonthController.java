package com.diluxue.diplus.boot.module.business.stock.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthExcelVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockMonthVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockMonthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 成品月结及反月结，同一仓库按自然月独立推进。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/stock/month")
@RequiredArgsConstructor
@Tag(name = "成品月结报表")
@OperateLog(recordResponseData = false)
public class StockMonthController {
    /** 固定年月格式，拒绝无效年月及日期后缀。 */
    private static final String MONTH = "[1-9][0-9]{3}-(0[1-9]|1[0-2])";

    private final StockMonthService service;
    private final ResponseUtil responses;

    /** 明细筛选不会改变整仓封账范围。 */
    public record Query(@NotNull @Positive Long warehouseId, @NotBlank @Pattern(regexp = MONTH) String month,
            @Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
            @Size(max = 255) String keyword, @Size(max = 255) String color, @Size(max = 255) String size,
            @Size(max = 255) String po, Boolean hideZero,
            @Schema(description = "品牌名称模糊匹配", example = "春山") @Size(max = 255) String brandName,
            @Schema(description = "子款号模糊匹配", example = "A01") @Size(max = 255) String subItemCode,
            @Schema(description = "子款名模糊匹配", example = "短款") @Size(max = 255) String subItemName) {}

    /** 月结仅接受仓库、月份、整仓状态版本和是否连续补结。 */
    public record Change(@NotNull @Positive Long warehouseId, @NotBlank @Pattern(regexp = MONTH) String month,
            @NotNull @PositiveOrZero Integer version, Boolean catchUp) {}

    /** 解析仓库筛选 -> 仅返回当前账号可查询的实际仓库。 */
    @GetMapping("/options/warehouseId")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"})
    @Operation(summary = "查询成品月结仓库选项")
    public ResponseDTO<List<SelectOptionVO>> queryOptions(@RequestParam(required = false) @Size(max = 100) String keyword) {
        // 用已授权仓库名称和编码匹配。
        return ResponseDTO.ok(service.options(keyword));
    }

    /** 校验年月 -> 按流水重算授权批次 -> 返回当前封账状态和分页。 */
    @GetMapping("/page")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"})
    @Operation(summary = "查询成品月结报表和试算")
    public ResponseDTO<StockMonthVO.Page> queryPage(@Valid Query query) {
        // 本月允许试算，不能提前封账。
        return ResponseDTO.ok(service.page(query));
    }

    /** 按筛选查全量 -> 空数据返回业务错误，否则交由统一工具导出。 */
    @GetMapping("/exports")
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:export"})
    @Operation(summary = "导出成品月结报表")
    public void exportExcel(@Valid Query query, HttpServletResponse response) throws IOException {
        // 在建立文件流之前复核导出权限。
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            // 不生成空工作簿。
            responses.write(response, ResponseDTO.userErrorParam("当前仓库和月份没有可导出的成品记录"));
            return;
        }
        // 期间状态列使用统一授权模型，明细列已经过来源和当前页面双重校验。
        ExcelUtil.exportExcelWithDynamicColumns(response, "成品月结报表.xlsx", StockMonthExcelVO.class,
                sheet.rows(), sheet.columns());
    }

    /** 获得防重票据 -> 对整个仓库执行月结或连续补结。 */
    @PostMapping("/closures")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:close"})
    @Operation(summary = "成品月结或连续补月结")
    public ResponseDTO<Void> createClosure(@Valid @RequestBody Change change) {
        // 全部期间成功后才返回。
        service.change(change, true);
        return ResponseDTO.ok();
    }

    /** 获得防重票据 -> 仅允许反结最后已结月。 */
    @PostMapping("/reversals")
    @RepeatSubmit
    @SaCheckPermission(type = "admin", value = {"stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query", "stock:month:reopen"})
    @Operation(summary = "成品反月结")
    public ResponseDTO<Void> createReversal(@Valid @RequestBody Change change) {
        // 反结不回写任何库存流水。
        service.change(change, false);
        return ResponseDTO.ok();
    }
}
