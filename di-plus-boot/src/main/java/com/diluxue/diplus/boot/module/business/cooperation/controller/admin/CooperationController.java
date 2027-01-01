package com.diluxue.diplus.boot.module.business.cooperation.controller.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageParam.HeaderFilter;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.business.cooperation.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;

/** 请求路径只接受外协业务枚举，各方法在服务层校验独立操作和范围。 */
@RestController
@RequestMapping("/admin/cooperation/{kind}")
@RequiredArgsConstructor
@SaCheckLogin(type="admin")
@Tag(name="外协管理")
@OperateLog(recordResponseData=false)
public class CooperationController {
    private final CooperationService service;
    private final ProcessingService processing;

    /**
     * 从原加工单或任一加工入库单核对整张加工单的实际入库与待过账占用。
     * @param kind 入口类别，服务端只接受物料加工、面料入库和辅料入库
     * @param id 当前入口单据
     * @param version 当前已读版本
     * @return 授权范围完整的逐行核对
     */
    @GetMapping("/{id}/material-receipt-trace")
    @Operation(summary = "查询物料加工产出入库核对")
    @SaCheckPermission(value = {"cooperation:material:query", "cooperation:material:progress",
            "cooperation:fabricin:query", "cooperation:accessoryin:query", "basic:warehouse:query"}, type = "admin")
    public ResponseDTO<CooperationVO.MaterialReceipts> queryMaterialReceipts(@PathVariable CooperationKind kind,
            @PathVariable @Positive Long id, @RequestParam @Min(0) Integer version) {
        // 只接收入口单据，所有来源及已入库数量均从受权记录还原。
        return ResponseDTO.ok(processing.queryMaterialReceipts(kind, id, version));
    }

    /** 按当前入口授权和动态筛选分页。 */
    @GetMapping("/page")
    @Operation(summary="查询外协业务单据列表")
    public ResponseDTO<CooperationVO.Listing> queryPage(@PathVariable CooperationKind kind, @Valid Query query) {
        return ResponseDTO.ok(service.page(kind,query));
    }

    /** 头、行和关联标签分别校验。 */
    @GetMapping("/{id}")
    @Operation(summary="查询外协业务单据详情")
    public ResponseDTO<CooperationVO> queryDetail(@PathVariable CooperationKind kind, @PathVariable Long id) {
        return ResponseDTO.ok(new CooperationVO(service.detail(kind,id)));
    }

    /** 按字段、来源范围和可用状态查询候选项。 */
    @GetMapping("/options/{field}")
    @Operation(summary="查询外协单据的关联选项")
    public ResponseDTO<List<Map<String,Object>>> queryOptions(@PathVariable CooperationKind kind, @PathVariable String field,
            @RequestParam(required=false) @Size(max=100) String keyword, @RequestParam(required=false) @Positive Long parent,
            @RequestParam(required=false) @Positive Long warehouseId, @RequestParam(required=false) @Positive Long materialId,
            @RequestParam(required=false) @Positive Long processId, @RequestParam(required=false) @Positive Long editingId,
            @RequestParam(required=false) @Positive Long mpsId) {
        return ResponseDTO.ok(service.options(kind,field,keyword,parent,warehouseId,materialId,processId,editingId,mpsId));
    }

    /** 记录查看与详情复用同一数据范围。 */
    @GetMapping("/{id}/history")
    @Operation(summary="查询外协单据变更记录")
    public ResponseDTO<List<CooperationVO.History>> queryHistory(@PathVariable CooperationKind kind, @PathVariable Long id) {
        return ResponseDTO.ok(service.history(kind,id));
    }

    /** 核对当前草稿审批权 -> 检查下游权限 -> 仅返回本次需要选择的仓库类型及用料。 */
    @GetMapping("/{id}/approval-plan")
    @Operation(summary = "预览物料加工审核所需的入库和领料信息")
    public ResponseDTO<CooperationVO.ApprovalPlan> queryApprovalPlan(@PathVariable CooperationKind kind,
                                                                    @PathVariable @Positive Long id) {
        return ResponseDTO.ok(service.approvalPlan(kind, id));
    }

