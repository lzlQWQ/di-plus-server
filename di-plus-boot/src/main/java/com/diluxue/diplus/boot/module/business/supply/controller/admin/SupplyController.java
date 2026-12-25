package com.diluxue.diplus.boot.module.business.supply.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 路径枚举绑定独立字段目录，具体操作权与范围由同一服务逐项校验。 */
@RestController
@RequestMapping("/admin/supply/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@OperateLog(recordResponseData=false)
public class SupplyController {
    private final SupplyService service;
    private final com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences references;

    @GetMapping("/options")
    public ResponseDTO<List<com.diluxue.diplus.base.common.domain.SelectOptionVO>> queryReferences(@PathVariable SupplyKind kind) {
        return ResponseDTO.ok(references.options(kind));
    }

    @GetMapping("/page")
    public ResponseDTO<Map<String,Object>> queryPage(@PathVariable SupplyKind kind,
            @RequestParam(required=false) String keyword,@RequestParam(required=false) String status,
            @RequestParam int pageNum,@RequestParam int pageSize,
            @RequestParam(required=false) String extensionFilter) {
        return ResponseDTO.ok(service.page(kind,keyword,status,pageNum,pageSize,extensionFilter));
    }

    @GetMapping("/{id}")
    public ResponseDTO<Map<String,Object>> queryDetail(@PathVariable SupplyKind kind,@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(kind,id));
    }

    @GetMapping("/options/{field}")
    public ResponseDTO<List<SupplyService.Option>> queryOptions(@PathVariable SupplyKind kind,@PathVariable String field,
            @RequestParam(required=false) Long parent,@RequestParam(required=false) String keyword) {
        return ResponseDTO.ok(service.options(kind,field,parent,keyword));
    }

    @PostMapping
    @RepeatSubmit
    public ResponseDTO<String> createRecord(@PathVariable SupplyKind kind,@RequestBody @Valid SupplyService.Command input) {
        return ResponseDTO.ok(service.execute(kind,"add",input));
    }

    @PutMapping
    @RepeatSubmit
    public ResponseDTO<String> updateRecord(@PathVariable SupplyKind kind,@RequestBody @Valid SupplyService.Command input) {
        return ResponseDTO.ok(service.execute(kind,"update",input));
    }

    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    public ResponseDTO<String> executeTransition(@PathVariable SupplyKind kind,@PathVariable String transition,
            @RequestBody @Valid SupplyService.Command input) {
        if (!List.of("approve","void","disable","enable","reverse","post").contains(transition))
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"不支持该状态操作");
        return ResponseDTO.ok(service.execute(kind,transition,input));
    }

    @GetMapping("/versions")
    public ResponseDTO<List<SupplyService.Option>> queryVersions(@PathVariable SupplyKind kind,@RequestParam Long styleId) {
        return ResponseDTO.ok(service.versions(kind,styleId));
    }

    @GetMapping("/{id}/snapshot")
    public ResponseDTO<List<Map<String,String>>> querySnapshot(@PathVariable SupplyKind kind,@PathVariable Long id,
            @RequestParam Long styleId,@RequestParam(required=false) Long substitute) {
        return ResponseDTO.ok(service.transfer(kind,styleId,id,substitute));
    }

    @GetMapping("/inventory")
    public ResponseDTO<Map<String,Object>> queryInventory(@PathVariable SupplyKind kind,
            @RequestParam(required=false) Long id,@RequestParam(required=false) String keyword,
            @RequestParam(required=false) Long warehouseId,@RequestParam int pageNum,@RequestParam int pageSize,
            @RequestParam(required=false) String extensionFilter) {
        return ResponseDTO.ok(service.inventory(kind,id,keyword,warehouseId,pageNum,pageSize,extensionFilter));
    }
}
