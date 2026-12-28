package com.diluxue.diplus.boot.module.business.supply.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.AqlQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionOptionVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionLinkVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 路径枚举绑定独立字段目录，具体操作权与范围由同一服务逐项校验。 */
@RestController
@Tag(name = "供应链业务")
@RequestMapping("/admin/supply/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type = "admin")
@OperateLog(recordResponseData=false)
public class SupplyController {
    private final SupplyService service;
    private final com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences references;

    /** 校验面辅料入口及逐行授权，在同一事务内保存送货批次。 */
    @Operation(summary = "按批次或卷号批量新建送货单")
    @PostMapping("/deliveries")
    @RepeatSubmit
    public ResponseDTO<List<String>> createDeliveries(@PathVariable SupplyKind kind, @RequestBody @Valid DeliveryBatchDTO request) {
        return ResponseDTO.ok(service.deliveries(kind, request));
    }

    /** 查询当前批量匹配的辅料抽样规则，实际保存时由服务端重新计算。 */
    @Operation(summary = "查询辅料抽样数量与判定阈值")
    @GetMapping("/aql")
    public ResponseDTO<AqlVO> queryAql(@PathVariable SupplyKind kind, @ModelAttribute @Valid AqlQueryDTO input) {
        return ResponseDTO.ok(service.aql(kind, input));
    }

    @GetMapping("/options")
    public ResponseDTO<List<com.diluxue.diplus.base.common.domain.SelectOptionVO>> queryReferences(@PathVariable SupplyKind kind) {
        return ResponseDTO.ok(references.options(kind));
    }

    /** 校验来源查询参数 -> 搜索有权物料、采购行、收货或入库批次。 */
    @Operation(summary = "按来源查询检验候选及可检余量")
    @GetMapping("/inspection-sources")
    public ResponseDTO<List<InspectionOptionVO>> queryInspectionSources(@PathVariable SupplyKind kind,
            @ModelAttribute @Valid InspectionSearchDTO filter) {
        // 类型、操作权限及范围统一由服务端按实际来源复核。
        return ResponseDTO.ok(service.inspectionSources(kind, filter));
    }

    /** 校验批量输入 -> 在同一事务逐行开单 -> 按输入顺序返回主键。 */
    @Operation(summary = "批量新建面辅料检验单")
    @PostMapping("/batches")
    @RepeatSubmit
    public ResponseDTO<List<String>> createBatch(@PathVariable SupplyKind kind, @RequestBody @Valid InspectionBatchDTO request) {
        // 任一单失败时整批回滚。
        return ResponseDTO.ok(service.batch(kind, request));
    }

    /** 按单据主键核权 -> 查询直接关联的检验、入库和不良退货。 */
    @Operation(summary = "查询检验上下游及可转余量")
    @GetMapping("/{id}/links")
    public ResponseDTO<List<InspectionLinkVO>> queryInspectionLinks(@PathVariable SupplyKind kind, @PathVariable Long id) {
        // 只返回当前操作者实际有权追溯的上下游单据。
        return ResponseDTO.ok(service.links(kind, id));
    }

    /** 解析物料或采购行条件 -> 反查有权限的检验单。 */
    @Operation(summary = "按物料或采购明细反查检验")
    @GetMapping("/inspections")
    public ResponseDTO<List<InspectionLinkVO>> queryInspections(@PathVariable SupplyKind kind,
            @RequestParam(required = false) Long materialId, @RequestParam(required = false) Long purchaseId) {
        // 没有任何条件时拒绝全量查询。
        return ResponseDTO.ok(service.inspections(kind, materialId, purchaseId));
    }

    /** 校验分页参数 -> 依据入口按权限合并固定和动态筛选。 */
    @GetMapping("/page")
    @Operation(summary = "查询供给单据及检验来源和方式")
    public ResponseDTO<Map<String,Object>> queryPage(@PathVariable SupplyKind kind,
            @ModelAttribute @Valid SupplyQueryDTO filter) {
        // 档案来源主键只允许由内部引用入口传递。
        return ResponseDTO.ok(service.page(kind, filter, null));
    }

    @GetMapping("/{id}")
    public ResponseDTO<Map<String,Object>> queryDetail(@PathVariable SupplyKind kind,@PathVariable Long id) {
        return ResponseDTO.ok(service.detail(kind,id));
    }

    @GetMapping("/options/{field}")
    public ResponseDTO<List<SupplyService.Option>> queryOptions(@PathVariable SupplyKind kind,@PathVariable String field,
            @RequestParam(required=false) Long parent,@RequestParam(required=false) String keyword,
            @RequestParam(required=false) Long bomId) {
        return ResponseDTO.ok(service.options(kind,field,parent,keyword,bomId));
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
