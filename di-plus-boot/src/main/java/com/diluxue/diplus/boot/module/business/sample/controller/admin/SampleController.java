package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleVO;
import com.diluxue.diplus.boot.module.business.sample.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 请求路径只接受样衣业务枚举，各方法在服务层校验独立操作和范围。 */
@RestController
@RequestMapping("/admin/sample/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="样衣管理")
@OperateLog(recordResponseData=false)
public class SampleController {
    private final SampleService service;

    /** 按当前入口授权和动态筛选分页。 */
    @GetMapping("/page")
    @Operation(summary="查询样衣业务单据列表")
    public ResponseDTO<SampleVO.Listing> queryPage(@PathVariable SampleKind kind, @Valid Query query) {
        return ResponseDTO.ok(service.page(kind,query));
    }

    /** 头、行和关联标签分别校验。 */
    @GetMapping("/{id}")
    @Operation(summary="查询样衣业务单据详情")
    public ResponseDTO<SampleVO> queryDetail(@PathVariable SampleKind kind, @PathVariable Long id,
            @RequestParam(defaultValue="false") boolean forTransfer,
            @RequestParam(defaultValue="false") boolean forPriceTransfer) {
        if (forPriceTransfer) return ResponseDTO.ok(new SampleVO(service.pricingPreview(kind,id,forTransfer)));
        return ResponseDTO.ok(new SampleVO(forTransfer ? service.transferSource(kind,id) : service.detail(kind,id)));
    }

    /** 按字段、来源范围和可用状态查询候选项。 */
    @GetMapping("/options/{field}")
    @Operation(summary="查询样衣单据的关联选项")
    public ResponseDTO<List<SampleService.Option>> queryOptions(@PathVariable SampleKind kind, @PathVariable String field,
            @RequestParam(required=false) String keyword, @RequestParam(required=false) Long parent) {
        return ResponseDTO.ok(service.options(kind,field,keyword,parent));
    }

    /** 新建业务单并返回字符串主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新建样衣业务单据")
    public ResponseDTO<String> createRecord(@PathVariable SampleKind kind, @Valid @RequestBody SampleUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,true));
    }

    /** 在同一事务内锁定草稿并保存头、行和动态字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改样衣业务单据")
    public ResponseDTO<String> updateRecord(@PathVariable SampleKind kind, @Valid @RequestBody SampleUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,false));
    }

    /** 审核、作废和归还按独立操作授权。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary="流转样衣业务单据")
    public ResponseDTO<String> executeTransition(@PathVariable SampleKind kind, @PathVariable String transition,
            @Valid @RequestBody SampleUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(kind,transition,input));
    }

    /** 单号、状态、授权动态列以及指定款号或样品订单的精确筛选。 */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
            @Size(max=100) String keyword, @Size(max=20) String status, String extensionFilter,
            @Min(1) Long styleId, @Min(1) Long sourceId, @Min(1) Long employeeId) {}
}
