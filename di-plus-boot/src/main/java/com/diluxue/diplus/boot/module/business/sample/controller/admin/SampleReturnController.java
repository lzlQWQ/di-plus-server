package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleReturnVO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 分次归还和历史查询分别鉴权，按借单及来源授权，不提供独立修改、删除流水的入口。 */
@RestController
@RequestMapping("/admin/sample/loan")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样衣借还")
@OperateLog(recordResponseData=false)
public class SampleReturnController {
    private final SampleService service;

    /** 核验来源样品并分页返回逐件标签，指定 code 时仅匹配完整标签。 */
    @GetMapping("/pieces")
    @SaCheckPermission(value={"sample:loan:query","sample:loan:scan","sample:order:query"},type="admin")
    @Operation(summary="查询样衣逐件码")
    public ResponseDTO<SampleReturnVO.Pieces> queryPieces(@RequestParam Long sourceId,
            @RequestParam(required=false) String code, @RequestParam(defaultValue="1") int pageNum,
            @RequestParam(defaultValue="20") int pageSize) {
        return ResponseDTO.ok(service.pieces(sourceId,code,pageNum,pageSize));
    }

    /** 借样单的逐行归还历史，按最近登记批次优先展示。 */
    @GetMapping("/{id}/returns")
    @SaCheckPermission(value={"sample:loan:query","sample:loan:returnHistory"},type="admin")
    @Operation(summary="查询样衣归还记录")
    public ResponseDTO<SampleReturnVO.History> queryHistory(@PathVariable Long id,
            @RequestParam(defaultValue="1") int pageNum, @RequestParam(defaultValue="20") int pageSize) {
        return ResponseDTO.ok(service.returnHistory(id,pageNum,pageSize));
    }

    /** 提交本批归还行，返回原借样单主键。 */
    @PostMapping("/{id}/returns")
    @SaCheckPermission(value={"sample:loan:query","sample:loan:partialReturn"},type="admin")
    @RepeatSubmit
    @Operation(summary="分次归还样衣")
    public ResponseDTO<String> createRecord(@PathVariable Long id,@Valid @RequestBody SampleReturnDTO input) {
        return ResponseDTO.ok(service.recordReturn(id,input));
    }
}
