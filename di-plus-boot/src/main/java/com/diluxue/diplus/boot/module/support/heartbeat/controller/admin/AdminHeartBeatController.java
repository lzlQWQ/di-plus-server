package com.diluxue.diplus.boot.module.support.heartbeat.controller.admin;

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
import com.diluxue.diplus.base.module.support.heartbeat.HeartBeatService;
import com.diluxue.diplus.base.module.support.heartbeat.domain.dto.query.HeartBeatRecordQueryDTO;
import com.diluxue.diplus.base.module.support.heartbeat.domain.HeartBeatRecordVO;
import org.springframework.web.bind.annotation.*;

/**
 * 心跳记录
 *
 * @author lzl
 * @date 2026-08-19
 */
@Tag(name = SwaggerTagConst.Support.HEART_BEAT)
@OperateLog
@RestController
@RequestMapping("/admin/support/heartBeat")
public class AdminHeartBeatController extends SupportBaseController {

    @Resource
    private HeartBeatService heartBeatService;

    @GetMapping("/page")
    @Operation(summary = "查询心跳记录")
    /**
     * Controller 端点 queryPage 的资源操作入口。
     *
     * 执行流程：步骤一 -> 接收并校验请求参数 -> 步骤二 -> 调用对应服务完成资源操作 -> 步骤三 -> 返回统一响应或写入响应结果。
     *
     * @param pageParam 请求参数
     * @return 端点处理结果
     */
    @SaCheckPermission(value = "support:heartBeat:query", type = "admin")
    public ResponseDTO<PageResult<HeartBeatRecordVO>> queryPage(@ModelAttribute @Valid HeartBeatRecordQueryDTO pageParam) {
        return ResponseDTO.ok(heartBeatService.queryPage(pageParam));
    }

}
