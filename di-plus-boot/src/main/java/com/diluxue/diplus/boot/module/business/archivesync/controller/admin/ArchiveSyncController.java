package com.diluxue.diplus.boot.module.business.archivesync.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO;
import com.diluxue.diplus.boot.module.business.archivesync.domain.vo.ArchiveSyncVO;
import com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 档案同步专用开放接口。
 * @author lzl
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "档案互通")
@OperateLog(recordResponseData = false)
@RequestMapping("/admin/archive-sync")
public class ArchiveSyncController {
    private final ArchiveSyncService service;

    /**
     * 执行流程：校验来源事务 -> 应用变更并登记回执。
     * @param input 一笔来源事务
     * @return 接收结果
     */
    @PostMapping("/apply")
    @RepeatSubmit
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_QUERY, "product:price:query", "material:item:query",
            "material:accessory:query"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "接收档案变更")
    public ResponseDTO<ArchiveSyncVO> receiveChanges(@Valid @RequestBody ArchiveSyncAddDTO input) {
        return ResponseDTO.ok(service.apply(input));
    }

    /**
     * 执行流程：按服务端固定的企业配对和事件键查询已提交的回执。
     * @param eventKey 来源事件键
     * @return 查询结果
     */
    @GetMapping("/receipt")
    @SaCheckPermission(value = {CustomerStatusEnum.PERM_QUERY, "product:price:query", "material:item:query",
            "material:accessory:query"}, mode = SaMode.OR, type = "admin")
    @Operation(summary = "查询档案接收回执")
    public ResponseDTO<ArchiveSyncVO> queryReceipt(@RequestParam("eventKey") @NotBlank @Size(max = 255) String eventKey) {
        return ResponseDTO.ok(service.receipt(eventKey));
    }
}
