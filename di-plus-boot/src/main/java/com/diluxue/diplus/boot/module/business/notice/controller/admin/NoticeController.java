package com.diluxue.diplus.boot.module.business.notice.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO;
import com.diluxue.diplus.boot.module.business.notice.domain.vo.NoticeVO;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 面料与辅料领料通知单，按路径指定的业务入口独立校验权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/notice/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@Tag(name = "领料通知")
@OperateLog(recordResponseData = false)
public class NoticeController {
    private final NoticeService service;

    /** 绑定筛选与分页 -> 返回有权查看的单据和匹配总数。 */
    @GetMapping("/page")
    @Operation(summary = "查询领料通知单列表")
    public ResponseDTO<NoticeVO.Listing> queryPage(@PathVariable NoticeKind kind, @Valid Query query) {
        // 列表与导出共用记录范围及动态筛选条件。
        return ResponseDTO.ok(service.page(kind, query));
    }

    /** 定位当前入口下的单据 -> 按查看权限返回单头、通知明细和分配批次。 */
    @GetMapping("/{id}")
    @Operation(summary = "查询领料通知单详情")
    public ResponseDTO<NoticeVO> queryDetail(@PathVariable NoticeKind kind, @PathVariable @Positive Long id) {
        // 服务已经裁剪受限键，响应不再拼接来源属性。
        return ResponseDTO.ok(new NoticeVO(service.detail(kind, id)));
    }

    /** 指明目标字段和来源 -> 返回有权使用的需求、仓库或批次。 */
    @GetMapping("/options")
    @Operation(summary = "查询领料通知单的来源、仓库与可配批次")
    public ResponseDTO<List<Map<String, Object>>> queryOptions(@PathVariable NoticeKind kind, @Valid OptionQuery query) {
        // 需求由订单、BOM 和生产行组成复合键，并携带可领数量，不可按通用 Long 选项传输。
        return ResponseDTO.ok(service.options(kind, query));
    }

    /** 复核单据查看范围 -> 返回本单近期变更摘要。 */
    @GetMapping("/{id}/history")
    @Operation(summary = "查询领料通知单变更记录")
    public ResponseDTO<List<NoticeVO.History>> queryHistory(@PathVariable NoticeKind kind, @PathVariable @Positive Long id) {
        // 由服务复核历史记录权限，拒绝原始审计内容透传。
        return ResponseDTO.ok(service.history(kind, id));
    }

    /** 绑定新增表单 -> 按当前入口的新增填写权限保存草稿并返回字符串主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary = "创建领料通知单")
    public ResponseDTO<String> createRecord(@PathVariable NoticeKind kind, @Valid @RequestBody NoticeUpdateDTO input) {
        // 新单使用独立的新增字段授权，业务单号由服务端生成。
        return ResponseDTO.ok(service.save(kind, input, true));
    }

    /** 绑定编辑表单 -> 按版本保存有权编辑的字段并返回字符串主键。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary = "修改领料通知单")
    public ResponseDTO<String> updateRecord(@PathVariable NoticeKind kind, @Valid @RequestBody NoticeUpdateDTO input) {
        // 仅允许修改当前版本的草稿。
        return ResponseDTO.ok(service.save(kind, input, false));
    }

    /** 绑定单据和动作 -> 在一个事务内执行业务流转并返回字符串主键。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary = "审核、配库、转领料或撤销领料通知单")
    public ResponseDTO<String> executeTransition(@PathVariable NoticeKind kind, @PathVariable String transition,
                                                 @Valid @RequestBody NoticeUpdateDTO.Transition input) {
        // 各动作有独立授权，并且必须核验原状态、版本及来源。
        return ResponseDTO.ok(service.transition(kind, transition, input));
    }

    /**
     * 查询条件。状态及来源类型见 {@link NoticeKind.Status} 和 {@link NoticeKind.Source}。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
                        @Size(max = 100) String keyword, @Size(max = 20) String status,
                        @Size(max = 20) String sourceType, @Positive @SerializeAsString Long warehouseId,
                        String extensionFilter, LocalDate startDate, LocalDate endDate,
                        @Positive @SerializeAsString Long sourceId) {}

    /**
     * 选择条件。按 {@link NoticeKind.Source} 区分需求复合键和加工来源行键。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record OptionQuery(@NotBlank @Size(max = 32) String field, @Size(max = 20) String sourceType,
                              @Positive @SerializeAsString Long sourceId, @Positive @SerializeAsString Long mpsId,
                              @Positive @SerializeAsString Long warehouseId, @Size(max = 100) String demand,
                              @Size(max = 100) String keyword, @Positive @SerializeAsString Long id) {}
}
