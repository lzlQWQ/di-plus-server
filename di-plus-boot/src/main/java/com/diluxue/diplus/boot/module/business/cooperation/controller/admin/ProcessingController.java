package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.ProcessingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 物料加工进度。转采购沿用面料和辅料采购入口，避免旁路采购权限及流程。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@RestController
@RequestMapping("/admin/cooperation/material")
@RequiredArgsConstructor
@Tag(name = "物料加工单")
@OperateLog(recordResponseData = false)
public class ProcessingController {
    private final ProcessingService service;

    /**
     * 查询进度。执行流程：校验原单 -> 复核关联单据范围 -> 按加工行返回数量。
     * @param id 物料加工单主键
     * @return 已按权限裁剪的单头和行进度
     */
    @GetMapping("/{id}/progress")
    @Operation(summary = "查询物料加工进度")
    @SaCheckPermission(value = {"cooperation:material:query", "cooperation:material:progress"}, type = "admin")
    public ResponseDTO<CooperationVO> queryProgress(@PathVariable @Positive Long id) {
        // 进度服务已经核验来源并沿用原单投影。
        return ResponseDTO.ok(service.progress(id));
    }
}
