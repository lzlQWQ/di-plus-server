package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.OutsideService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外协领料、退料、实耗与损耗的只读台账。原单变更只能通过对应单据入口执行。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/cooperation/outside")
@RequiredArgsConstructor
@Tag(name = "外协在外库存台账")
@OperateLog(recordResponseData = false)
public class OutsideController {
    private final OutsideService service;

    /** 核验领料行归属与备注版本 -> 仅保存已授权的独立动态备注。 */
    @PutMapping("/notes")
    @Operation(summary = "保存在外库存扩展备注")
    @SaCheckPermission(value = "cooperation:outside:query", type = "admin")
    @RepeatSubmit
    public ResponseDTO<Void> updateNote(@RequestBody @Valid ReportNoteDTO body) {
        service.saveNote(body);
        return ResponseDTO.ok();
    }

    private final ResponseUtil responses;

    /** 领料业务日期含首尾。选择单一领料类型后，可指定对应的来源动态字段。 */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
                        @Size(max = 100) String keyword, @Size(max = 160) String factory,
                        @Size(max = 160) String warehouse, @Size(max = 32) String kind,
                        Boolean hideZero, LocalDate dateStart, LocalDate dateEnd,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) String extensionFilter,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Valid @Size(max=64)
                        List<@NotNull HeaderFilter> headerFilters, @Valid PageParam.HeaderSort headerSort,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 64) String sourceSort, Boolean sourceAsc,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 6000) String noteFilter,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 64) String noteSort, Boolean noteAsc) {
        /** 不附加报表备注条件时沿用原领料筛选口径。 */
        public Query(int pageNum, int pageSize, String keyword, String factory, String warehouse, String kind,
                     Boolean hideZero, LocalDate dateStart, LocalDate dateEnd, String extensionFilter,
                     List<HeaderFilter> headerFilters, PageParam.HeaderSort headerSort, String sourceSort, Boolean sourceAsc) {
            this(pageNum, pageSize, keyword, factory, warehouse, kind, hideZero, dateStart, dateEnd,
                    extensionFilter, headerFilters, headerSort, sourceSort, sourceAsc, null, null, null);
        }
        /** 流水定位复用台账范围，不附加外层列表条件。 */
        public Query(int pageNum, int pageSize, String keyword, String factory, String warehouse, String kind,
                     Boolean hideZero, LocalDate dateStart, LocalDate dateEnd, String extensionFilter) {
            this(pageNum, pageSize, keyword, factory, warehouse, kind, hideZero, dateStart, dateEnd, extensionFilter,
                    null, null, null, null);
        }
    }

    /** 执行流程：校验筛选条件 -> 按来源与仓库取可读领料行 -> 返回在外余额及待过账占用。 */
    @GetMapping("/page")
    @Operation(summary = "查询外协在外库存台账")
    @SaCheckPermission(value = {"cooperation:outside:query", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<OutsideVO.Page> queryPage(@ModelAttribute @Valid Query query) {
        // API 与管理页均经相同身份、字段和范围裁剪。
        return ResponseDTO.ok(service.page(query));
    }

    /** 执行流程：校验领料行标识 -> 重查原仓与各级来源 -> 返回按真实过账时点倒序的流水。 */
    @GetMapping("/events")
    @Operation(summary = "查询外协领料行在外库存流水")
    @SaCheckPermission(value = {"cooperation:outside:query", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<OutsideVO.Events> queryEvents(@RequestParam @Positive Long lineId,
            @RequestParam @Min(1) @Max(1000000) int pageNum, @RequestParam @Min(1) @Max(500) int pageSize) {
        // 以原领料行定位，客户端不能指定仓库或伪造来源。
        return ResponseDTO.ok(service.events(lineId, pageNum, pageSize));
    }

    /** 执行流程：复核导出权 -> 按完整筛选取数 -> 无数据则返回业务错误，否则输出已授权列。 */
    @GetMapping("/exports")
    @Operation(summary = "导出外协在外库存台账")
    @SaCheckPermission(value = {"cooperation:outside:query", "cooperation:outside:export", "basic:warehouse:query"}, type = "admin")
    public void exportExcel(@ModelAttribute @Valid Query query, HttpServletResponse response) throws IOException {
        // 读取整份筛选结果，排除个人分页设置的影响。
        var sheet = service.export(query);
        if (sheet.rows().isEmpty()) {
            // 不向用户发送空工作簿。
            responses.write(response, ResponseDTO.userErrorParam("当前筛选条件下没有可导出的在外库存"));
            return;
        }
        // 开流前仍由通用工具复核字段目录、权限和当前会话。
        ExcelUtil.exportExcelWithDynamicColumns(response, "外协在外库存台账.xlsx", OutsideExcelVO.class,
                sheet.rows(), sheet.columns());
    }
}
