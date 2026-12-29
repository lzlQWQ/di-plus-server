package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleStockDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockAddDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleStockQueryDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleStockEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleStockVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleStockActionEnum.*;

/**
 * 专仓实物记账。入口已锁定所属样单，借单预占由原样衣服务统一核对。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SampleStockService {
    private final SampleStockDao ledger;
    private final BasicWarehouseDao warehouses;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SampleLineDao lines;

    /** 原样单已授权 -> 检查是否还有未冲销的入库，避免放行实物来源变更。 */
    boolean active(Long sourceId) {
        // 只判断是否生效，不能按操作人仓库范围缩小业务占用。
        return ledger.active(sourceId);
    }

    /** 原单及条码已核验 -> 核对库存和仓库权限 -> 复核开放应用来源白名单。 */
    private void authorize(boolean writing) {
        // 收发必须看到方向、数量及实存。查询页允许这些列分别裁剪。
        require(granted("sample:order:stock") && granted("sample:loan:query") && granted("basic:warehouse:query")
                && List.of("code","name","type").stream().allMatch(key -> fields.canView("basicWarehouse",key))
                && fields.canView(order.resource,"stockWarehouseId"));
        if (writing) require(List.of("stockAction","stockDelta","stockBalance")
                .stream().allMatch(key -> fields.canView(order.resource,key)));
        // 外部借还代办同时需要专仓查询与样单读取权。
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/stock/page");
        RequestUtil.requireOpenRoute("GET /openapi/sample/order/{id}");
    }

    /** 仓库范围全量或明确命中指定仓库 -> 其他类型全部拒绝。 */
    static boolean includes(ResolvedDataScope scope, Long id) {
        // 仓库权限与部门、人员范围不能替代。
        return scope != null && (scope.kind()==ResolvedDataScope.Kind.ALL ||
                scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(id));
    }

    /** 核对当前业务仓类型、启用状态及非根节点 -> 错仓、停用、已移除时拒绝。 */
    static boolean usable(BasicWarehouseEntity row) {
        // 样衣仓与面料仓、成品仓不能混用。
        return row.getParentId()!=null && Boolean.TRUE.equals(row.getEnabled())
                && WarehouseTypeEnum.SAMPLE.getValue().equals(row.getType());
    }

    /** 复核查看与操作范围 -> 按固定顺序共享锁仓库 -> 核验可用性。 */
    private void lock(Set<Long> ids) {
        // 两种范围同时命中才允许入账。
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY,DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            // 单批只解析一次，避免每件重复读取权限。
            var scope=resolver.resolve(type);
            require(ids.stream().allMatch(id -> includes(scope,id)));
        }
        // 共用仓库档案的批量共享锁，保证借还全部入账前专仓有效。
        var rows=warehouses.shareByIds(ids.stream().sorted().toList());
        check(rows.size()==ids.size() && rows.stream().allMatch(SampleStockService::usable),"请核对样衣仓类型和启用状态");
    }

    /** 核验权限及表头 -> 取授权仓 -> 受限分页 -> 仅将可操作仓作为过账候选。 */
    SampleStockVO.History history(SampleDocument source, SampleStockQueryDTO query) {
        // 原单范围由 SampleService 统一校验。
        authorize(false);
        PageUtil.validateHeaders(query);
        // 隐藏字段不得参与筛选或排序，防止通过记录数量反查。
        var hidden=new HashSet<String>();
        if (!fields.canView(order.resource,"stockAction")) hidden.add("movement");
        if (!fields.canView(order.resource,"stockDelta")) hidden.add("delta");
        if (!fields.canView(order.resource,"stockBalance")) hidden.add("balance");
        if (!fields.canView(order.resource,"stockTime")) hidden.add("createTime");
        require(query.getHeaderSort()==null || !hidden.contains(query.getHeaderSort().getField()));
        require(query.getHeaderFilters()==null || query.getHeaderFilters().stream().noneMatch(h -> hidden.contains(h.getField())));
        // 无仓库范围时返回空集合，避免空 IN 降级为所有仓。
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind()!=ResolvedDataScope.Kind.ALL &&
                (scope.kind()!=ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty())) {
            return new SampleStockVO.History(source.number,source.version,List.of(),0,List.of());
        }
        // 加载专仓授权树中的非根记录。停用仓的历史仍可查询。
        var records=warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId,BasicWarehouseEntity::getCode,BasicWarehouseEntity::getName,
                        BasicWarehouseEntity::getEnabled,BasicWarehouseEntity::getParentId,BasicWarehouseEntity::getType)
                .eq(BasicWarehouseEntity::getType,WarehouseTypeEnum.SAMPLE.getValue())
                .isNotNull(BasicWarehouseEntity::getParentId)
                .in(scope.kind()!=ResolvedDataScope.Kind.ALL,BasicWarehouseEntity::getId,scope.warehouseIds())
                .orderByAsc(BasicWarehouseEntity::getSortOrder).orderByDesc(BasicWarehouseEntity::getCreateTime));
        // 操作权限按仓复核，入库可选范围不扩大库存查询范围。
        var operation=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        var options=records.stream().filter(row -> usable(row) && includes(operation,row.getId()))
                .map(row -> new Option(row.getId().toString(), row.getCode()+" · "+row.getName())).toList();
        // 借单关联按原范围在分页前裁剪。
        var page=ledger.history(new Page<>(query.getPageNum(),query.getPageSize()),query,
                records.stream().map(BasicWarehouseEntity::getId).collect(Collectors.toSet()),loanScope());
        // DAO 只返回本次查询的新对象，清空后 JSON 省略无权列。
        for (var row:page.getRecords()) {
            if (hidden.contains("movement")) row.setMovement(null);
            if (hidden.contains("delta")) row.setDelta(null);
            if (hidden.contains("balance")) row.setBalance(null);
            if (hidden.contains("createTime")) row.setCreateTime(null);
        }
        // 输出源单当前版本，过账时再次检查。
        return new SampleStockVO.History(source.number,source.version,options,page.getTotal(),page.getRecords());
    }

    /** 复查借还来源字段 -> 有权时解析记录范围，缺权时仅允许无借单的流水。 */
    private ResolvedDataScope loanScope() {
        // 借单信息不能借由库存投影或冲销入口绕过授权。
        return List.of("sourceId","status","lines","pieceCode","color","size","quantity")
                .stream().allMatch(key -> fields.canView(loan.resource,key)) ? resolver.resolve(loan.scope) : null;
    }

    /** 选中原流水 -> 确认是同码最新一笔 -> 借还动作只能从借单反向办理。 */
    static SampleStockActionEnum reversal(SampleStockEntity last, Long eventId) {
        // 旧流水即使余额相同，也不能替代最近一笔。
        check(last!=null && eventId!=null && eventId.equals(last.getId()),"流水已变化，请刷新后选择该件最新记录");
        // 借单撤审且已解除草稿占用后，允许继续撤销原入库。真实归还不能手工回退。
        check(last.getActionCode()==ISSUE || last.getActionCode()==RECEIPT || last.getActionCode()==REVERSE_OUT
                        || last.getActionCode()==REVOKE,
                "该流水不能手工冲销，借还请从借单办理");
        return last.getActionCode()==ISSUE ? REVERSE_OUT : REVERSE_IN;
    }

    /** 检查原仓与上一笔动作 -> 校验借还归属和件数 -> 生成与前一笔相连的唯一增减流水。 */
    static SampleStockEntity move(SampleStockEntity last, SampleStockActionEnum action, Long warehouseId,
                                  Long loanId, Long lineId) {
        // 收回时必须不存在有效库存或处于普通出库状态，不能借收货冲掉借出。
        if (action==RECEIPT) {
            check(last==null || last.getActionCode()==REVERSE_IN || last.getActionCode()==ISSUE,
                    "该件已入库或尚未归还");
        } else {
            // 出库、撤审和归还均回到实际原仓核对。
            check(last!=null && warehouseId.equals(last.getWarehouseId()),"该件未入库或仓库不匹配");
        }
        // 已借出的件只能由对应借单的原始行退回。
        if (action==RETURN || action==REVOKE) {
            check(last.getActionCode()==BORROW && loanId.equals(last.getLoanId()) && lineId.equals(last.getLoanLineId()),
                    "借出记录与归还或撤审行不一致");
        }
        // 每件余额只允许 0 和 1，重复借出和超发都不能形成流水。
        int balance=(last==null ? 0 : last.getBalance())+action.getDelta();
        check(balance==0 || balance==1,"逐件实存不足或重复入库，请刷新核对");
        // 仅使用服务端核准的身份和方向。
        var next=new SampleStockEntity();
        next.setPreviousId(last==null ? null : last.getId());
        next.setWarehouseId(warehouseId);
        next.setActionCode(action);
        next.setDelta(action.getDelta());
        next.setBalance(balance);
        next.setLoanId(loanId);
        next.setLoanLineId(lineId);
        return next;
    }

    /** 手工过账校验 -> 按件复核原单占用 -> 以当前样单版本追加。 */
    void post(SampleDocument source, SampleLine line, SampleStockAddDTO input, SampleStockActionEnum action) {
        // 控制器独立路由决定入库、出库或冲销，客户端不得混传动作。
        authorize(true);
        require(granted(order.permission+(action==RECEIPT ? "stockIn" : action==ISSUE ? "stockOut" : "stockReverse")));
        fields.requireEdit("sampleOrderCreate","stockWarehouseId");
        // 锁定实际样衣仓，跨仓操作必须重新执行授权校验。
        lock(Set.of(input.warehouseId()));
        // 首笔过账不推断历史无标签件的仓库或借还关系。
        if (!active(source.id)) {
            check(lines.outstanding(source.id,0L).stream().noneMatch(row -> row.quantity.signum()>0),
                    "首次入库前，请先归还或作废原有未结借单");
        }
        // 预占中的码不能被手工挪走或冲销。
        var codes=Set.of(input.pieceCode());
        check(!lines.hasBorrowedPiece(source.id,0L,codes),"该件已被借单占用");
        // 已由订单锁串行，按前一笔流水区分冲销方向。
        var last=ledger.current(source.id,codes).stream().findFirst().orElse(null);
        // 即使知道旧流水主键，撤权后也不能冲销该记录或继续手工发出该件。
        if (last!=null && last.getLoanId()!=null) require(ledger.visible(last.getId(),loanScope()));
        if (action==REVERSE_IN) action=reversal(last,input.eventId());
        else check(input.eventId()==null,"普通收发不能指定冲销流水");
        // 原仓原码不可篡改；首笔取自已审样品行。
        var next=move(last,action,input.warehouseId(),null,null);
        next.setSourceLineId(line.id);
        next.setColor(line.color);
        next.setBizSize(line.size);
        next.setPieceCode(input.pieceCode());
        append(source,next);
    }

    /** 逐件复核 -> 批量锁原仓 -> 草稿仅验证，借单已流转时追加真实收发。 */
    void loanMovement(SampleDocument source, SampleDocument document, List<SampleLine> rows, SampleStockActionEnum action) {
        // 只要有一件启用了专仓，全单不再允许无标签借样。
        authorize(true);
        require(granted("sample:loan:scan"));
        if (action!=null) require(granted(action==REVOKE ? "sample:loan:stockReverse" : "sample:loan:stockPost"));
        // 原样品服务先核对归属、一码一件及占用，此处防止混入普通件数。
        var codes=rows.stream().map(SampleLine::getPieceCode).collect(Collectors.toSet());
        check(!codes.isEmpty() && !codes.contains(null) && codes.size()==rows.size(),"专仓样单须逐件扫码借还");
        // 同单一次查询，避免多件借出时逐条重查。
        var current=ledger.current(source.id,codes).stream().collect(Collectors.toMap(SampleStockEntity::getPieceCode,Function.identity()));
        check(current.size()==codes.size(),"请先将所借样衣逐件入库");
        // 即使借单跨仓，必须全部具备操作范围。
        lock(current.values().stream().map(SampleStockEntity::getWarehouseId).collect(Collectors.toSet()));
        for (var row:rows) {
            // 复用同一码的原仓及原样品行，不从归还请求接收身份。
            var last=current.get(row.pieceCode);
            check(Objects.equals(last.getColor(),row.color) && Objects.equals(last.getBizSize(),row.size),
                    "逐件码与库存颜色尺码不符");
            if (action==null) {
                // 草稿占用由 sample_line 持续表达，不额外扣减余额。
                check(last.getBalance()==1,"借样实物不在库，请重新扫码");
                continue;
            }
            // 撤审和归还保留借出时的关联，不把实物转移到其他仓。
            var next=move(last,action,last.getWarehouseId(),document.id,row.id);
            next.setSourceLineId(last.getSourceLineId());
            next.setPieceCode(row.pieceCode);
            next.setColor(row.color);
            next.setBizSize(row.size);
            append(source,next);
        }
    }

    /** 核对当前会话 -> 绑定已经完成条件更新的样品订单 -> 追加唯一流水，任何失败回滚整单。 */
    private void append(SampleDocument source, SampleStockEntity event) {
        // 不打印标签、仓库、人员、金额等业务信息。
        RequestUtil.verifyCurrentSession();
        event.setSourceId(source.id);
        event.setSourceVersion(source.version);
        check(ledger.insert(event)==1,"样衣仓写入失败，请刷新核对");
        log.info("样衣仓 - 追加逐件流水, id: {}",event.getId());
    }
}
