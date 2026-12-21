package com.diluxue.diplus.boot.module.support.loginlog.controller.admin;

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
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogVO;
import com.diluxue.diplus.base.module.support.loginlog.domain.dto.query.LoginLogQueryDTO;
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
 * 登录日志管理接口。
 *
 * @author lzl
 * @since 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.LOGIN_LOG)
@RequestMapping("/admin/support/loginLog")
public class AdminLoginLogController extends SupportBaseController {

    private static final String EXPORT_FILE_NAME = "登录日志.xlsx";
    private static final String EXPORT_SHEET_NAME = "登录日志";

    @Resource
    private LoginLogService loginLogService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:loginLog:query", type = "admin")
    public ResponseDTO<PageResult<LoginLogVO>> queryPage(@Valid @ModelAttribute LoginLogQueryDTO queryDTO) {
        return ResponseDTO.ok(loginLogService.queryPage(queryDTO));
    }

    @Operation(summary = "登录日志详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "support:loginLog:detail", type = "admin")
    public ResponseDTO<LoginLogVO> queryDetail(@PathVariable Long id) {
        return ResponseDTO.ok(loginLogService.queryDetail(id));
    }

    @Operation(summary = "导出登录日志")
    @GetMapping("/exports")
    @SaCheckPermission(value = "support:loginLog:export", type = "admin")
    public void export(@Valid @ModelAttribute LoginLogQueryDTO queryDTO, HttpServletResponse response) throws IOException {
        List<LoginLogVO> result = loginLogService.queryExport(queryDTO);
        String watermark = AdminRequestUtil.getRequestUser().getRealName()
                + DateUtil.format(DateUtil.now(), DateFormatterEnum.YMD_HMS);
        ExcelUtil.exportExcelWithWatermark(response, EXPORT_FILE_NAME, EXPORT_SHEET_NAME, LoginLogVO.class, result, watermark);
    }

    @Operation(summary = "分页查询当前登录人信息")
    @GetMapping("/current/page")
    @SaCheckPermission(value = "support:loginLog:query", type = "admin")
    public ResponseDTO<PageResult<LoginLogVO>> queryCurrentPage(@Valid @ModelAttribute LoginLogQueryDTO queryDTO) {
        RequestUser requestUser = RequestUtil.getRequestUser();
        queryDTO.setUserId(requestUser.getUserId());
        queryDTO.setUserType(requestUser.getUserType().getValue());
        return ResponseDTO.ok(loginLogService.queryPage(queryDTO));
    }
}