    /** 新建业务单并返回字符串主键。 */
    @PostMapping
    @RepeatSubmit
    @Operation(summary="新建外协业务单据")
    public ResponseDTO<String> createRecord(@PathVariable CooperationKind kind, @Valid @RequestBody CooperationUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,true));
    }

    /** 复用单张结构 -> 按生产订单顺序占用 -> 原顺序返回新草稿键。 */
    @PostMapping("/allocations")
    @RepeatSubmit
    @Operation(summary = "按厂、制单和工序批量分配外协加工草稿")
    public ResponseDTO<List<String>> createAllocations(@PathVariable CooperationKind kind,
            @Valid @RequestBody CooperationUpdateDTO.Allocations input) {
        // 仅接受外协加工单，任一来源或数量失效时整批回滚。
        return ResponseDTO.ok(service.allocate(kind, input));
    }

    /** 在同一事务内锁定草稿并保存头、行和动态字段。 */
    @PutMapping
    @RepeatSubmit
    @Operation(summary="修改外协业务单据")
    public ResponseDTO<String> updateRecord(@PathVariable CooperationKind kind, @Valid @RequestBody CooperationUpdateDTO input) {
        return ResponseDTO.ok(service.save(kind,input,false));
    }

    /** 审核、作废、过账及冲销按独立操作授权。 */
    @PostMapping("/transitions/{transition}")
    @RepeatSubmit
    @Operation(summary="流转外协业务单据")
    public ResponseDTO<String> executeTransition(@PathVariable CooperationKind kind, @PathVariable String transition,
            @Valid @RequestBody CooperationUpdateDTO.Transition input) {
        return ResponseDTO.ok(service.transition(kind,transition,input));
    }

    /** 单号、状态、授权动态列以及来源、人员、往来单位、外发工序及日期的精确筛选。 */
    public record Query(@Min(1) @Max(1000000) int pageNum, @Min(1) @Max(500) int pageSize,
            @Size(max=100) String keyword, @Size(max=20) String status, String extensionFilter,
            @Positive Long sourceId, @Positive Long employeeId, @Positive Long factoryId, @Positive Long supplierId,
            LocalDate startDate, LocalDate endDate, @Size(max=100) String mpsNo,
            @AuditField(policy = AuditFieldPolicy.IGNORE) @Valid @Size(max=64)
            List<@NotNull HeaderFilter> headerFilters, @Valid PageParam.HeaderSort headerSort,
            @Pattern(regexp = "ANY|EMBROIDERY") String requiredProcess, @Positive Long processId) {
        /** 原列表调用保持既有查询行为，不筛选外协工序。 */
        public Query(int pageNum, int pageSize, String keyword, String status, String extensionFilter, Long sourceId,
                     Long employeeId, Long factoryId, Long supplierId, LocalDate startDate, LocalDate endDate, String mpsNo,
                     List<HeaderFilter> headerFilters, PageParam.HeaderSort headerSort) {
            this(pageNum, pageSize, keyword, status, extensionFilter, sourceId, employeeId, factoryId, supplierId,
                    startDate, endDate, mpsNo, headerFilters, headerSort, null, null);
        }

        /** 内部使用记录沿用默认排序，不附加表头。 */
        public Query(int pageNum, int pageSize, String keyword, String status, String extensionFilter, Long sourceId,
                     Long employeeId, Long factoryId, Long supplierId, LocalDate startDate, LocalDate endDate, String mpsNo) {
            this(pageNum, pageSize, keyword, status, extensionFilter, sourceId, employeeId, factoryId, supplierId,
                    startDate, endDate, mpsNo, null, null);
        }
    }
}
