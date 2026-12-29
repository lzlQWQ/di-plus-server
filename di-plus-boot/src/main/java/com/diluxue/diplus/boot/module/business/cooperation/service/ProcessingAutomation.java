package com.diluxue.diplus.boot.module.business.cooperation.service;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO.Item;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO.RawPick;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO.ApprovalPlan;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO.Raw;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.accessoryin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.accessoryissue;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.fabricin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.fabricissue;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.material;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.check;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.require;

/**
 * 加工单及加工入库审核联动。每一笔仍由外协服务处理授权、版本、预占、流水和审计。
 * 所有写入均在触发单据的锁与事务内进行，不在此处直接更新库存或状态。
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProcessingAutomation {
    private final AutomationService automation;
    private final CooperationReferences references;
    private final CooperationDocumentDao documents;
    private final CooperationAllocationDao allocations;
    private final FieldAccess fields;
    /** 进度服务依赖单据主流程，仅在核对已有占用时解析。 */
    private final ObjectProvider<ProcessingService> processing;

    /** 来源类别 -> 仅允许物料加工和两种入库审核触发。 */
    static boolean supports(CooperationKind kind) {
        return kind == material || kind == fabricin || kind == accessoryin;
    }

    /**
     * 核对入库状态、原仓与真实来源 -> 由来源字段同时验证入库和加工单查询权限。
     * @param service 当前请求的外协服务
     * @param origin 候选触发入库类别
     * @return 允许按此类别核对触发单时为真
     */
    static boolean receiptVisible(CooperationService service, CooperationKind origin) {
        // 对读取和流转使用同一权限清单，禁止只凭另一种品类的查询权放行。
        return List.of("number", "status", "sourceId", "warehouseId").stream()
                .allMatch(key -> service.authorized(origin, key));
    }

    /** 按两侧入口核对自动转单操作 -> 目标必填列及明细组须同时可查看和新增。 */
    private void target(CooperationService service, CooperationKind kind, boolean approve, boolean post) {
        service.require(kind, "add");
        service.require(kind, "transfer");
        if (approve) service.require(kind, "approve");
        if (post) service.require(kind, "post");
        require(service.authorized(kind, "status") && service.authorized(kind, "lines")
                && fields.canEdit(kind.resource + "Create", "lines"));
        require(kind.required.stream().allMatch(key -> service.authorized(kind, key)
                && fields.canEdit(kind.resource + "Create", key)));
        if (kind.pick()) {
            require(service.authorized(kind, "available") && fields.canView(SupplyKind.Inbound.resource, "available"));
        }
    }

    /** 实际档案分流 -> 加工产出必须同类 -> 检查随单复制的非空规格和加工价。 */
    private CooperationKind inbound(CooperationService service, List<CooperationLine> rows) {
        // 单张加工单只允许指定一个入库仓，与旧系统一致。
        var outputs = rows.stream().filter(row -> "OUTPUT".equals(row.lineType)).toList();
        check(!outputs.isEmpty(), "加工单缺少产出明细");
        // 不允许依赖首行品类隐式漏掉其他产出。
        var kinds = outputs.stream().map(row -> references.accessory(row.materialId) ? accessoryin : fabricin)
                .distinct().toList();
        check(kinds.size() == 1, "自动入库要求面料和辅料产出分别开单");
        // 目标由真实产出档案决定。
        var kind = kinds.getFirst();
        if (outputs.stream().anyMatch(row -> row.price != null)) {
            require(service.authorized(material, "price") && service.authorized(kind, "price")
                    && fields.canEdit(kind.resource + "Create", "price"));
        }
        if (outputs.stream().anyMatch(row -> row.spec != null)) {
            require(service.authorized(kind, "spec") && fields.canEdit(kind.resource + "Create", "spec"));
        }
        return kind;
    }

    /** 按原料行查净占用 -> 核对实际档案与目标 -> 只返回仍可领且本次可填的行。 */
    private List<Raw> rawMaterials(CooperationService service, Long source, List<CooperationLine> rows) {
        // 沿用转单选行的预占口径，包含通知、未过账领料及已过账退料。
        var reserved = allocations.reserved(source, null).stream()
                .collect(Collectors.toMap(CooperationLine::getId, CooperationLine::getQuantity));
        // 跨部门全量占用用于防超，只有全部相关领退料及通知均有权可见时才允许计算或返回差额。
        var occupied = rows.stream().filter(row -> "BOM".equals(row.lineType) && reserved.containsKey(row.id))
                .collect(Collectors.groupingBy(row -> references.accessory(row.materialId) ? accessoryissue : fabricissue,
                        Collectors.mapping(CooperationLine::getId, Collectors.toSet())));
        occupied.forEach((kind, keys) -> processing.getObject().requireReservationAccess(kind, keys));
        // 单据按原始行序显示，不能通过界面筛选改变来源归属。
        var result = new ArrayList<Raw>();
        for (var row : rows) {
            if (!"BOM".equals(row.lineType)) continue;
            // 采购不冲减领料上限，已占满用料不再参加本次领料。
            var remaining = row.quantity.subtract(reserved.getOrDefault(row.id, BigDecimal.ZERO));
            if (remaining.signum() <= 0) continue;
            // 面辅料档案分别复核。
            var kind = references.accessory(row.materialId) ? accessoryissue : fabricissue;
            // 只返回目标可访问的实际物料标签。
            var label = references.label(kind, "materialId", row.materialId);
            require(label != null && (row.spec == null || service.authorized(kind, "spec")
                    && fields.canEdit(kind.resource + "Create", "spec")));
            result.add(new Raw(row.id.toString(), kind.name(), row.materialId.toString(), label, row.spec,
                    remaining.stripTrailingZeros().toPlainString()));
        }
        return result;
    }

    /** 读取本次策略 -> 复核触发和加工来源 -> 计算自动入库及领料。提交时在原单锁内重新执行。 */
    ApprovalPlan plan(CooperationService service, CooperationKind kind, CooperationDocument trigger) {
        // 预览使用读取时的草稿版本。
        return plan(service, kind, trigger, trigger.version);
    }

    /**
     * 在原始单据范围计算预览或提交计划 -> 绑定草稿版本、授权用料及实际动作 -> 仅自动链需要确认。
     * @param service 外协服务
     * @param kind 审核入口
     * @param trigger 已按业务范围读取的单据
     * @param draftVersion 预览时或通过乐观锁校验时的草稿版本
     * @return 计算后的动作和确认指纹
     * @throws BusinessException 非授权来源或缺少目标操作权限时拒绝
     */
    private ApprovalPlan plan(CooperationService service, CooperationKind kind, CooperationDocument trigger,
                              Integer draftVersion) {
        // 同开优先加工审核，防止入库时重复生成原料领料单。
        boolean byProcess = automation.get(ProcessingPolicies.ISSUE);
        // 未配置自动入库，普通入库审核仍可独立触发领料。
        boolean receive = kind == material && automation.get(ProcessingPolicies.RECEIVE);
        // 自动审核入库时，其配库信息须在审核加工单时一起采集。
        boolean approveIn = receive && automation.get(ProcessingPolicies.APPROVE_IN);
        boolean postIn = approveIn && automation.get(ProcessingPolicies.POST_IN);
        boolean fromIn = !byProcess && (kind != material || approveIn)
                && automation.get(ProcessingPolicies.ISSUE_ON_IN);
        // 无联动时仅保留普通审核动作和权限。
        if (!receive && !fromIn && !(kind == material && byProcess)) {
            return new ApprovalPlan(null, List.of(), false, false, false, false, false, null);
        }
        service.require(kind, "generate");
        // 以原单实际来源为准，绝不接收外部加工单 ID。
        if (kind != material) {
            require(receiptVisible(service, kind));
            check("APPROVED".equals(service.read(material, trigger.sourceId, false, false).status),
                    "加工来源已失效，请重新核对");
        }
        require(List.of("number", "status", "lines", "lineType", "quantity", "materialId", "spec")
                .stream().allMatch(key -> service.authorized(material, key)));
        // 加工审核使用本单，入库审核回溯加工来源。
        Long source = kind == material ? trigger.id : trigger.sourceId;
        var rows = service.children(source);
        references.preload(material, List.of(), rows);
        // 物料加工产出只生成一张入库单，原料可以按多种品类分仓。
        var inKind = receive ? inbound(service, rows) : null;
        if (inKind != null) {
            target(service, inKind, approveIn, postIn);
            if (fromIn) {
                // 预览也拒绝之后不能作为真实领料来源的自动入库单。
                service.require(inKind, "generate");
                require(receiptVisible(service, inKind));
            }
        }
        // 加工审核和入库审核只允许一个实际触发点。
        var raws = byProcess || fromIn ? rawMaterials(service, source, rows) : List.<Raw>of();
        boolean approveOut = !raws.isEmpty() && automation.get(ProcessingPolicies.APPROVE_OUT);
        boolean postOut = approveOut && automation.get(ProcessingPolicies.POST_OUT);
        raws.stream().map(Raw::kind).distinct().forEach(name ->
                target(service, CooperationKind.valueOf(name), approveOut, postOut));
        // 固定字段顺序和行序。使用结构化数组编码，规格和名称内的标点不会改变字段边界。
        var rawValues = raws.stream().map(raw -> Arrays.asList(raw.sourceLineId(), raw.kind(), raw.materialId(),
                raw.materialLabel(), raw.spec(), raw.quantity())).toList();
        // 指纹仅用于检测计划变化，不授予任何权限，普通无联动审核继续使用原报文。
        String fingerprint = !receive && raws.isEmpty() ? null : DigestUtil.sha256Hex(JSONUtil.toJsonStr(
                Arrays.asList(kind.name(), trigger.id, trigger.sourceId, draftVersion, receive ? inKind.name() : null,
                        approveIn, postIn, approveOut, postOut, fromIn, rawValues)));
        return new ApprovalPlan(receive ? inKind.name() : null, raws, approveIn, postIn, approveOut, postOut, fromIn, fingerprint);
    }

    /** 初始化单头 -> 日期按业务时区 -> 来源固定指向加工单。 */
    private static CooperationUpdateDTO draft(Long source, Long warehouse) {
        // 所有字段继续通过手工录单的可见和新增校验。
        var input = new CooperationUpdateDTO();
        input.put("date", DateUtil.today().toString());
        input.put("sourceId", source.toString());
        input.put("warehouseId", warehouse.toString());
        input.setLines(new ArrayList<>());
        return input;
    }

    /** 从已核验加工行复制物料与规格 -> 目标统一为库存业务行。 */
    private static Item item(String source, String materialId, String spec, String quantity) {
        // 不带回原料行类型、成本等无关信息。
        var item = new Item();
        item.put("lineType", "OUTPUT");
        item.put("sourceLineId", source);
        item.put("materialId", materialId);
        if (spec != null) item.put("spec", spec);
        item.put("quantity", quantity);
        return item;
    }

    /** 加工明细 -> 指定仓库的入库草稿 -> 加工费沿用审批时的授权单价。 */
    static CooperationUpdateDTO receipt(Long source, Long warehouse, List<CooperationLine> rows) {
        // 只接收产出，不将用料再次入库。
        var input = draft(source, warehouse);
        for (var row : rows) {
            if (!"OUTPUT".equals(row.lineType)) continue;
            // 产出的数量、价格不由调用方指定。
            var line = item(row.id.toString(), row.materialId.toString(), row.spec, row.quantity.toPlainString());
            if (row.price != null) line.put("price", row.price.toPlainString());
            input.getLines().add(line);
        }
        return input;
    }

    /** 授权用料索引 -> 按仓库与实际物料类别拆单 -> 保留同一原料拆批的明细。 */
    static Map<Long, Map<CooperationKind, CooperationUpdateDTO>> issues(Long source, List<Raw> raws, List<RawPick> picks) {
        // 库存锁按同一仓库和品类顺序请求，单内按批次主键排序加锁。
        var groups = new TreeMap<Long, Map<CooperationKind, CooperationUpdateDTO>>();
        // 不能将产出或其他单据的行伪装成当前加工单原料。
        var allowed = raws.stream().collect(Collectors.toMap(Raw::sourceLineId, Function.identity()));
        // 跨仓、跨批次也按来源行合并核算。
        var totals = new TreeMap<Long, BigDecimal>();
        for (var pick : picks) {
            // 来源数量仅作首次拦截，保存仍核对实际库存及用料剩余。
            var raw = allowed.get(pick.sourceLineId().toString());
            check(raw != null, "请选择当前加工单的可领原料");
            var qty = new BigDecimal(pick.quantity());
            check(qty.signum() > 0 && totals.merge(pick.sourceLineId(), qty, BigDecimal::add)
                    .compareTo(new BigDecimal(raw.quantity())) <= 0, "请核对原料领用数量及可领余额");
            // 同一仓库的面辅料由不同入口分别建单。
            var group = groups.computeIfAbsent(pick.warehouseId(), key -> new TreeMap<>())
                    .computeIfAbsent(CooperationKind.valueOf(raw.kind()), key -> draft(source, pick.warehouseId()));
            var line = item(raw.sourceLineId(), raw.materialId(), raw.spec(), pick.quantity());
            line.put("stockId", pick.stockId().toString());
            group.getLines().add(line);
        }
        return groups;
    }

    /** 检查目标开放路由 -> 保存独立草稿 -> 依次处理已授权的审核和过账。 */
    private void create(CooperationService service, CooperationKind kind, CooperationUpdateDTO draft,
                        Transition trigger, ApprovalPlan plan) {
        RequestUtil.requireOpenRoute("POST /openapi/cooperation/" + kind.name());
        // save 仅生成当前审批的下游，调用方已持有来源锁和事务。
        var id = Long.valueOf(service.save(kind, draft, true, trigger.id()));
        if (!(kind.pick() ? plan.approveOut() : plan.approveIn())) return;
        // 自动入库通过自己的审核入口处理配库，避免重复出库。
        var picks = !kind.pick() && plan.rawFromIn() ? trigger.rawPicks() : null;
        advance(service, kind, id, "approve", picks);
        if (kind.pick() ? plan.postOut() : plan.postIn()) advance(service, kind, id, "post", null);
    }

    /** 独立验证下游 API 授权 -> 从数据库读取当前版本 -> 走正常流转权限、业务和审计。 */
    private void advance(CooperationService service, CooperationKind kind, Long id, String action, List<RawPick> picks) {
        RequestUtil.requireOpenRoute("POST /openapi/cooperation/" + kind.name() + "/transitions/" + action);
        // 不推测乐观锁版本。子单新建或撤回时已持有对应锁。
        var current = service.read(kind, id, false, false);
        // 子入库单只在同一事务和自动化共享锁下创建，使用子单自己的版本与审核计划。
        String fingerprint = "approve".equals(action) && supports(kind)
                ? plan(service, kind, current).planFingerprint() : null;
        service.transition(kind, action, new Transition(id, current.version, null, picks, null, fingerprint));
    }

    /** 当前审批落库后 -> 重算所需配库 -> 先领料再入库，任一错误交给主事务回滚。 */
    void generate(CooperationService service, CooperationKind kind, CooperationDocument trigger, Transition input) {
        // 使用本次锁定的真实单据，忽略任何客户端推断的自动化策略。
        var plan = plan(service, kind, trigger, input.version());
        // 主单已经条件更新，版本已自增。按已核验过的原版本比对，任何变化随主事务回滚。
        if (!Objects.equals(input.planFingerprint(), plan.planFingerprint())) {
            log.warn("加工审核 - 预览计划已变化，单据类别 {}", kind);
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "加工审核计划已变化，请重新预览并确认");
        }
        if (input.noNeedIn() != null) {
            // 免入库是本次加工审核的特例。普通审批、入库审核都不能夹带。
            check(kind == material && plan.inKind() != null, "本次审核不支持免入库");
            require(service.authorized(material, "noNeedIn") && fields.canEdit(material.resource, "noNeedIn"));
        }
        // 不触发入库就不触发由入库产生的领料，加工审核直接领料仍须办理。
        boolean skip = Boolean.TRUE.equals(input.noNeedIn());
        boolean needsRaw = !plan.raws().isEmpty() && !(skip && plan.rawFromIn());
        check((!skip && plan.inKind() != null) == (input.inWarehouseId() != null), "请按当前审核设置核对入库仓库");
        // 内部流转也走本方法，不能只依赖控制器的集合长度校验。
        check(needsRaw ? input.rawPicks() != null && !input.rawPicks().isEmpty() && input.rawPicks().size() <= 500
                : input.rawPicks() == null, "请按当前审核设置核对原料配库");
        if (plan.inKind() == null && plan.raws().isEmpty()) return;
        log.info("加工审核 - 生成后续单据, kind: {}", kind);
        if (!plan.raws().isEmpty() && (kind != material || !plan.rawFromIn())) {
            // 原料按加工明细占用，另存实际触发键用于反审追踪。
            Long source = kind == material ? trigger.id : trigger.sourceId;
            var groups = issues(source, plan.raws(), input.rawPicks());
            groups.values().forEach(byKind -> byKind.forEach((target, draft) -> create(service, target, draft, input, plan)));
        }
        if (!skip && plan.inKind() != null) {
            // 仅物料加工单可触发入库，入库单不能再入库。
            var inbound = receipt(trigger.id, input.inWarehouseId(), service.children(trigger.id));
            create(service, CooperationKind.valueOf(plan.inKind()), inbound, input, plan);
        }
    }

    /** 由持久化触发键识别入库类别 -> 校验原始范围和来源关系 -> 写操作加锁并复核原仓。 */
    void verifyTrigger(CooperationService service, CooperationKind kind, CooperationDocument doc, String action) {
        // 手工单、直接由加工单触发的单据，仍由普通来源流程核验。
        if (doc.autoTriggerId == null || doc.autoTriggerId.equals(doc.sourceId)) return;
        require((kind == fabricissue || kind == accessoryissue) && doc.sourceId != null);
        boolean writing = !"export".equals(action);
        for (var origin : List.of(fabricin, accessoryin)) {
            // 跨品类加工时入库与领料类别可以不同。来源字段可见性包含该入口及加工单查询权限。
            if (!receiptVisible(service, origin)) continue;
            // 不能借人员关联查看、其他仓库或其他类别的权限操作本单。
            var query = service.criteria(origin).eq(CooperationDocument::getId, doc.autoTriggerId)
                    .eq(CooperationDocument::getSourceId, doc.sourceId);
            if (!documents.exists(service.scoped(origin, query, false))) continue;
            // 不重跑公司开关或建单授权，防止关停自动化后无法人工释放原占用。
            var receipt = service.read(origin, doc.autoTriggerId, writing, false);
            require(doc.sourceId.equals(receipt.sourceId) && receipt.warehouseId != null);
            if (writing) service.warehouse(receipt.warehouseId);
            if (List.of("create", "update", "approve", "post").contains(action)) {
                check("APPROVED".equals(receipt.status) || "POSTED".equals(receipt.status),
                        "原加工入库单已失效，请核对真实触发来源");
            }
            return;
        }
        require(false);
    }

    /** 触发链回溯 -> 按实际历史关系核对目标权限 -> 已过账先冲销，保留作废记录。 */
    void beforeRelease(CooperationService service, CooperationKind kind, CooperationDocument trigger, String action) {
        // 自动单须保留审核触发关系，撤销用作废，不允许删除。
        boolean deleting = "delete".equals(action);
        check(!deleting || trigger.autoTriggerId == null, "自动生成的单据请作废并保留原单");
        if (!supports(kind)) return;
        service.warehouse(trigger.warehouseId);
        // 以原加工单为索引起点，仅取关联的内部主键和类型，权限不足不能跳过任何关联。
        var linked = documents.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getKind)
                .eq(CooperationDocument::getSourceId, kind == material ? trigger.id : trigger.sourceId)
                .eq(CooperationDocument::getAutoTriggerId, trigger.id)
                .ne(!deleting, CooperationDocument::getStatus, "VOID")
                .orderByAsc(CooperationDocument::getId));
        if (linked.isEmpty()) return;
        check(!deleting, "已有自动生成历史，请保留来源单");
        service.require(kind, "generate");
        for (var ref : linked) {
            // 仅允许沿固定关系向下撤销，不接受外部传入的单据类型。
            var target = CooperationKind.valueOf(ref.kind);
            boolean issue = target == fabricissue || target == accessoryissue;
            check(issue || kind == material && (target == fabricin || target == accessoryin), "加工自动单据关联异常");
            // 关停策略后仍然保护关联，不自动处理已停用动作。
            boolean enabled = issue ? automation.get(kind == material ? ProcessingPolicies.ISSUE : ProcessingPolicies.ISSUE_ON_IN)
                    : automation.get(ProcessingPolicies.RECEIVE);
            check(enabled, "请先冲销并作废自动生成的下游单据");
            require(service.authorized(target, "status"));
            // 加锁重读后才判断是否需要执行冲销。
            var child = service.read(target, ref.id, true, false);
            // 候选关联来自加锁前的查询。等待子单锁后只可撤销仍由本次来源生成的原单。
            check(trigger.id.equals(child.autoTriggerId)
                    && (kind == material ? trigger.id : trigger.sourceId).equals(child.sourceId),
                    "加工自动单据关联已变更，请重新核对");
            if ("VOID".equals(child.status)) continue;
            if ("POSTED".equals(child.status)) {
                check(automation.get(issue ? ProcessingPolicies.POST_OUT : ProcessingPolicies.POST_IN),
                        "请先冲销已过账的下游单据");
                advance(service, target, ref.id, "reverse", null);
            }
            advance(service, target, ref.id, "void", null);
        }
    }
}
