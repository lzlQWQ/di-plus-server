package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleProcessingDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleProcessingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 样单转外协。源单与目标单同时授权，送厂登记和加工审批仍为各自的独立操作。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/sample/order")
@Tag(name="样品订单")
@OperateLog(recordResponseData=false)
public class SampleProcessingController {
    private final CooperationService orders;

    /**
     * 按样单操作范围读取来源，检查有效占用和原配码。
     * @param id 已审样品订单主键
     * @return 带单头及逐行版本的配码预览，不预占来源
     */
    @GetMapping("/{id}/processing-source")
    @SaCheckPermission(value={"sample:order:query","sample:order:transferProcess","cooperation:process:query",
            "cooperation:process:add","cooperation:process:transfer","product:item:query","partner:factory:query",
            "process:outsource:query"},type="admin")
    @Operation(summary="查看样品订单外协来源")
    public ResponseDTO<SampleProcessingVO> queryProcessingSource(@PathVariable Long id) {
        // 预览不发号，不写业务。
        return ResponseDTO.ok(orders.sampleSource(id));
    }

    /**
     * 锁原样单，核对版本与授权，原子保存外协单头、产出、原料及扩展值。
     * @param input 样单与配码主键、版本和待新增的外协加工草稿
     * @return 目标外协加工单主键，以字符串传输
     */
    @PostMapping("/processing-drafts")
    @SaCheckPermission(value={"sample:order:query","sample:order:transferProcess","cooperation:process:query",
            "cooperation:process:add","cooperation:process:transfer","product:item:query","partner:factory:query",
            "process:outsource:query"},type="admin")
    @RepeatSubmit
    @Operation(summary="按样单建外协单")
    public ResponseDTO<String> createProcessingDraft(@Valid @RequestBody SampleProcessingDTO input) {
        // 只保存草稿，不以样单审核代替外协审核。
        return ResponseDTO.ok(orders.transferSample(input));
    }
}
