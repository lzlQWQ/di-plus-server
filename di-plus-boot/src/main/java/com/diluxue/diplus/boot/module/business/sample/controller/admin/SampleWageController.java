package com.diluxue.diplus.boot.module.business.sample.controller.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleWageBatchDTO;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 只在工资入口受理批量转换，避免所有样衣路由暴露该动作。 */
@RestController
@RequestMapping("/admin/sample/wage")
@RequiredArgsConstructor
@Tag(name="样衣工工资")
@OperateLog(recordResponseData=false)
public class SampleWageController {
    private final SampleService service;

    /** 检查批量操作权限 -> 按员工归集 -> 返回本批全部工资草稿主键。 */
    @PostMapping("/batches")
    @RepeatSubmit
    @SaCheckPermission(value={"sample:wage:query","sample:wage:add","sample:wage:amount","sample:wage:transfer","sample:wage:batch"},type="admin")
    @Operation(summary="样板生产单批量转计件工资")
    public ResponseDTO<List<String>> createBatch(@Valid @RequestBody SampleWageBatchDTO input) {
        // 同批次共享转单事务。
        return ResponseDTO.ok(service.wageBatch(input));
    }
}
