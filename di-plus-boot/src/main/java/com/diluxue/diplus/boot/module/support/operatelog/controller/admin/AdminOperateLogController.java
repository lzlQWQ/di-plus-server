package com.diluxue.diplus.boot.module.support.operatelog.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.operatelog.OperateLogService;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogVO;
import com.diluxue.diplus.base.module.support.operatelog.domain.dto.query.OperateLogQueryDTO;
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
 * 操作日志管理接口。
 *
 * @author lzl
 * @since 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.OPERATE_LOG)
@RequestMapping("/admin/support/operateLog")
public class AdminOperateLogController extends SupportBaseController {

    private static final String EXPORT_FILE_NAME = "操作日志.xlsx";
    private static final String EXPORT_SHEET_NAME = "操作日志";

    @Resource
    private OperateLogService operateLogService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:operateLog:query", type = "admin")
    public ResponseDTO<PageResult<OperateLogVO>> queryPage(@Valid @ModelAttribute OperateLogQueryDTO queryDTO) {
        return ResponseDTO.ok(operateLogService.queryPage(queryDTO));
    }

    @Operation(summary = "详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "support:operateLog:detail", type = "admin")
    public ResponseDTO<OperateLogVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(operateLogService.detail(id));
    }

    @Operation(summary = "导出操作日志")
    @GetMapping("/exports")
    @SaCheckPermission(value = "support:operateLog:export", type = "admin")
    public void export(@Valid @ModelAttribute OperateLogQueryDTO queryDTO, HttpServletResponse response) throws IOException {
        List<OperateLogVO> result = operateLogService.queryExport(queryDTO);
        String watermark = AdminRequestUtil.getRequestUser().getRealName()
                + DateUtil.format(DateUtil.now(), DateFormatterEnum.YMD_HMS);
        ExcelUtil.exportExcelWithWatermark(response, EXPORT_FILE_NAME, EXPORT_SHEET_NAME, OperateLogVO.class, result, watermark);
    }

    @Operation(summary = "分页查询当前登录人信息")
    @GetMapping("/current/page")
    @SaCheckPermission(value = "support:operateLog:query", type = "admin")
    public ResponseDTO<PageResult<OperateLogVO>> queryCurrentPage(@Valid @ModelAttribute OperateLogQueryDTO queryDTO) {
        RequestUser requestUser = RequestUtil.getRequestUser();
        queryDTO.setOperateUserId(requestUser.getUserId());
        queryDTO.setOperateUserType(requestUser.getUserType().getValue());
        return ResponseDTO.ok(operateLogService.queryPage(queryDTO));
    }
}
