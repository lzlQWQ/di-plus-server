package com.diluxue.diplus.boot.module.support.file.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import org.springframework.web.bind.annotation.*;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.FILE)
@RequestMapping("/admin/support/file")
public class AdminFileController extends SupportBaseController {

    @Resource
    private FileService fileService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:file:query", type = "admin")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param queryDTO 请求参数
     * @return 端点处理结果
     */
    public ResponseDTO<PageResult<FileVO>> queryPage(@ModelAttribute @Valid FileQueryDTO queryDTO) {
        return ResponseDTO.ok(fileService.queryPage(queryDTO));
    }

}
