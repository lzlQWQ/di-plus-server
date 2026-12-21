package com.diluxue.diplus.boot.module.support.message.controller.admin;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageVO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageReadDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
/** 个人消息查询和阅读接口。 @author lzl @since 2026/09/22 */
@OperateLog
@RestController
@RequiredArgsConstructor
@Tag(name = SwaggerTagConst.Support.MESSAGE)
@RequestMapping("/admin/support/message")
public class BusinessMessageController extends SupportBaseController {
    private final BusinessMessageService businessMessageService;
    /** 查询本人消息。执行流程：绑定参数 -> 调用限定身份的服务 -> 包装响应。 @param queryDTO 筛选条件 @return 个人消息分页 */
    @Operation(summary = "分页查询我的消息")
    @GetMapping("/page")
    @SaCheckPermission(value = "support:message:query", type = "admin")
    public ResponseDTO<PageResult<BusinessMessageVO>> queryPage(@ModelAttribute @Valid BusinessMessageQueryDTO queryDTO) {
        // 接收者条件由服务从认证上下文确定。
        return ResponseDTO.ok(businessMessageService.queryMyPage(queryDTO));
    }
    /** 统计本人未读。执行流程：调用认证统计 -> 包装响应。 @return 未读数量 */
    @Operation(summary = "查询未读消息数量")
    @GetMapping("/unread-count")
    @SaCheckPermission(value = "support:message:query", type = "admin")
    public ResponseDTO<Long> queryUnreadCount() {
        // 不接收客户端提供的人员标识。
        return ResponseDTO.ok(businessMessageService.getMyUnreadCount());
    }
    /** 标记本人已读。执行流程：校验请求 -> 调用受控更新 -> 包装响应。 @param form 消息标识 @return 更新结果 */
    @Operation(summary = "更新已读")
    @PutMapping("/status")
    @SaCheckPermission(value = "support:message:update", type = "admin")
    public ResponseDTO<String> markRead(@Valid @RequestBody BusinessMessageReadDTO form) {
        // SQL 内校验消息接收人，失败通过统一异常链返回。
        businessMessageService.markMyRead(form.getId());
        // 只有更新成功或本人重复已读才返回成功。
        return ResponseDTO.ok();
    }
}
