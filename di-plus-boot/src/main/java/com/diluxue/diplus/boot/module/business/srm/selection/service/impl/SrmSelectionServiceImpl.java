package com.diluxue.diplus.boot.module.business.srm.selection.service.impl;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmCandidateQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmSelectionQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEditionEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionEditionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.dao.SrmSelectionEditionDao;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO.Candidate;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO.Line;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionExcelVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.boot.module.business.srm.selection.dao.SrmSelectionDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum.BID;
import static com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum.MATERIAL;
import static com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum.PURCHASE;
import static com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum.STRICT;

/**
 * 选商资格、事务内重新核验、不可回写的事实和三类授权报表。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SrmSelectionServiceImpl extends ServiceImpl<SrmSelectionDao, SrmSelectionEntity> implements SrmSelectionService {
    /** 报表字段目录。 */
    private static final String RESOURCE = "srmSelection";
    /** 无有效等级的显示和统计值，排序低于 E。 */
    private static final String UNRATED = "UNRATED";
    /** 选商、复核和反查共用操作。 */
    private static final String SELECT = "srm:selection:select";
    /** 与理由列长度一致。 */
    private static final int REASON_LIMIT = 500;
    /** 单次导出保护，超限拒绝，不能截断。 */
    private static final int EXPORT_LIMIT = 50000;
    /** 版本切换栏只加载近期元数据；历史主键仍可在权限内指定读取。 */
    private static final int EDITION_CHOICES = 100;
    /** 查看本人封存版本须另有对应报表操作。 */
    private static final String EDITIONS = "srm:selection:editions";
    /** 应用授权的基础报表读取入口。 */
    private static final String REPORT_ROUTE = "GET /openapi/srm/selection/page";

    private final SrmRuleService rules;
    private final PartnerArchiveService archives;
    private final MaterialItemDao items;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SrmSelectionEditionDao editions;

    /** 首次选用和生效必须分别留存。 */
    @RequiredArgsConstructor
    private enum Event {
        FIRST("物料首存"), CHANGE("物料改选"), DRAFT("采购草稿"), SUBMIT("提交采购"),
        EFFECTIVE("采购生效"), REVERSE("撤销生效");
        /** 导出使用的中文业务动作。 */
        private final String title;
    }

    /** 各报表分别校验动作，历史和异常继承未选明细入口。 */
    @RequiredArgsConstructor
    private enum Report {
        DETAIL("query"), HISTORY("query"), EXCEPTION("query"),
        RATIO("ratio"), DISTRIBUTION("distribution"), PARTNERS("distribution");
        /** 权限末级操作。 */
        private final String action;
    }

    /** 仅允许三种选商入口及有权的询价提醒 -> 读取已发布开关，拒绝枚举其他配置。 */
    @Override
    public boolean enabled(String scene) {
        // 截止提醒属于询价页，未开通时返回 false，不让普通查询错误触发提醒专用筛选。
        if (SrmSwitchEnum.BID_REMINDER.name().equals(scene)) {
            // 查询操作及截止日期必须同时可见。
            require(allowed("srm:bid:query") && fields.canView("srmBid", "deadline"));
            // 只提供是否可用，不附带公司设置。
            return rules.enabled(scene);
        }
        // 状态接口只允许查询本模块涉及的入口开关。
        check(MATERIAL.name().equals(scene) || PURCHASE.name().equals(scene) || BID.name().equals(scene), "选商场景无效");
        return rules.enabled(scene);
    }

    /** 沿用来源权限 -> 过滤供方身份和编码名称 -> 无可用身份时拒绝。 */
    private List<Integer> identities(boolean factory) {
        // 仅询价和当前分布允许按加工厂身份查询。
        List<Integer> result = new ArrayList<>();
        for (PartnerArchiveEnum type : PartnerArchiveEnum.values()) {
            // 必须先能引用主档，才可用其编码筛选、排序。
            if ((factory || type == PartnerArchiveEnum.SUPPLIER) && archives.canReference(type)
                    && fields.canView(type.getFieldResourceCode(), "code")) {
                result.add(type.getValue());
            }
        }
        // 无主档权时不可通过计数推测分类。
        require(!result.isEmpty());
        return result;
    }

    /** 检查供货类别和资格判断必需的原字段 -> 不给无权人员反馈候选数量。 */
    private void sourceAccess() {
        // 判定低等级及受限标签本身也会泄露等级、状态。
        require(visible("srmDirectory", "mainName", "firstName", "name")
                && fields.canView("srmRelation", "cooperationState") && fields.canView("srmScore", "effectiveGrade"));
    }

    /** 检查请求主体和操作权限 -> 合并有效角色与个人授权。 */
    private boolean allowed(String key) {
        // 与来源档案的身份校验保持一致。
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 不重建权限或持久缓存当前请求。
        var current = RequestUtil.getUserPermission();
        return current != null && current.getPermissionList() != null && current.getPermissionList().contains(key);
    }

    /** 逐项复核字段 -> 任一隐藏即不可组合使用。 */
    private boolean visible(String resource, String... keys) {
        // 复用统一字段目录，未知字段也拒绝。
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 分别按面料和辅料授权查询 -> 用实际物料分类映射 -> 按原行次还原重复物料。 */
    private List<Line> purchaseItems(List<Long> ids, boolean lock) {
        // 不将请求类别当作数据范围的依据。
        Map<Long, MaterialItemEntity> material = new HashMap<>();
        for (MaterialArchive archive : MaterialArchive.values()) {
            // 无权档案不查，在原行位置统一报告不可访问。
            if (!allowed(archive.permission + "query") || !visible(archive.resource, "name", "code", "categoryId")) continue;
            // 使用物料 DAO 的最小投影，避免反向依赖物料服务。
            var filter = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getName, MaterialItemEntity::getCode,
                            MaterialItemEntity::getCategoryId, MaterialItemEntity::getAccessoryFlag)
                    .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false).in(MaterialItemEntity::getId, new LinkedHashSet<>(ids))
                    .orderByDesc(MaterialItemEntity::getCreateTime);
            // 显式收敛授权记录后再读取分类。
            items.selectList(scopes.query(filter, archive.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(row -> material.put(row.getId(), row));
        }
        // 一次查询映射，缺失或类型不符均不得按同名目录替代。
        var nodes = material.values().stream().map(MaterialItemEntity::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        // 空分类映射禁止全表扫描。
        Map<Long, Line> paths = nodes.isEmpty() ? Map.of() : super.baseMapper.nodes(nodes, lock).stream()
                .collect(Collectors.toMap(Line::getNodeId, Function.identity()));
        // 同一物料多次出现仍有独立行次、选择事件和摘要。
        List<Line> lines = new ArrayList<>();
        for (Long id : ids) {
            // 只允许按照真实物料计算供货类别。
            var item = material.get(id);
            check(item != null, "第" + (lines.size() + 1) + "行物料停用、不存在或没有查看权限");
            // 分类和物料身份必须一致。
            var path = paths.get(item.getCategoryId());
            check(path != null && matches(item, path), "第" + (lines.size() + 1) + "行物料缺少有效且同类型的供货分类映射");
            // 每条记录持有独立的原物料和顺序信息。
            var line = BeanUtil.copy(path, Line.class);
            line.setLineNo(lines.size() + 1);
            line.setItemId(id);
            line.setCode(item.getCode());
            line.setName(item.getName());
            lines.add(line);
        }
        return lines;
    }

    /** 依据物料已存身份 -> 核对映射类型，拒绝跨档混用。 */
    private static boolean matches(MaterialItemEntity item, Line path) {
        // 供应商只能向相同类型的物料供货。
        return (Boolean.TRUE.equals(item.getAccessoryFlag()) ? SrmMainEnum.ACCESSORY : SrmMainEnum.FABRIC)
                .getValue().equals(path.getMainName());
    }

    /** 读取开关 -> 建立可信需求行 -> 计算交集与提示 -> 只返回用户可见结果。 */
    @Override
    public SrmCandidateVO candidates(SrmCandidateQueryDTO query) {
        // 关闭入口时不要用全量主档冒充可选交集。
        if (!enabled(query.getScene())) return new SrmCandidateVO(false, false, List.of(), List.of());
        require(allowed(SELECT));
        sourceAccess();
        // 不允许同时传物料、规范类或物料节点中的多种来源。
        var hasItems = query.getItemIds() != null && !query.getItemIds().isEmpty();
        check(!(hasItems && (query.getCategoryId() != null || query.getMaterialCategoryId() != null))
                && !(query.getCategoryId() != null && query.getMaterialCategoryId() != null), "请仅指定一种分类来源");
        // 映射缺失不能退化为先选供方。
        List<Line> demands = List.of();
        if (hasItems) {
            demands = purchaseItems(query.getItemIds(), false);
        } else if (query.getMaterialCategoryId() != null) {
            demands = super.baseMapper.nodes(List.of(query.getMaterialCategoryId()), false);
            check(!demands.isEmpty(), "当前节点没有启用的规范供货分类");
        } else if (query.getCategoryId() != null) {
            // 规范类在候选联查中继续校验启用状态和身份。
            Line line = new Line();
            line.setCategoryId(query.getCategoryId());
            demands = List.of(line);
        } else {
            // 无行时仅支持先选供方和物料反查。
            check(PURCHASE.name().equals(query.getScene()) || query.getArchiveId() != null, "请先选择分类或供方");
        }
        // 先得到当前申请的真实授权范围，不能以页面可看组合替代审批资料授权。
        var reasonScope = allowed("srm:relation:query") && visible("srmRelationChange", "reason", "relationId", "targetState")
                ? resolver.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE) : null;
        // 权限和档案身份先于求交集判断。
        var options = super.baseMapper.eligible(categories(demands), identities(BID.name().equals(query.getScene())),
                query.getArchiveId(), false, reasonScope, MATERIAL.name().equals(query.getScene()));
        // 页面始终显示受限组在后。
        return intersection(query, demands, options, rules.enabled(STRICT.name()));
    }

    /** 提取去重分类 -> 用于数据库联查，不改变明细行数。 */
    private static Set<Long> categories(List<Line> demands) {
        // 相同二级分类在 SQL 中仅需一次。
        return demands.stream().map(Line::getCategoryId).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** 按每家可供类别求所有行交集 -> 补齐行次 -> 组内排序 -> 无交集时逐行提示。 */
    SrmCandidateVO intersection(SrmCandidateQueryDTO query, List<Line> demands, List<Line> options, boolean strict) {
        // 仅对有字段查看权的供方依据赋值。
        boolean explain = fields.canView("srmScore", "gradeReason");
        // 状态与生效时间分别授权。
        boolean time = fields.canView("srmRelation", "stateTime");
        // 网址须具备档案扩展查看权并符合 HTTP 安全约束。
        boolean website = fields.canView("srmProfile", "website");
        // 每个档案逐类唯一，不允许错把材料名称或重复行数当作覆盖证明。
        var byArchive = options.stream().collect(Collectors.groupingBy(Line::getArchiveId, LinkedHashMap::new,
                Collectors.toMap(Line::getCategoryId, Function.identity(), (first, second) -> first, LinkedHashMap::new)));
        // 关键字只在有权编码和名称上匹配。
        String keyword = StringUtils.trimToEmpty(query.getKeyword());
        // 按所有需求分类求交集，保留各自独立的等级与合作状态。
        Set<Long> required = categories(demands);
        List<Candidate> result = new ArrayList<>();
        for (var rows : byArchive.values()) {
            if (!rows.keySet().containsAll(required)) continue;
            // 同一供方所有类别共用主档名称和编号。
            var archive = rows.values().iterator().next();
            if (!StringUtils.containsIgnoreCase(archive.getCode(), keyword)
                    && !StringUtils.containsIgnoreCase(archive.getName(), keyword)) continue;
            // 先选供方时只展示其真实供货范围。
            var basis = demands.isEmpty() ? rows.values() : demands;
            List<Line> details = new ArrayList<>();
            for (Line demand : basis) {
                // 不复用对象，避免相同分类行覆盖前一行。
                Line detail = BeanUtil.copy(rows.get(demand.getCategoryId()), Line.class);
                detail.setItemId(demand.getItemId());
                detail.setLineNo(details.size() + 1);
                detail.setStamp(stamp(detail));
                if (!time) detail.setStateTime(null);
                if (!explain) detail.setExplanation(null);
                else if (UNRATED.equals(detail.getGrade()) && StringUtils.isBlank(detail.getExplanation())) {
                    detail.setExplanation("暂无生效等级，待核实评分或定级条件");
                }
                details.add(detail);
            }
            // 按最弱行筛等级，任意一行命中状态即可。
            String grade = weakest(details);
            if (query.getGrade() != null && !grade.equals(query.getGrade())) continue;
            if (query.getState() != null && details.stream().noneMatch(d -> query.getState().equals(d.getState()))) continue;
            // 链接不允许执行脚本或使用非网络协议。
            String url = website && StringUtils.startsWithAny(archive.getWebsite(), "http://", "https://") ? archive.getWebsite() : null;
            result.add(new Candidate(archive.getArchiveId(), archive.getCode(), archive.getName(), url, grade,
                    details.stream().anyMatch(SrmSelectionServiceImpl::limited),
                    details.stream().anyMatch(SrmSelectionServiceImpl::warning), aggregate(details), details));
        }
        // 排序不会把限制组提到常规组之前。
        result.sort(ordering(query));
        // 仅在缺少可供交集时提示拆分，不把关键词无匹配误报为业务冲突。
        List<String> conflicts = new ArrayList<>();
        if (!required.isEmpty() && byArchive.values().stream().noneMatch(m -> m.keySet().containsAll(required))) {
            for (Line demand : demands) {
                // 不透露未授权供方名称或停用档案值。
                boolean any = byArchive.values().stream().anyMatch(m -> m.containsKey(demand.getCategoryId()));
                conflicts.add("第" + (conflicts.size() + 1) + "行" + (any ? "与其他行没有共同可选供方，请分单选择"
                        : "没有合格供方，请核对分类、合作状态与供货关系"));
            }
        }
        return new SrmCandidateVO(true, strict, result, conflicts);
    }

    /** 按最弱等级、指定列和编码稳定排序 -> 强制将受限放在最后。 */
    static Comparator<Candidate> ordering(SrmCandidateQueryDTO query) {
        // 反向排序只影响组内第一排序键。
        Comparator<Candidate> within = switch (StringUtils.defaultString(query.getSort())) {
            case "code" -> Comparator.comparing(Candidate::getCode);
            case "name" -> Comparator.comparing(Candidate::getName);
            case "state" -> Comparator.comparing(c -> c.getLines().get(0).getState());
            default -> Comparator.comparingInt(c -> rank(c.getGrade()));
        };
        if (Boolean.TRUE.equals(query.getDesc())) within = within.reversed();
        return Comparator.comparing(Candidate::isLimited).thenComparing(within)
                .thenComparing(Candidate::getCode).thenComparing(Candidate::getArchiveId);
    }

    /** 业务等级从高到低 -> 未定级排末位。 */
    static int rank(String grade) {
        // SQL 只投影合法等级或未定级。
        return UNRATED.equals(grade) ? Integer.MAX_VALUE : SrmGradeEnum.valueOf(grade).ordinal();
    }

    /** 全部匹配行 -> 以最弱行作为摘要。 */
    private static String weakest(List<Line> lines) {
        return lines.stream().map(Line::getGrade).max(Comparator.comparingInt(SrmSelectionServiceImpl::rank)).orElseThrow();
    }

    /** B 仍允许无提示参与采购 -> 仅统计口径将其视作非优质。 */
    static boolean warning(Line line) {
        return CooperationState.FORMAL.name().equals(line.getState()) && rank(line.getGrade()) > SrmGradeEnum.B.ordinal();
    }

    /** 合作状态 -> 决定是否需要选用理由。 */
    private static boolean limited(Line line) {
        return CooperationState.LIMITED.name().equals(line.getState());
    }

    /** 从受控业务版本生成复核值 -> 不向客户端返回内部版本或原始评分。 */
    private static String stamp(Line line) {
        // 摘要只用于识别陈旧选择，永不代替服务端复查和动作授权。
        return digest(line.getArchiveId() + "/" + line.getItemId() + "/" + line.getCategoryId() + "/"
                + line.getGrade() + "/" + line.getState() + "/" + line.getRelationVersion() + "/"
                + line.getScoreVersion() + "/" + line.getRuleId());
    }

    /** 按选择顺序归并 -> 单行与拆单摘要一致。 */
    private static String aggregate(List<Line> lines) {
        return lines.size() == 1 ? lines.get(0).getStamp() : digest(lines.stream().map(Line::getStamp).collect(Collectors.joining()));
    }

    /** 使用 JDK 固定长度摘要 -> 比较候选版本，不记录敏感内容。 */
    private static String digest(String text) {
        try {
            // 固定编码方便不同服务节点交叉复核。
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException failure) {
            // 标准算法缺失时必须阻止继续复核。
            log.error("选商 - 摘要算法不可用, algorithm: {}", "SHA-256", failure);
            throw new IllegalStateException(failure);
        }
    }

    /** 限制供方需理由 -> 强制模式低等级须确认 -> 旧候选一律重新选择。 */
    static void confirm(Line line, Boolean confirmed, String reason, String expected, boolean strict) {
        // 确认信息仅在同一真实组合上生效。
        String prefix = "第" + line.getLineNo() + "行";
        check(expected == null || expected.equals(line.getStamp()), prefix + "供货分类、等级或状态已变化，请重新选择确认");
        check(StringUtils.length(reason) <= REASON_LIMIT, prefix + "选商理由最多500字");
        check(!limited(line) || StringUtils.isNotBlank(reason), prefix + "限制合作，请填写选用理由");
        check(!strict || !warning(line) || Boolean.TRUE.equals(confirmed), prefix + "请注意，当前选择为低等级供应商，请人工确认");
    }

    /** 复核单类供方 -> 当前关系缺失或暂停即拒绝 -> 生成本次选择依据。 */
    private Line selected(Long categoryId, Long archiveId, boolean bid, boolean lock) {
        // 经其他业务的开放路径使用选商，需要该应用另获候选授权。
        RequestUtil.requireOpenRoute("GET /openapi/srm/selection/candidates");
        require(allowed(SELECT));
        sourceAccess();
        check(categoryId != null && archiveId != null, "请选择有效的分类及供方");
        // 只有指定类别和供方的组合需要加锁。
        var available = super.baseMapper.eligible(List.of(categoryId), identities(bid), archiveId, lock, null, !bid);
        check(available.size() == 1, "当前供方不具备本类供货资格，请核对启停、合作状态和供货关系");
        // 物料首存与单分类询价都以单行为核对单位。
        Line line = available.get(0);
        line.setLineNo(1);
        line.setStamp(stamp(line));
        return line;
    }

    /** 校验原关系 -> 按同一入口的确认规则复核，不计作采购。 */
    @Override
    public void bid(Long categoryId, Long archiveId, Boolean confirmed, String reason) {
        // 内部询价由调用者控制该环节是否开放，已进入校验则不得跳过资格。
        confirm(selected(categoryId, archiveId, true, true), confirmed, reason, null, rules.enabled(STRICT.name()));
    }

    /** 解析当前物料节点 -> 方向与类型一致时返回路径，否则进入未映射分支。 */
    private Line materialPath(MaterialItemEntity item, boolean lock) {
        if (item.getCategoryId() == null) return null;
        // 未映射旧库不能因为类别同名进入新库。
        var paths = super.baseMapper.nodes(List.of(item.getCategoryId()), lock);
        return paths.size() == 1 && matches(item, paths.get(0)) ? paths.get(0) : null;
    }

    /** 开关启用且选了供方 -> 只读校验映射、供方与确认。 */
    @Override
    public void validateMaterial(MaterialItemEntity item, Boolean confirmed, String reason, String stamp) {
        if (item.getSupplierId() == null || !enabled(MATERIAL.name())) return;
        // 预检不产生业务记录或要求外部事务。
        var path = materialPath(item, false);
        check(path != null, "无法选择供方，请先核实物料与供货分类对应关系");
        confirm(selected(path.getCategoryId(), item.getSupplierId(), false, false), confirmed, reason, stamp, rules.enabled(STRICT.name()));
    }

    /** 原单事务内锁映射 -> 真实供方强制校验，未选保留异常 -> 追加独立事件。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void material(MaterialItemEntity item, boolean first, Boolean confirmed, String reason, String stamp) {
        if (!enabled(MATERIAL.name())) return;
        // 真实物料 ID 固定首存计次，修改时由档案乐观锁版本隔离重试。
        var path = materialPath(item, true);
        var event = first ? Event.FIRST : Event.CHANGE;
        var fact = fact(MATERIAL, event, item.getId(), item.getId(), first ? 0 : item.getVersion());
        fact.setItemId(item.getId());
        fact.setSourceNo(item.getCode());
        fact.setItemCode(item.getCode());
        fact.setItemName(item.getName());
        fact.setSourceCreatorId(item.getCreateBy());
        fact.setSourceDepartmentId(item.getDepartmentId());
        fact.setAccessoryFlag(Boolean.TRUE.equals(item.getAccessoryFlag()));
        if (item.getSupplierId() == null) {
            // 未选与缺少映射单独标识，不计入有效选择。
            if (path != null) copyPath(fact, path);
            fact.setException(path == null ? "未选择供方，分类映射缺失" : "未选择供方");
        } else {
            check(path != null, "缺少有效分类映射，无法确认供方");
            // 当时可选的 S/A 家数只取当前物料的规范分类。
            var chosen = selected(path.getCategoryId(), item.getSupplierId(), false, true);
            confirm(chosen, confirmed, reason, stamp, rules.enabled(STRICT.name()));
            var options = super.baseMapper.eligible(List.of(path.getCategoryId()), identities(false), null, false, null, true);
            capture(fact, chosen, confirmed, reason, (int) options.stream().filter(SrmSelectionServiceImpl::quality).count());
        }
        // 与原物料操作同事务，失败须回滚主档。
        RequestUtil.verifyCurrentSession();
        check(super.save(fact), "物料选商事实保存失败");
        log.info("选商 - 记录物料事件, itemId: {}", item.getId());
    }

    /** 逐行建议按行优先、单头次之 -> 仅检查实际有建议的组合，不把建议计为成交。 */
    @Override
    public void suggest(TradeOrderEntity row, List<OrderLineEntity> lines) {
        if (!enabled(PURCHASE.name()) || lines.isEmpty()) return;
        // 复用申购单及采购草稿恢复，采购不采信明细中的建议值。
        boolean requisition = OrderKind.FABRIC_REQUISITION.name().equals(row.getKind())
                || OrderKind.ACCESSORY_REQUISITION.name().equals(row.getKind());
        // 未有建议的申购不强制提前选商。
        List<Long> suggested = lines.stream().map(l -> requisition && l.getSuggestedSupplierId() != null
                ? l.getSuggestedSupplierId() : row.getPartyId()).toList();
        if (suggested.stream().allMatch(Objects::isNull)) return;
        // 批量读取指定来源与候选，避免按物料重复访问数据库。
        var demands = purchaseItems(lines.stream().map(OrderLineEntity::getItemId).toList(), true);
        var pool = pool(demands);
        for (int i = 0; i < suggested.size(); i++) {
            // 按行校验，不要求其他行也由该建议供方供货。
            Long archiveId = suggested.get(i);
            if (archiveId != null) {
                check(pool.getOrDefault(archiveId, Map.of()).containsKey(demands.get(i).getCategoryId()),
                        "第" + (i + 1) + "行供方已不满足供货条件");
            }
        }
    }

    /** 按物料查真实分类 -> 筛选各分类唯一候选 -> 缺失和多解不推断。 */
    @Override
    public Map<Long, Long> uniqueSuppliers(Set<Long> itemIds) {
        if (itemIds.isEmpty() || !enabled(PURCHASE.name())) return Map.of();
        // 先按授权范围取得业务行，再按规范类别分组。
        var demands = purchaseItems(new ArrayList<>(itemIds), false);
        var options = pool(demands).values().stream().flatMap(m -> m.values().stream())
                .collect(Collectors.groupingBy(Line::getCategoryId));
        // 仅返回确实唯一的物料，最终保存仍需检查确认与限制。
        Map<Long, Long> unique = new HashMap<>();
        for (Line demand : demands) {
            var choices = options.getOrDefault(demand.getCategoryId(), List.of());
            if (choices.size() == 1) unique.put(demand.getItemId(), choices.get(0).getArchiveId());
        }
        return unique;
    }

    /** 先选供方 -> 查当前可选的有效规范类别 -> 反查覆盖的所有原物料节点。 */
    @Override
    public List<Long> purchasableNodes(Long archiveId) {
        if (!enabled(PURCHASE.name()) || archiveId == null) return List.of();
        RequestUtil.requireOpenRoute("GET /openapi/srm/selection/candidates");
        require(allowed(SELECT));
        sourceAccess();
        // 仅物料映射可用于筛选采购来源。
        var ids = categories(super.baseMapper.eligible(List.of(), identities(false), archiveId, false, null, false));
        return ids.isEmpty() ? List.of() : super.baseMapper.materialNodes(ids);
    }

    /** 批量读取全行涉及类别 -> 供方和分类二维索引，供资格判断和候选数共用。 */
    private Map<Long, Map<Long, Line>> pool(List<Line> demands) {
        RequestUtil.requireOpenRoute("GET /openapi/srm/selection/candidates");
        require(allowed(SELECT));
        sourceAccess();
        return super.baseMapper.eligible(categories(demands), identities(false), null, false, null, false).stream()
                .collect(Collectors.groupingBy(Line::getArchiveId, Collectors.toMap(Line::getCategoryId, Function.identity())));
    }

    /** 已锁原单 -> 读取该行最近决定 -> 撤审仅冲回有效事件，其他环节复核并写一次。 */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void purchase(TradeOrderEntity order, List<OrderLineEntity> lines, String event, Boolean confirmed, String reason) {
        // 撤销未结记录不应受后来停用、权限或开关变化阻碍。
        Event action = Event.valueOf(event);
        // 外部授权不依赖本地选商开关。停用、撤回或降为仅物料后，历史草稿亦不可提交或审批。
        if (action != Event.REVERSE && order.getPartyId() != null) {
            var mode = super.baseMapper.lockExternalMode(order.getPartyId());
            check(mode == null || ExternalSupplierMode.PURCHASE.equalsValue(mode), "来源系统未授权该供应商采购");
        }
        if (action != Event.REVERSE && !enabled(PURCHASE.name())) return;
        check(order.getId() != null && order.getVersion() != null, "请在采购单保存后记录选商依据");
        // 读取原单所有事件，按业务版本与主键倒序，不受同秒连续审批影响。
        var history = super.lambdaQuery().eq(SrmSelectionEntity::getScene, PURCHASE.name())
                .eq(SrmSelectionEntity::getSourceId, order.getId())
                .orderByDesc(SrmSelectionEntity::getSourceVersion, SrmSelectionEntity::getId).list();
        // 最近事件用于校验业务重放及撤销动作。
        Map<Long, SrmSelectionEntity> latest = new LinkedHashMap<>();
        history.stream().filter(row -> action == Event.REVERSE || !Event.REVERSE.name().equals(row.getEvent()))
                .forEach(row -> latest.putIfAbsent(row.getLineId(), row));
        // 全部复核完成后才向原事务写入批量事件。
        List<SrmSelectionEntity> writes = new ArrayList<>();
        if (action == Event.REVERSE) {
            // 已冲回、无可证来源和从未生效的草稿不补造反向事实。
            for (var old : latest.values()) {
                if (!Event.EFFECTIVE.name().equals(old.getEvent())) continue;
                // 复制原来真实业务值，重新记录反向事件操作者。
                var reversal = BeanUtil.copy(old, SrmSelectionEntity.class);
                reversal.setId(null);
                reversal.setCreateBy(null);
                reversal.setUpdateBy(null);
                reversal.setCreateTime(null);
                reversal.setUpdateTime(null);
                reversal.setSourceVersion(order.getVersion());
                reversal.setEvent(action.name());
                actor(reversal);
                writes.add(reversal);
            }
        } else {
            check(!lines.isEmpty() && order.getPartyId() != null, "采购须选择供方及有效物料行");
            // 真实物料决定可选类别，锁指定供方，其他可选供方只用于记录当时优质家数。
            var demands = purchaseItems(lines.stream().map(OrderLineEntity::getItemId).toList(), true);
            var required = categories(demands);
            var eligible = super.baseMapper.eligible(required, identities(false), order.getPartyId(), true, null, false).stream()
                    .collect(Collectors.toMap(Line::getCategoryId, Function.identity()));
            // 只有能供整张单的档案，才是该采购行当时可选的优质替代。
            var alternatives = pool(demands).values().stream().filter(m -> m.keySet().containsAll(required))
                    .flatMap(m -> m.values().stream()).filter(SrmSelectionServiceImpl::quality)
                    .collect(Collectors.groupingBy(Line::getCategoryId, Collectors.summingInt(v -> 1)));
            // 强制确认开关按单读取。
            boolean strict = rules.enabled(STRICT.name());
            List<Line> chosen = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i);
                var demand = demands.get(i);
                check(line.getId() != null, "采购明细尚未保存");
                check(eligible.containsKey(demand.getCategoryId()), "第" + (i + 1) + "行供方已不合格，请复核合作状态或拆单");
                // 从当前锁定的组合取得等级与状态，不信任来源单的历史显示值。
                var match = BeanUtil.copy(eligible.get(demand.getCategoryId()), Line.class);
                match.setLineNo(i + 1);
                match.setItemId(line.getItemId());
                match.setStamp(stamp(match));
                chosen.add(match);
                // 去重以已锁原单版本为依据，不依赖前端按钮状态。
                var previous = latest.get(line.getId());
                if (previous != null && action.name().equals(previous.getEvent())
                        && Objects.equals(previous.getSourceVersion(), order.getVersion())) continue;
                var row = fact(PURCHASE, action, order.getId(), line.getId(), order.getVersion());
                row.setSourceCreatorId(order.getCreateBy());
                row.setSourceDepartmentId(order.getDepartmentId());
                row.setCompanyId(order.getCompanyId());
                row.setSourceNo(order.getOrderNo());
                row.setAccessoryFlag(OrderKind.ACCESSORY_PURCHASE.name().equals(order.getKind()));
                row.setItemId(line.getItemId());
                row.setItemCode(demand.getCode());
                row.setItemName(demand.getName());
                row.setPrice(line.getPrice());
                // 明细优先，提交及审批沿用同一决定的真实理由和确认。
                Boolean accepted = line.getSelectionConfirmed() == null ? confirmed : line.getSelectionConfirmed();
                String note = StringUtils.defaultIfBlank(line.getSelectionReason(), reason);
                if (previous != null && action != Event.DRAFT) {
                    check(unchanged(previous, row, match), "第" + (i + 1) + "行供方、价格、分类、状态或等级已变，请退回草稿重新确认");
                    // 审核事件操作人由 createBy 留存，报表选择人和部门沿用原决策人。
                    row.setOperatorId(previous.getOperatorId());
                    row.setOperatorName(previous.getOperatorName());
                    row.setDepartmentId(previous.getDepartmentId());
                    row.setDepartmentName(previous.getDepartmentName());
                    row.setException(previous.getException());
                    if (accepted == null) accepted = previous.getConfirmed();
                    if (note == null) note = previous.getReason();
                } else if (action != Event.DRAFT) {
                    // 切换前未记录选择依据的在途旧单不能用审核人和今天的等级推断原选择。
                    row.setException("缺少原草稿选择依据，当前复核结果仅供追溯");
                    row.setOperatorName(null);
                    row.setDepartmentName(null);
                    row.setDepartmentId(null);
                }
                confirm(match, accepted, note, line.getSelectionStamp(), strict);
                capture(row, match, accepted, note, alternatives.getOrDefault(match.getCategoryId(), 0));
                writes.add(row);
            }
            // 逐行确认外再校验单头选择时的交集，识别行增删以及改类。
            check(order.getSelectionStamp() == null || aggregate(chosen).equals(order.getSelectionStamp()),
                    "单据行或选商依据发生变化，请刷新并重新选择供方");
        }
        if (!writes.isEmpty()) {
            // 选商与原采购是一笔操作，批量写入失败回滚整单。
            RequestUtil.verifyCurrentSession();
            check(super.saveBatch(writes), "选商事件保存失败");
            log.info("选商 - 记录采购事件, orderId: {}", order.getId());
        }
    }

    /** 旧草稿或提交 -> 比对重新读取的物料、供方及价格版本，价格忽略无意义的尾零。 */
    static boolean unchanged(SrmSelectionEntity previous, SrmSelectionEntity row, Line match) {
        return Objects.equals(previous.getItemId(), row.getItemId())
                && Objects.equals(previous.getArchiveId(), match.getArchiveId())
                && Objects.equals(previous.getCategoryId(), match.getCategoryId())
                && Objects.equals(previous.getGrade(), match.getGrade())
                && Objects.equals(previous.getState(), match.getState())
                && Objects.equals(previous.getRelationVersion(), match.getRelationVersion())
                && Objects.equals(previous.getScoreVersion(), match.getScoreVersion())
                && Objects.equals(previous.getRuleId(), match.getRuleId())
                && Objects.compare(previous.getPrice(), row.getPrice(), Comparator.nullsLast(BigDecimal::compareTo)) == 0;
    }

    /** 统计只认 S/A -> 限制组仍按真实等级计算。 */
    private static boolean quality(Line line) {
        return rank(line.getGrade()) <= SrmGradeEnum.A.ordinal();
    }

    /** 创建不可改事件 -> 保存可信来源行与版本 -> 固定当时操作者。 */
    private static SrmSelectionEntity fact(SrmSwitchEnum scene, Event event, Long id, Long lineId, Integer version) {
        var row = new SrmSelectionEntity();
        row.setScene(scene.name());
        row.setEvent(event.name());
        row.setSourceId(id);
        row.setLineId(lineId);
        row.setSourceVersion(version);
        row.setVersion(0);
        actor(row);
        return row;
    }

    /** 取当前真实操作者 -> 固化业务时点、姓名和部门。 */
    private static void actor(SrmSelectionEntity row) {
        var user = RequestUtil.getRequestUser();
        check(user != null && user.getUserId() != null, "缺少选商操作身份");
        row.setOperatorId(user.getUserId());
        row.setOperatorName(user.getUserName());
        row.setDepartmentId(user.getDepartmentId());
        row.setDepartmentName(user.getDepartmentName());
        row.setOccurTime(DateUtil.now());
    }

    /** 复制当时分类路径 -> 后续重命名不影响事实。 */
    private static void copyPath(SrmSelectionEntity row, Line line) {
        row.setCategoryId(line.getCategoryId());
        row.setMainName(line.getMainName());
        row.setFirstName(line.getFirstName());
        row.setCategoryName(line.getCategoryName());
    }

    /** 复制受控组合 -> 写入规则、评分版本和用户确认。 */
    private static void capture(SrmSelectionEntity row, Line line, Boolean confirmed, String reason, int count) {
        copyPath(row, line);
        row.setArchiveId(line.getArchiveId());
        row.setArchiveCode(line.getCode());
        row.setArchiveName(line.getName());
        row.setGrade(line.getGrade());
        row.setState(line.getState());
        row.setRuleId(line.getRuleId());
        row.setScoreVersion(line.getScoreVersion());
        row.setRelationVersion(line.getRelationVersion());
        row.setReason(StringUtils.stripToNull(reason));
        row.setConfirmed(Boolean.TRUE.equals(confirmed));
        row.setQualityCount(count);
    }

    /** 固定排序来源 -> 生成受控分页 -> 同条件读取计数与明细。 */
    @Override
    public PageResult<SrmSelectionVO> queryPage(SrmSelectionQueryDTO query) {
        // 禁止旧的动态排序绕过字段目录。
        query.setSortItemList(null);
        Page<SrmSelectionVO> page = PageUtil.convert2PageQuery(query);
        // CTE 汇总结果按输出组计数，避免分页插件将整体比例改成原始行数。
        page.setOptimizeCountSql(false);
        return PageUtil.convert2PageResult(page, report(query, page));
    }

    /** 根据报表确定相关列 -> 交由原有 Excel 工具统一裁剪，不输出其他报表空列。 */
    @Override
    public List<String> exportColumns(SrmSelectionQueryDTO query) {
        return switch (Report.valueOf(query.getReport())) {
            case RATIO -> {
                // 仅分组时保留对应层级的名称。
                List<String> columns = new ArrayList<>();
                if (!"TOTAL".equals(query.getGroupBy())) columns.addAll(List.of("mainName", "firstName"));
                if ("CATEGORY".equals(query.getGroupBy())) columns.add("categoryName");
                columns.addAll(List.of("totalCount", "missedCount", "ratio", "unratedCount", "improvableCount"));
                yield columns;
            }
            case DISTRIBUTION -> List.of("mainName", "firstName", "categoryName", "importance", "grade",
                    "supplierCount", "uniqueCount", "occurTime");
            case PARTNERS -> List.of("mainName", "firstName", "categoryName", "importance", "archiveCode",
                    "archiveName", "grade", "state", "occurTime");
            default -> List.of("scene", "event", "sourceNo", "itemCode", "itemName", "archiveCode", "archiveName",
                    "mainName", "firstName", "categoryName", "grade", "state", "operatorName", "departmentName",
                    "occurTime", "reason", "confirmed", "qualityCount", "exception", "scoreVersion");
        };
    }

    /** 导出独立校验 -> 一次按相同条件取完整授权行 -> 转成可读业务列。 */
    @Override
    public List<SrmSelectionExcelVO> exportRows(SrmSelectionQueryDTO query) {
        require(allowed("srm:selection:export"));
        PageUtil.validateHeaders(query);
        // 多读一条用于识别超限，不能只导当前页。
        var rows = report(query, new Page<>(1, EXPORT_LIMIT + 1L, false));
        check(!rows.isEmpty(), "暂无可导出的数据");
        check(rows.size() <= EXPORT_LIMIT, "导出超过五万条，请缩小筛选范围");
        return rows.stream().map(row -> {
            // 按同一事实逐行投影，字段目录在开流前再次裁剪。
            var out = BeanUtil.copy(row, SrmSelectionExcelVO.class);
            if (row.getScene() != null) out.setScene(SrmSwitchEnum.valueOf(row.getScene()).getDesc());
            if (row.getEvent() != null) out.setEvent(Event.valueOf(row.getEvent()).title);
            if (row.getConfirmed() != null) out.setConfirmed(row.getConfirmed() ? "是" : "否");
            if (UNRATED.equals(row.getGrade())) out.setGrade("未定级");
            if (row.getState() != null) out.setState(stateLabel(CooperationState.valueOf(row.getState())));
            return out;
        }).toList();
    }

    /**
     * 复核入口和原报表 -> 以全部筛选行固化统计依据 -> 再验会话后追加版本。
     * @param query 仅限实时原报表，明细以外的历史下钻不允许单独封存
     * @return 封存版本主键；空集、超限、同秒重复或无权时拒绝
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long seal(SrmSelectionQueryDTO query) {
        // 禁止利用有权回看的旧版本生成新的同名实时版本。
        require(allowed("srm:selection:seal"));
        // 对调用应用、本人和固定报表类型做交叉检查。
        Report report = editionAccess(query);
        // 表头过滤也必须在授权范围之内。
        PageUtil.validateHeaders(query);
        // 与原报表复用日期、分类、操作及面辅料来源权限校验。
        var ranges = reportRanges(query, report);
        // 多取一条判定超限。RATIO 保存全部分母行，不保存汇总结果。
        var basis = super.baseMapper.editionRows(new Page<>(1, EXPORT_LIMIT + 1L, false),
                query, ranges, identities(report == Report.DISTRIBUTION));
        // 空版本和截断后的版本均不能作为核对依据。
        check(!basis.isEmpty(), "当前范围没有可封存的记录");
        check(basis.size() <= EXPORT_LIMIT, "封存依据超过五万条，请缩小筛选范围");
        // 只接受服务端的来源标识，不持久化原查询中的名称、表头文本或其他任意输入。
        var edition = new SrmSelectionEditionEntity();
        // 绑定应用入口和固定报表元数据。创建人由当前会话自动填充。
        edition.setOpenAccount(openAccount());
        edition.setReport(query.getReport());
        edition.setScene(query.getScene());
        edition.setGroupLevel(report == Report.RATIO ? query.getGroupBy() : null);
        edition.setStartDate(query.getStartDate());
        edition.setEndDate(query.getEndDate());
        edition.setCreateTime(DateUtil.now().withNano(0));
        edition.setBasis(basis);
        // 长查询完成后复核代办人授权代次。
        RequestUtil.verifyCurrentSession();
        try {
            // 单条原子插入；数据库约束拦截同一秒的并发提交。
            check(editions.insert(edition) == 1, "封存未完成，请刷新版本列表");
        } catch (DuplicateKeyException conflict) {
            // 冲突日志不附带含业务数据的绑定参数。
            log.error("选商 - 封存冲突, report: {}", report);
            throw new BusinessException("同一秒内已有封存版本，请刷新版本列表");
        }
        // 只记录版本定位键，汇总与行内容不入日志。
        log.info("选商 - 封存报表, editionId: {}", edition.getId());
        return edition.getId();
    }

    /**
     * 按原场景核对版本权限 -> 仅查本人和本入口的元数据 -> 按时间倒序列出选择项。
     * @param query 原报表种类及场景
     * @return 近期版本；无可用原档权限时拒绝
     */
    @Override
    public List<SrmSelectionEditionVO> queryEditions(SrmSelectionQueryDTO query) {
        // 版本列表不回显实际行数或原筛选内容。
        Report report = editionAccess(query);
        // 目录本身须能打开对应报表。比例按可见的基础层级校验，细分层级在查询中再裁剪。
        if (report == Report.RATIO) query.setGroupBy("TOTAL");
        reportRanges(query, report);
        identities(report == Report.DISTRIBUTION);
        // 除场景外，版本选择器不依赖实时筛选。
        var wrapper = ownEditions().eq(SrmSelectionEditionEntity::getReport, report.name())
                .eq(SrmSelectionEditionEntity::getScene, query.getScene())
                .orderByDesc(SrmSelectionEditionEntity::getCreateTime);
        // 不让撤销分类查看权的账号通过目录获知不可见的汇总层级。
        if (report == Report.RATIO && !visible(RESOURCE, "mainName", "firstName")) {
            wrapper.eq(SrmSelectionEditionEntity::getGroupLevel, "TOTAL");
        } else if (report == Report.RATIO && !visible(RESOURCE, "categoryName", "categoryId")) {
            wrapper.ne(SrmSelectionEditionEntity::getGroupLevel, "CATEGORY");
        }
        // 只投影元数据，避免拉取大批版本明细。
        var rows = editions.selectList(new Page<>(1, EDITION_CHOICES, false), wrapper);
        // 只输出本人版本时间与原报表入口，不附带审核人等内部信息。
        return rows.stream().map(row -> {
            // 明确将数据库层级转换为请求分组。
            var view = BeanUtil.copy(row, SrmSelectionEditionVO.class);
            view.setGroupBy(row.getGroupLevel());
            if (report == Report.DISTRIBUTION) view.setScene(null);
            return view;
        }).toList();
    }

    /** 只允许原报表 -> 校验版本与来源授权 -> 固定报表的场景，防止错误归类。 */
    private Report editionAccess(SrmSelectionQueryDTO query) {
        // 应用须能读取对应原报表，授权版本操作不自动获得实时读取能力。
        RequestUtil.requireOpenRoute(REPORT_ROUTE);
        // 版本时间沿用选商事件的时间查看权。
        require(allowed(EDITIONS) && visible(RESOURCE, "occurTime") && RequestUtil.getRequestUserId() != null);
        // 下钻、异常及再封存均不作为独立统计版本。
        Report report = Report.valueOf(query.getReport());
        check(query.getEditionId() == null && (report == Report.DETAIL || report == Report.RATIO
                || report == Report.DISTRIBUTION), "只能选择实时明细、比例或等级分布报表");
        if (report == Report.DISTRIBUTION) {
            // 分布不属于采购或物料的某个事件场景。
            query.setScene("");
        } else {
            // 采购比例只允许采购事实，明细必须明确场景。
            if (report == Report.RATIO) query.setScene(PURCHASE.name());
            check(query.getScene() != null, "请选择物料或采购场景");
        }
        return report;
    }

    /** 区分网页与开放平台调用 -> 服务账号和代办人共同限定版本范围。 */
    private static long openAccount() {
        // 网页请求没有专属账号，数据库使用零值区分。
        return Objects.requireNonNullElse(RequestUtil.getOpenAccount(), 0L);
    }

    /** 绑定本人和入口 -> 在数据库投影中排除大字段及内部账号。 */
    private static LambdaQueryWrapper<SrmSelectionEditionEntity> ownEditions() {
        // 不接受请求指定经办人，管理员同样只可回看本人封存版本。
        return Wrappers.lambdaQuery(SrmSelectionEditionEntity.class)
                .select(SrmSelectionEditionEntity::getId, SrmSelectionEditionEntity::getReport,
                        SrmSelectionEditionEntity::getScene, SrmSelectionEditionEntity::getGroupLevel,
                        SrmSelectionEditionEntity::getStartDate, SrmSelectionEditionEntity::getEndDate,
                        SrmSelectionEditionEntity::getCreateTime)
                .eq(SrmSelectionEditionEntity::getCreateBy, RequestUtil.getRequestUserId())
                .eq(SrmSelectionEditionEntity::getOpenAccount, openAccount());
    }

    /** 验证本人版本 -> 核准原报表与下钻关系 -> 校验原权限，拒绝借用其他场景。 */
    private SrmSelectionEditionEntity readEdition(SrmSelectionQueryDTO query, Report report) {
        // 应用查询与导出均要求原报表和版本读取操作。
        RequestUtil.requireOpenRoute(REPORT_ROUTE);
        RequestUtil.requireOpenRoute("GET /openapi/srm/selection/editions");
        // 版本时间与版本操作分别授权。
        require(allowed(EDITIONS) && visible(RESOURCE, "occurTime") && RequestUtil.getRequestUserId() != null);
        // 与 SQL 报表读取之间版本不可修改。
        var edition = editions.selectOne(ownEditions().eq(SrmSelectionEditionEntity::getId, query.getEditionId()));
        require(edition != null);
        // 即使从比例下钻到明细也不能绕过比例报表授权。
        Report original = Report.valueOf(edition.getReport());
        require(allowed("srm:selection:" + original.action));
        // 允许的跨类型读取仅为有权的比例明细或分布名单，禁止历史事件与异常混用。
        require(original == report || original == Report.RATIO && report == Report.DETAIL
                || original == Report.DISTRIBUTION && report == Report.PARTNERS);
        if (original != report) {
            // 直调下钻接口时也要求当前账号可查看原版本的统计列和对应分类层级。
            var parent = new SrmSelectionQueryDTO();
            parent.setReport(original.name());
            parent.setGroupBy(edition.getGroupLevel());
            reportRanges(parent, original);
        }
        if (original != Report.DISTRIBUTION) {
            // 物料和采购的身份及记录授权相互独立。
            require(Objects.equals(edition.getScene(), query.getScene()));
        }
        if (report == Report.RATIO) {
            // 比例版本只使用当时选定的汇总层级。
            check(Objects.equals(query.getGroupBy(), edition.getGroupLevel()), "请选择封存时使用的汇总层级");
        }
        return edition;
    }

    /** 报表权限与过滤字段校验 -> 按面辅料解析来源与人员权限 -> 返回授权范围。 */
    private List<ResolvedDataScope> reportRanges(SrmSelectionQueryDTO query, Report report) {
        // 原报表和封存版使用相同的操作、来源与筛选字段校验。
        require(allowed("srm:selection:" + report.action));
        sourceAccess();
        // 当前分布使用有效组合，其他报表只读业务发生时的事实。
        boolean distribution = report == Report.DISTRIBUTION || report == Report.PARTNERS;
        if (distribution) {
            require(visible(RESOURCE, "mainName", "firstName", "categoryName", "categoryId", "grade"));
            if (report == Report.DISTRIBUTION) require(visible(RESOURCE, "supplierCount", "uniqueCount"));
            check(query.getStartDate() == null && query.getEndDate() == null && query.getDepartmentId() == null
                    && query.getSourceId() == null && query.getLineId() == null, "当前分布不允许按历史单据筛选");
        } else if (report == Report.RATIO) {
            query.setScene(PURCHASE.name());
            check(query.getGroupBy() != null, "请选择比例分组");
            require(visible(RESOURCE, "grade", "totalCount", "missedCount", "ratio"));
            if (!"TOTAL".equals(query.getGroupBy())) require(visible(RESOURCE, "mainName", "firstName"));
            if ("CATEGORY".equals(query.getGroupBy())) require(visible(RESOURCE, "categoryName", "categoryId"));
        } else {
            check(query.getScene() != null, "请选择物料或采购场景");
            if (report == Report.HISTORY) check(query.getSourceId() != null, "查看历史须指定来源");
            if (report == Report.DETAIL) require(visible(RESOURCE, "grade"));
            if (report == Report.EXCEPTION) require(visible(RESOURCE, "exception"));
        }
        validateFilters(query, report);
        // 分别解析入口数据范围。无权分支传空，由 XML 明确拒绝。
        List<ResolvedDataScope> ranges = new ArrayList<>();
        boolean purchase = PURCHASE.name().equals(query.getScene());
        for (MaterialArchive type : MaterialArchive.values()) {
            ranges.add(distribution ? null : sourceScope(type, purchase));
        }
        ranges.add(distribution || !fields.canView(RESOURCE, "operatorName") ? null : resolver.employeeNameScope());
        if (!distribution) require(ranges.get(0) != null || ranges.get(1) != null);
        return ranges;
    }

    /** 核准本次范围 -> 若指定版本则复核本人和应用 -> 按原统计时间返回已授权行。 */
    private List<SrmSelectionVO> report(SrmSelectionQueryDTO query, Page<SrmSelectionVO> page) {
        // 先核验本次请求操作，避免通过选择版本推测无权数据。
        Report report = Report.valueOf(query.getReport());
        // 沿用底层来源范围，原版本不能扩大现有授权。
        var ranges = reportRanges(query, report);
        // 历史版本只能由本人从同一入口访问。
        var edition = query.getEditionId() == null ? null : readEdition(query, report);
        // 分布按档案身份授权，采购理由另验采购字段权。
        boolean distribution = report == Report.DISTRIBUTION || report == Report.PARTNERS;
        boolean purchase = PURCHASE.name().equals(query.getScene());
        // 查询使用原单授权分支，允许一种档案授权不自动授予另一种。
        var rows = super.baseMapper.report(page, query, ranges, identities(distribution));
        // 原始分布时间不随回看日期变化。
        var now = edition == null ? DateUtil.now() : edition.getCreateTime();
        // 无来源查看权的理由与确认不能经历史报表或导出补取。
        for (var row : rows) {
            if (distribution) row.setOccurTime(now);
            if (report == Report.RATIO) {
                row.setRatio(ratio(row.getMissedCount(), row.getTotalCount()));
                if (!fields.canView(RESOURCE, "qualityCount")) row.setImprovableCount(null);
            }
            if (!fields.canView("srmDirectory", "importance")) row.setImportance(null);
            if (!fields.canView("srmScore", "ruleId")) row.setRuleId(null);
            if (purchase) {
                String resource = Boolean.TRUE.equals(row.getAccessoryFlag()) ? "accessoryPurchase" : "fabricPurchase";
                if (!fields.canView(resource, "selectionReason")) row.setReason(null);
                if (!fields.canView(resource, "selectionConfirmed")) row.setConfirmed(null);
            }
        }
        log.info("选商 - 查询授权报表, report: {}", report);
        return rows;
    }

    /** 仅允许有来源查询、引用字段、分类与名称权限的档案范围 -> 无权不参与汇总。 */
    private ResolvedDataScope sourceScope(MaterialArchive archive, boolean purchase) {
        if (!allowed(archive.permission + "query") || !visible(archive.resource, "code", "name", "categoryId")) return null;
        if (!purchase) return fields.canView(archive.resource, "supplierName") ? resolver.resolve(archive.scope) : null;
        // 采购事件以原单的部门、创建人为范围，不借用物料员范围。
        OrderKind kind = archive.accessory() ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        if (!allowed(archive.accessory() ? "order:accessorypurchase:query" : "order:fabricpurchase:query")
                || !visible(kind.resource, "partyId", "lines", "orderNo")
                || !visible(kind.resource + "Line", "itemId", "itemCode", "itemName")) return null;
        return resolver.resolve(kind.scope);
    }

    /** 检查每个使用中的筛选条件 -> 表头必须适合当前分组 -> 按展示名称规范化。 */
    private void validateFilters(SrmSelectionQueryDTO q, Report report) {
        if (q.getSourceId() != null) require(visible(RESOURCE, "sourceId"));
        if (q.getLineId() != null) require(visible(RESOURCE, "lineId"));
        if (q.getArchiveId() != null) require(visible(RESOURCE, "archiveId"));
        if (q.getCategoryId() != null) require(visible(RESOURCE, "categoryId"));
        // 精确下钻不得绕过历史二级分类名查看权。
        if (q.getCategoryName() != null) require(visible(RESOURCE, "categoryName"));
        if (q.getGrade() != null) require(visible(RESOURCE, "grade"));
        if (q.getState() != null) require(visible(RESOURCE, "state"));
        if (q.getMainName() != null) require(visible(RESOURCE, "mainName"));
        if (q.getFirstName() != null) require(visible(RESOURCE, "firstName"));
        if (q.getDepartmentId() != null) require(visible(RESOURCE, "departmentName"));
        if (q.getImportance() != null) {
            check(report == Report.DISTRIBUTION || report == Report.PARTNERS, "仅当前分布支持重要性筛选");
            require(visible(RESOURCE, "importance") && fields.canView("srmDirectory", "importance"));
        }
        if (q.getStartDate() != null || q.getEndDate() != null) {
            require(visible(RESOURCE, "occurTime"));
            check(q.getStartDate() == null || q.getEndDate() == null || !q.getStartDate().isAfter(q.getEndDate()), "日期范围无效");
        }
        // 实时统计表没有物料、单号及单据列。
        if (q.getHeaderFilters() != null) {
            for (var filter : q.getHeaderFilters()) {
                String key = filter.getField();
                if (report == Report.DISTRIBUTION || report == Report.PARTNERS) {
                    check(!Set.of("itemCode", "itemName", "sourceNo").contains(key), "当前分布无此筛选列");
                }
                if ("grade".equals(key) && "未定级".equals(filter.getValue())) filter.setValue(UNRATED);
                if ("state".equals(key)) {
                    for (CooperationState state : CooperationState.values()) {
                        if (stateLabel(state).equals(filter.getValue())) filter.setValue(state.name());
                    }
                }
            }
        }
        if (q.getHeaderSort() != null) {
            String key = q.getHeaderSort().getField();
            if (report == Report.RATIO) {
                check(!"TOTAL".equals(q.getGroupBy()) && (Set.of("mainName", "firstName").contains(key)
                        || "CATEGORY".equals(q.getGroupBy()) && "categoryName".equals(key)), "只能按当前分组排序");
            }
            if (report == Report.DISTRIBUTION || report == Report.PARTNERS) {
                check(Set.of("mainName", "firstName", "categoryName", "grade").contains(key)
                        || report == Report.PARTNERS && Set.of("state", "archiveCode", "archiveName").contains(key),
                        "只能按当前显示的分布列排序");
            }
        }
    }

    /** 先按原始次数求商 -> 百分数最后舍入，零分母单独展示。 */
    static String ratio(int missed, int total) {
        if (total == 0) return "无可选记录";
        return BigDecimal.valueOf(missed).movePointRight(2).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + "%";
    }

    /** 状态枚举 -> 导出及表头使用中文名称。 */
    private static String stateLabel(CooperationState state) {
        return switch (state) {
            case OBSERVING -> "待考察";
            case SAMPLING -> "打样中";
            case TRIAL -> "试单中";
            case FORMAL -> "正式合作";
            case LIMITED -> "限制合作";
            case PAUSED -> "暂停合作";
            case ELIMINATED -> "已淘汰";
        };
    }

    /** 缺失动作或字段 -> 统一拒绝，禁止通过错误推测业务数据。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("选商 - 授权不足, resource: {}", RESOURCE);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /** 资格或版本不符 -> 只报告已授权的业务错误。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            log.error("选商 - 校验失败, reason: {}", message);
            throw new BusinessException(message);
        }
    }
}
