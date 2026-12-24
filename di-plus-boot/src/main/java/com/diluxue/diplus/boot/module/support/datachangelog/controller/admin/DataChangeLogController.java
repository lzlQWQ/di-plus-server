package com.diluxue.diplus.boot.module.support.datachangelog.controller.admin;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogExcelVO;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.DateFormatterEnum;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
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
 * 数据变动记录管理接口。
 *
 * @author lzl
 * @since 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.DATA_CHANGE_LOG)
@OperateLog
@RestController
@RequestMapping("/admin/support/dataChangeLog")
public class DataChangeLogController extends SupportBaseController {

    private static final String RAW_PERMISSION = "support:dataChangeLog:raw";
    private static final String DEFAULT_EXPORT_USER = "系统用户";
    private static final String EXPORT_FILE_NAME = "数据变更日志.xlsx";
    private static final String EXPORT_SHEET_NAME = "数据变更日志";

    @Resource
    private DataChangeLogService dataChangeLogService;

    @Operation(summary = "分页查询数据变更日志")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:dataChangeLog:query", type = "admin")
    public ResponseDTO<PageResult<DataChangeLogVO>> queryPage(@Valid @ModelAttribute DataChangeLogQueryDTO queryDTO) {
        return ResponseDTO.ok(dataChangeLogService.queryPage(queryDTO));
    }

    @Operation(summary = "数据变更日志详情")
    @GetMapping("/{id}")
    @SaCheckPermission(value = "support:dataChangeLog:detail", type = "admin")
    public ResponseDTO<DataChangeLogVO> queryDetail(@PathVariable Long id) {
        boolean includeRawData = StpAdminUtil.getLogic().hasPermission(RAW_PERMISSION);
        return ResponseDTO.ok(dataChangeLogService.queryDetail(id, includeRawData));
    }

    @Operation(summary = "导出数据变更日志")
    @GetMapping("/exports")
    @SaCheckPermission(value = "support:dataChangeLog:export", type = "admin")
    public void export(@Valid @ModelAttribute DataChangeLogQueryDTO queryDTO, HttpServletResponse response) throws IOException {
        List<DataChangeLogExcelVO> result = dataChangeLogService.queryExport(queryDTO);
        // 响应头未写入时交给统一异常处理器返回标准业务错误。
        if (result.isEmpty()) throw new BusinessException(UserErrorCode.PARAM_ERROR, "没有符合条件的变更日志");
        RequestUser currentUser = RequestUtil.getRequestUser();
        String userName = currentUser == null ? DEFAULT_EXPORT_USER : currentUser.getUserName();
        String exportTime = DateUtil.format(DateUtil.now(), DateFormatterEnum.YMD_HMS);
        String watermark = "导出人：" + userName + "；导出时间：" + exportTime;
        ExcelUtil.exportExcelWithWatermark(response, EXPORT_FILE_NAME, EXPORT_SHEET_NAME, DataChangeLogExcelVO.class,
                result, watermark);
    }
}
