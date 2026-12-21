package com.diluxue.diplus.boot.module.support.changelog.controller.admin;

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
import com.diluxue.diplus.base.module.support.changelog.domain.dto.query.ChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.changelog.domain.vo.ChangeLogVO;
import com.diluxue.diplus.base.module.support.changelog.service.ChangeLogService;
import org.springframework.web.bind.annotation.*;

/**
 * 系统更新日志 Controller
 *
 * @author lzl
 * @date 2026-08-19
 */

@OperateLog
@RestController
@Tag(name = SwaggerTagConst.Support.CHANGE_LOG)
@RequestMapping("/admin/support/changeLog")
public class ChangeLogController extends SupportBaseController {

    @Resource
    private ChangeLogService changeLogService;

    @Operation(summary = "分页查询")
    @GetMapping("/page")
    /**
     * 按条件分页查询变更日志。
     *
     * 执行流程：步骤一 -> 绑定查询参数并校验 -> 步骤二 -> 调用日志服务分页查询 -> 步骤三 -> 返回统一响应。
     *
     * @param queryDTO 分页及筛选条件
     * @return 变更日志分页结果
     */
    @SaCheckPermission(value = "support:changeLog:query", type = "admin")
    public ResponseDTO<PageResult<ChangeLogVO>> queryPage(@ModelAttribute @Valid ChangeLogQueryDTO queryDTO) {
        // 调用日志服务按筛选条件分页查询，保持分页元数据和权限处理集中在服务层
        return ResponseDTO.ok(changeLogService.queryPage(queryDTO));
    }


    @Operation(summary = "变更内容详情")
    @GetMapping("/{id}")
    /**
     * 根据标识查询变更日志详情。
     *
     * 执行流程：步骤一 -> 接收路径中的日志标识 -> 步骤二 -> 调用日志服务读取详情 -> 步骤三 -> 返回统一响应。
     *
     * @param id 变更日志标识
     * @return 变更日志详情
     */
    @SaCheckPermission(value = "support:changeLog:query", type = "admin")
    public ResponseDTO<ChangeLogVO> queryDetail(@PathVariable Long id) {
        // 调用日志服务读取指定记录，复用既有详情查询和权限校验
        return ResponseDTO.ok(changeLogService.getById(id));
    }
}
