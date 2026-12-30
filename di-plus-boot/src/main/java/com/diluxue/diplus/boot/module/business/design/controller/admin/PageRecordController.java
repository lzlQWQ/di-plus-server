package com.diluxue.diplus.boot.module.business.design.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.system.design.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/admin/pageFields/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@OperateLog(recordResponseData=false)
public class PageRecordController {
    private final PageRecords records;
    private final PageWorkbook workbook;

    private final WebhookService hooks;
    private final PageExtensionHistory history;
    private final PrintPreviewService previews;

    /** 只有列出的服务端处理器可以用路由的 kind 选择共表业务身份。 */
    public static boolean bindsResource(java.lang.reflect.Method handler) {
        return switch (handler.getName()) {
            case "queryReferences" -> true;
            case "queryWebhookSections", "queryWebhookRows", "sendWebhookEvents", "updateValues", "queryHistory", "queryPrintPreview" -> true;
            default -> false;
        };
    }

    /**
     * 解析实际匹配的模块 -> 在服务端逐单复核授权 -> 返回模拟排版数据。
     * @param kind 来源模块
     * @param ids 按选择顺序排列的已保存记录
     * @return 仅含可见显示值，任何一单不可读时拒绝整批
     */
    @GetMapping("/print-preview")
    @Operation(summary = "预览已保存的业务单据")
    public ResponseDTO<PrintPreviewService.PrintPreviewVO> queryPrintPreview(
            @PathVariable PageModule kind, @RequestParam List<Long> ids) throws Exception {
        // 跨模块操作权由白名单按真实路由确定，响应正文不进入操作日志。
        return ResponseDTO.ok(previews.preview(kind, ids));
    }

    /** 原业务重新授权 -> 查询当前可见的动态字段历史，禁止返回原文和未授权字段数量。 */
    @GetMapping("/{id}/history")
    @SaCheckPermission(value = {"support:dataChangeLog:query", "support:dataChangeLog:detail"}, type = "admin")
    @Operation(summary = "查询动态字段变更记录")
    public ResponseDTO<PageExtensionHistory.History> queryHistory(@PathVariable PageModule kind,
            @PathVariable Long id, @RequestParam(required = false) Long before) {
        return ResponseDTO.ok(history.query(kind, id, before));
    }

    @GetMapping("/webhook-sections")
    @Operation(summary="查询可选行通知的明细分组")
    public ResponseDTO<List<java.util.Map<String,String>>> queryWebhookSections(@PathVariable PageModule kind) {
        return ResponseDTO.ok(hooks.sections(kind.name()));
    }

    @GetMapping("/{id}/webhook-rows")
    @Operation(summary="查询已授权的通知候选行")
    public ResponseDTO<List<java.util.Map<String,String>>> queryWebhookRows(@PathVariable PageModule kind,
            @PathVariable long id, @RequestParam String section) {
        return ResponseDTO.ok(hooks.rows(kind.name(),id,section));
    }

    @PostMapping("/webhook-events")
    @Operation(summary="按已发布按钮发送业务记录通知")
    @RepeatSubmit
    public ResponseDTO<String> sendWebhookEvents(@PathVariable PageModule kind,@RequestBody WebhookService.Run input) {
        if (kind.original() || kind.projection()) throw new com.diluxue.diplus.base.common.exception.BusinessException(
                com.diluxue.diplus.base.common.code.UserErrorCode.PARAM_ERROR,"请使用业务档案原入口");
        return ResponseDTO.ok(hooks.run(kind.name(),input));
    }

    @GetMapping("/extensions")
    @Operation(summary="读取动态字段与布局")
    public ResponseDTO<PageDesignService.Schema> querySchema(@PathVariable PageModule kind) {
        return ResponseDTO.ok(records.schema(kind));
    }

    /**
     * 读取当前来源主档可见动态列及显示值。
     * 步骤一 -> 绑定真实来源与请求键 -> 步骤二 -> 由原档权限和记录范围裁剪后返回，空键只取列。
     * @param kind 路由绑定的来源模块
     * @param ids 本地来源主键，最多一百项
     * @param view 来源列表或详情的显示口径
     * @return 不包含可编辑定义、选项库和原始关联键的只读投影
     */
    @GetMapping("/references")
    @Operation(summary = "查询来源档案动态字段显示值")
    public ResponseDTO<PageRecords.References> queryReferences(@PathVariable PageModule kind,
            @RequestParam(required = false) List<Long> ids,
            @RequestParam(defaultValue = "list") PageRecords.ReferenceView view) {
        // 根据来源本身而非调用页面判定授权，响应正文沿用控制器的禁止记录策略。
        return ResponseDTO.ok(records.references(kind, ids, view));
    }

    @GetMapping("/page")
    @Operation(summary="筛选动态字段记录")
    public ResponseDTO<PageRecords.Listing> queryPage(@PathVariable PageModule kind,
            @RequestParam(required=false) String keyword,@RequestParam(required=false) String extensionFilter,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) List<Long> ids) {
        return ResponseDTO.ok(records.list(kind,keyword,extensionFilter,page,size,ids));
    }

    /**
     * 拦截排产三档对通用写入和主档文件入口的直接调用。
     *
     * 执行流程：步骤一 -> 判断模块是否属于排产三档 -> 步骤二 -> 命中时抛出参数错误引导走原档专用入口。
     *
     * @param kind 请求路径绑定的页面模块
     */
    private void rejectAps(PageModule kind) {
        // 排产三档业务写入、导出与禁用状态校验统一由原档专用服务承载。
        if (kind.aps()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请使用业务档案原入口");
        }
    }

    @PutMapping("/values")
    @Operation(summary="修改记录动态字段")
    @RepeatSubmit
    public ResponseDTO<Integer> updateValues(@PathVariable PageModule kind,@RequestBody PageRecords.Patch input) {
        // 阻止通过通用动态值接口修改排产三档或绕过禁用周期限制。
        rejectAps(kind);
        return ResponseDTO.ok(records.update(kind,List.of(input)));
    }

    @GetMapping("/export")
    @Operation(summary="导出动态字段或维护模板")
    public void exportFields(@PathVariable PageModule kind,@RequestParam(required=false) String keyword,
            @RequestParam(required=false) String extensionFilter,@RequestParam(defaultValue="false") boolean template,
            HttpServletResponse response) throws IOException {
        // 阻止通过通用入口导出排产三档主档或维护模板。
        rejectAps(kind);
        workbook.download(kind,keyword,extensionFilter,template,response);
    }

    @PostMapping(value="/import",consumes="multipart/form-data")
    @Operation(summary="导入动态字段更新")
    @RepeatSubmit
    public ResponseDTO<Integer> importFields(@PathVariable PageModule kind,@RequestPart("file") MultipartFile file) {
        // 阻止通过通用入口导入排产三档主档动态值，明细草稿走原档 row-fields 入口。
        rejectAps(kind);
        return ResponseDTO.ok(workbook.upload(kind,file));
    }
}
