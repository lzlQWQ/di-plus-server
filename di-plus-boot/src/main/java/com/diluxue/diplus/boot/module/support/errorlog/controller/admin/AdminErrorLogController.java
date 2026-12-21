package com.diluxue.diplus.boot.module.support.errorlog.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogService;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogVO;
import com.diluxue.diplus.base.module.support.errorlog.domain.dto.query.ErrorLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.util.AdminRequestUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 错误日志只读管理接口。
 *
 * @author lzl
 * @since 2026/08/30
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.ERROR_LOG)
@RequestMapping("/admin/support/errorLog")
public class AdminErrorLogController extends SupportBaseController {

    private static final String STACK_PERMISSION = "support:errorLog:stack";
    private static final String EXPORT_FILE_NAME = "错误日志.xlsx";
    private static final String EXPORT_SHEET_NAME = "错误日志";

    @Resource
    private ErrorLogService errorLogService;

    @Operation(summary = "分页查询错误日志")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:errorLog:query", type = "admin")
    public ResponseDTO<PageResult<ErrorLogVO>> queryPage(@Valid @ModelAttribute ErrorLogQueryDTO queryDTO) {
        return ResponseDTO.ok(errorLogService.queryPage(queryDTO));
    }

    @Operation(summary = "错误日志详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "support:errorLog:detail", type = "admin")
    public ResponseDTO<ErrorLogVO> queryDetail(@PathVariable Long id) {
        boolean includeStack = StpAdminUtil.getLogic().hasPermission(STACK_PERMISSION);
        return ResponseDTO.ok(errorLogService.queryDetail(id, includeStack));
    }

    @Operation(summary = "导出错误日志")
    @GetMapping("/exports")
    @SaCheckPermission(value = "support:errorLog:export", type = "admin")
    public void export(@Valid @ModelAttribute ErrorLogQueryDTO queryDTO, HttpServletResponse response) throws IOException {
        List<ErrorLogVO> result = errorLogService.queryExport(queryDTO);
        String watermark = AdminRequestUtil.getRequestUser().getRealName()
                + DateUtil.format(DateUtil.now(), DateFormatterEnum.YMD_HMS);
        ExcelUtil.exportExcelWithWatermark(response, EXPORT_FILE_NAME, EXPORT_SHEET_NAME, ErrorLogVO.class,
                result, watermark);
    }
}
