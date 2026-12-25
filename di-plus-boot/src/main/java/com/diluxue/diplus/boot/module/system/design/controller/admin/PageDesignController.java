package com.diluxue.diplus.boot.module.system.design.controller.admin;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 页面设计为内部特权入口，统一由服务核验资源与操作授权，不进入开放业务目录。 */
@RestController
@RequestMapping("/admin/system/pageDesign")
@RequiredArgsConstructor
@OperateLog(recordResponseData = false)
public class PageDesignController {
    private final PageDesignService service;

    @GetMapping("/{resource}")
    @Operation(summary = "读取档案页面设计")
    public ResponseDTO<PageDesignService.Designer> queryDesign(@PathVariable String resource) {
        return ResponseDTO.ok(service.design(resource));
    }

    @PutMapping("/{resource}")
    @RepeatSubmit
    @Operation(summary = "发布档案页面设计")
    public ResponseDTO<Void> updatePublication(@PathVariable String resource,@RequestBody PageDesignService.Publication input) {
        service.publish(resource,input);
        return ResponseDTO.ok();
    }
}
