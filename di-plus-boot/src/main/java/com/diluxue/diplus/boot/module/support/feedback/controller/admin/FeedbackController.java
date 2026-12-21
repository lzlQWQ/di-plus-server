package com.diluxue.diplus.boot.module.support.feedback.controller.admin;

import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.controller.SupportBaseController;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.SwaggerTagConst;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.FeedbackAddDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.query.FeedbackQueryDTO;
import com.diluxue.diplus.base.module.support.feedback.domain.FeedbackVO;
import com.diluxue.diplus.base.module.support.feedback.service.FeedbackService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 意见反馈
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@Tag(name = SwaggerTagConst.Support.FEEDBACK)
@OperateLog
@RestController
@RequestMapping("/admin/support/feedback")
public class FeedbackController extends SupportBaseController {

    @Resource
    private FeedbackService feedbackService;

    @Operation(summary = "意见反馈-分页查询")
    @GetMapping("/page")
    /**
     * 分页查询意见反馈。
     *
     * 执行流程：步骤一 -> 绑定查询参数并校验 -> 步骤二 -> 调用反馈服务分页查询 -> 步骤三 -> 返回统一响应。
     *
     * @param queryDTO 分页及筛选条件
     * @return 意见反馈分页结果
     */
    @SaCheckPermission(value = "support:feedback:query", type = "admin")
    public ResponseDTO<PageResult<FeedbackVO>> queryPage(@ModelAttribute @Valid FeedbackQueryDTO queryDTO) {
        return ResponseDTO.ok(feedbackService.queryPage(queryDTO));
    }

    @Operation(summary = "意见反馈-新增")
    @PostMapping
    /**
     * 新增意见反馈。
     *
     * 执行流程：步骤一 -> 校验反馈表单 -> 步骤二 -> 获取当前用户并调用反馈服务保存 -> 步骤三 -> 返回统一响应。
     *
     * @param addDTO 反馈内容
     * @return 新增操作结果
     */
    @SaCheckPermission(value = "support:feedback:add", type = "admin")
    public ResponseDTO<String> create(@RequestBody @Valid FeedbackAddDTO addDTO) {
        RequestUser user = RequestUtil.getRequestUser();
        return ResponseDTO.ok(feedbackService.add(addDTO, user));
    }
}
