package com.diluxue.diplus.boot.module.business.srm.bid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.multipart.MultipartFile;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.pricing.domain.dto.MaterialPricingAddDTO;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import com.diluxue.diplus.boot.module.business.srm.bid.dao.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.dto.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.*;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.*;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum.*;

/**
 * 内部询价聚合。所有明细变更先按主单状态、版本及操作范围抢占本次写入。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SrmBidService implements PageRecords.ReferenceSource {
    /** 公司设计、角色以及个人字段目录的共同标识。 */
    private static final String RESOURCE = "srmBid";
    /** 只向内部经办人提示的提前小时数。 */
    private static final int HOURS = 6;
    /** 完整比较及转价需要查看的报价依据，防止由差额倒推受限价。 */
    private static final List<String> COSTS = List.of("quotes", "archiveId", "quantity", "unitName",
            "price", "moldFee", "allocated", "taxFee", "taxIncluded", "currencyId", "total");
    private final SrmBidDao bids;
    private final SrmBidLineDao lines;
    private final SrmBidAssignmentDao assignments;
    private final SrmBidQuoteDao quotes;
    private final SrmBidEventDao events;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final UserService users;
    private final SrmBidFiles files;
    private final BizNoUtil numbers;
    private final SampleDocumentDao samples;
    private final ProductItemDao products;
    private final PartnerArchiveDao partners;
    private final BasicCurrencyDao currencies;
    private final MaterialPricingService pricing;
    private final MaterialItemDao materials;
    private final CooperationDocumentDao cooperation;
    private final ProcessOutsourceDao processes;
    private final SrmRuleService rules;
    private final SrmSelectionService selection;

    /** 读取请求有效权限 -> 外部应用同样使用执行身份与应用的交集。 */
    static boolean allowed(String permission) {
        // 管理员和显式授权均只取本次请求身份。
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 非管理员按本次操作授权检查。
        var rights = RequestUtil.getUserPermission();
        return rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(permission);
    }

    /** 检查业务条件 -> 不满足时中断事务，不打印报价与附件。 */
    static void check(boolean ok, String reason) {
        if (!ok) {
            // 拒绝原因只使用业务固定提示。
            log.error("内部询价 - 校验拒绝, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 校验受控对象 -> 范围或操作无权统一拒绝。 */
    static void require(boolean ok) {
        if (!ok) {
            // 不向无权用户透露目标存在与否。
            log.error("内部询价 - 权限不足, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查询价、来源单据、人员和字段权限");
        }
    }

    /** 检查新增组与非空字段 -> 嵌套行及开放平台也必须同时满足查看和新增权。 */
    private void creation(Object input, String keys) {
        // 只接受代码中列出的新增字段。
        var values = new BeanWrapperImpl(input);
        for (String key : keys.split(" ")) {
            if (values.getPropertyValue(key) != null) {
                // 嵌套行未经过主表请求裁剪，不能仅依赖提交层。
                require(fields.canView(RESOURCE, key));
                fields.requireEdit(RESOURCE + "Create", key);
            }
        }
    }

    /** 核对单据范围 -> 仅审批操作和只读页面额外包含本人已分配的待审批任务。 */
    private void restrict(LambdaQueryWrapper<SrmBidEntity> query) {
        // 业务范围之外的待办入口必须同时具有审批操作权。
        if (!allowed("srm:bid:approve")) {
            scopes.query(query, DataScopeTypeEnum.SRM_BID, SrmBidEntity::getDepartmentId);
            return;
        }
        // 将本人待审任务与普通范围合并为一个括号，保留外层业务条件。
        var scope = resolver.resolve(DataScopeTypeEnum.SRM_BID);
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return;
        query.and(group -> {
            // 仅未完成的审批人可以追加访问。
            group.apply("status='OPEN' AND id IN (SELECT bid_id FROM partner_srm_bid_line WHERE pending_id IS NOT NULL AND approver_id={0})",
                    RequestUtil.getRequestUserId());
            switch (scope.kind()) {
                case SELF -> group.or().eq(SrmBidEntity::getCreateBy, scope.userId());
                case DEPARTMENTS -> group.or().in(SrmBidEntity::getDepartmentId, scope.departmentIds());
                case SELF_OR_DEPARTMENTS -> group.or().in(SrmBidEntity::getDepartmentId, scope.departmentIds())
                        .or().eq(SrmBidEntity::getCreateBy, scope.userId());
                default -> { /* 无普通范围时只保留指派条件。 */ }
            }
        });
    }

    /** 读取样品订单主键 -> 严格限定来源操作、字段、记录类型及部门。 */
    private Map<Long, SampleDocument> sampleRows(Collection<Long> ids) {
        // 无查看权时不读源数据，避免编号泄露。
        if (ids.isEmpty() || !allowed("sample:order:query") || !fields.canView("sampleOrder", "number")
                || !fields.canView(RESOURCE, "sampleId")) return Map.of();
        // 普通样单授权禁止从客户报价入口带入。
        var query = Wrappers.lambdaQuery(SampleDocument.class).select(SampleDocument::getId,
                SampleDocument::getNumber, SampleDocument::getStyleId, SampleDocument::getStatus).eq(SampleDocument::getKind, SampleKind.order.name())
                .in(SampleDocument::getId, ids);
        return samples.selectList(scopes.query(query, SampleKind.order.scope, SampleDocument::getDepartmentId))
                .stream().collect(Collectors.toMap(SampleDocument::getId, Function.identity()));
    }

    /** 样单引用 -> 有权限才读取对应款号编码、名称。 */
    private Map<Long, ProductItemEntity> styles(Collection<SampleDocument> source) {
        if (source.isEmpty() || !allowed("product:item:query") || !fields.canView("sampleOrder", "styleId")
                || !fields.canView("productItem", "code") || !fields.canView("productItem", "name")) return Map.of();
        // 来源主键均来自本批已授权样单。
        var query = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId,
                ProductItemEntity::getCode, ProductItemEntity::getName)
                .in(ProductItemEntity::getId, source.stream().map(SampleDocument::getStyleId).toList());
        return products.selectList(scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(ProductItemEntity::getId, Function.identity()));
    }

    /** 批量查供方身份 -> 分别核对工厂和供应商名称权限。 */
    private Map<Long, PartnerArchiveEntity> suppliers(Collection<Long> ids) {
        if (ids.isEmpty() || !fields.canView(RESOURCE, "archiveId")) return Map.of();
        // 两类共用主档但独立授权。
        var result = new HashMap<Long, PartnerArchiveEntity>();
        for (var row : partners.selectList(Wrappers.lambdaQuery(PartnerArchiveEntity.class)
                .select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType, PartnerArchiveEntity::getName)
                .in(PartnerArchiveEntity::getId, ids))) {
            // 对未知身份不作兜底。
            var type = PartnerArchiveEnum.fromValue(row.getArchiveType());
            if (type != null && allowed(type.getQueryPermission()) && fields.canView(type.getFieldResourceCode(), "name"))
                result.put(row.getId(), row);
        }
        return result;
    }


    /** 查询实际上传人和归属供内部校验，返回前统一裁剪元数据。 */
    private Map<Long, FileVO> attachments(List<Long> ids) {
        return ids.isEmpty() ? Map.of() : files.load(ids);
    }

    /** 全单动态筛选 -> 排除仅代录人、单边供方权限及报价金额受限的调用者。 */
    public static boolean canFilterQuotes(FieldAccess fields) {
        // 查询命中本身能暴露其他供方，不能借用个人代录范围。
        return allowed("srm:bid:query") && allowed("srm:bid:compare") && allowed("basic:currency:query")
                && fields.canView("basicCurrency", "name") && fields.canView(RESOURCE, "lines")
                && fields.canView(RESOURCE, "assignments") && fields.canView(RESOURCE, "lineId")
                && fields.canView(RESOURCE, "assignmentId") && COSTS.stream().allMatch(k -> fields.canView(RESOURCE, k))
                && Arrays.stream(PartnerArchiveEnum.values()).allMatch(t -> allowed(t.getQueryPermission())
                && fields.canView(t.getFieldResourceCode(), "name"));
    }

    /** 仅当币种和成本均获授权 -> 开放跨供方比较，否则仅代录人查看自有报价。 */
    private boolean comparable() {
        // 总价、差额不能绕过原始费用查看权限。
        return allowed("srm:bid:compare") && currencyAccess() && COSTS.stream().allMatch(key -> fields.canView(RESOURCE, key));
    }

    /** 币种来源权限 -> 判断能否查看币种信息。 */
    private boolean currencyAccess() {
        return allowed("basic:currency:query") && fields.canView("basicCurrency", "name")
                && fields.canView(RESOURCE, "currencyId");
    }

    /** 仅本人创建或本人分配的行 -> 获取截止前六小时仍需报价的需求。 */
    private String urgentCondition() {
        // 分配记录中的经办人也可收到内部列表提醒。
        return "status='OPEN' AND id IN (SELECT l.bid_id FROM partner_srm_bid_line l WHERE l.status IN ('OPEN','WAITING','QUOTED')"
                + " AND l.deadline>{0} AND l.deadline<={1} AND (l.create_by={2} OR EXISTS (SELECT 1 FROM partner_srm_bid_assignment a"
                + " WHERE a.line_id=l.id AND a.round_no=l.round_no AND a.withdrawn=0 AND a.create_by={2})))";
    }

    /**
     * 声明询价主单的动态字段来源。
     * 执行流程：绑定询价模块 -> 返回不可变集合，需求行及报价行不独立注册。
     * @return 仅含询价主单的来源集合
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 与主单 design.save 的资源一致，禁止使用明细行主键代替。
        return Set.of(PageModule.srmBid);
    }

    /**
     * 批量核验询价主单扩展值的可读范围。
     * 执行流程：校验来源与查询权，缺权拒绝 -> 无候选直接返回，否则限定主单键 ->
     * 按列表及详情的记录范围和本人待审授权过滤 -> 只返回可见主键。
     * @param module 当前引用的来源模块
     * @param ids 已校验并去重的本地询价主单键
     * @return 有权读取的本地主单键
     * @throws BusinessException 模块不符或缺少询价查询权
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 从当前应用与执行人共同生效的权限中检查查询点，审批权不能替代查询权。
        require(module == PageModule.srmBid && allowed("srm:bid:query"));
        // 空选择只核验权限，绝不展开全表。
        if (ids.isEmpty()) return List.of();
        // 只投影主单键，避免查询行明细和敏感报价。
        var query = Wrappers.lambdaQuery(SrmBidEntity.class).select(SrmBidEntity::getId)
                .in(SrmBidEntity::getId, ids).orderByDesc(SrmBidEntity::getId);
        // 仅当有审批权时额外包含待本人审批的未关闭单据，且仍须命中候选键。
        restrict(query);
        // 复用本域主单 DAO，一次查询全部候选，日志不带单号和经办人。
        var available = bids.selectList(query);
        log.info("内部询价 - 核验引用范围, count: {}", available.size());
        // 无权或不存在的主单不提供动态值。
        return available.stream().map(SrmBidEntity::getId).toList();
    }

    /** 校验筛选来源 -> 按授权范围数据库分页 -> 补齐本页主单信息。 */
    @Transactional(readOnly = true)
    public PageResult<SrmBidVO> queryPage(SrmBidQueryDTO input) {
        // 任何跨域筛选必须先复查关联字段权。
        if (StringUtils.isNotBlank(input.getStatus())) require(fields.canView(RESOURCE, "status"));
        var query = Wrappers.lambdaQuery(SrmBidEntity.class)
                .eq(StringUtils.isNotBlank(input.getStatus()), SrmBidEntity::getStatus, input.getStatus());
        if (StringUtils.isNotBlank(input.getKeyword())) {
            // 单号和组别模糊匹配。
            boolean number = fields.canView(RESOURCE, "bidNo");
            boolean team = fields.canView(RESOURCE, "teamName");
            require(number || team);
            query.and(g -> g.like(number, SrmBidEntity::getBidNo, input.getKeyword())
                    .or(number && team).like(team, SrmBidEntity::getTeamName, input.getKeyword()));
        }
        if (input.getArchiveId() != null) {
            require(comparable() && suppliers(Set.of(input.getArchiveId())).containsKey(input.getArchiveId()));
            query.apply("id IN (SELECT bid_id FROM partner_srm_bid_quote WHERE archive_id={0})", input.getArchiveId());
        }
        if (Boolean.TRUE.equals(input.getUrgent())) {
            // 使用同一业务时点确定六小时区间。
            var now = DateUtil.now();
            // 筛选计数同样能推断到期状态，不能仅检查截止日期。
            require(fields.canView(RESOURCE, "urgent") && fields.canView(RESOURCE, "deadline"));
            // 公司关闭提醒后，旧筛选应提示刷新，不能误报为用户权限不足。
            check(rules.enabled(SrmSwitchEnum.BID_REMINDER.name()), "公司尚未开启询价提醒，请清除到期筛选后查询");
            query.apply(urgentCondition(), now, now.plusHours(HOURS), RequestUtil.getRequestUserId());
        }
        // 设计筛选与范围都在分页及计数之前处理。
        Map<String, SFunction<SrmBidEntity, ?>> columns = Map.of(
                "bidNo", SrmBidEntity::getBidNo, "teamName", SrmBidEntity::getTeamName,
                "processNo", SrmBidEntity::getProcessNo, "description", SrmBidEntity::getDescription,
                "needSample", SrmBidEntity::getNeedSample, "sampleDate", SrmBidEntity::getSampleDate,
                "deadline", SrmBidEntity::getDeadline, "status", SrmBidEntity::getStatus, "createTime", SrmBidEntity::getCreateTime);
        PageUtil.applyHeaders(input, query, columns);
        design.restrict(query, RESOURCE, input.getExtensionFilter()).orderByDesc(SrmBidEntity::getId);
        restrict(query);
        Page<SrmBidEntity> page = bids.selectPage(PageUtil.convert2PageQuery(input), query);
        return PageUtil.convert2PageResult(page, headers(page.getRecords()));
    }

    /** 经办人与样单来源批量读取 -> 数据权限缺失时同时移除关联键。 */
    private List<SrmBidVO> headers(List<SrmBidEntity> rows) {
        if (rows.isEmpty()) return List.of();
        // 样单和款号分层授权。
        var source = sampleRows(rows.stream().map(SrmBidEntity::getSampleId).toList());
        var styles = styles(source.values());
        var names = allowed("system:user:query") ? users.visibleNames(rows.stream()
                .flatMap(row -> Stream.of(row.getDesignerId(), row.getCreateBy())).toList()) : Map.<Long,String>of();
        // 提醒仅在开关启用时匹配。
        var now = DateUtil.now();
        boolean canReadReminder = fields.canView(RESOURCE, "urgent") && fields.canView(RESOURCE, "deadline")
                && rules.enabled(SrmSwitchEnum.BID_REMINDER.name());
        // 仅在当前页、当前经办人、提醒与日期均可见时判断六小时到期。
        var urgent = canReadReminder
                ? bids.selectList(Wrappers.lambdaQuery(SrmBidEntity.class).select(SrmBidEntity::getId)
                .in(SrmBidEntity::getId, rows.stream().map(SrmBidEntity::getId).toList())
                .apply(urgentCondition(), now, now.plusHours(HOURS), RequestUtil.getRequestUserId()))
                .stream().map(SrmBidEntity::getId).collect(Collectors.toSet()) : Set.<Long>of();
        // 转为独立输出对象，不修改持久化值。
        boolean automatic = fields.canView(RESOURCE, "autoDraft") && allowed("srm:bid:transfer")
                && rules.enabled(SrmSwitchEnum.BID_DRAFT.name());
        var result = new ArrayList<SrmBidVO>();
        for (var row : rows) {
            var view = BeanUtil.copy(row, SrmBidVO.class);
            var sample = source.get(row.getSampleId());
            if (sample == null) view.setSampleId(null);
            else {
                view.setSampleNo(sample.getNumber());
                var style = styles.get(sample.getStyleId());
                if (style != null) {
                    view.setStyleCode(style.getCode());
                    view.setStyleName(style.getName());
                }
            }
            view.setDesignerName(names.get(row.getDesignerId()));
            if (view.getDesignerName() == null) view.setDesignerId(null);
            view.setCreateByName(names.get(row.getCreateBy()));
            if (view.getCreateByName() == null) view.setCreateBy(null);
            // 未授权或未开通时不把无法判断的到期状态返回为正常。
            view.setUrgent(canReadReminder ? urgent.contains(row.getId()) : null);
            view.setAutoDraft(automatic);
            result.add(view);
        }
        // 主单动态字段只按授权主键批量装载。
        design.fill(RESOURCE, result);
        return result;
    }

    /** 根据供方、版本与撤回标记选取最新有效报价 -> 原始各轮仅作历史保留。 */
    static void latest(List<SrmBidQuoteVO> rows, Set<Long> withdrawn) {
        // 每个需求行独立传入；重报尚无新报价时原供方版本仍然有效。
        var effective = new HashSet<Long>();
        rows.stream().sorted(Comparator.comparing(SrmBidQuoteVO::getRoundNo).reversed()).forEach(q ->
                q.setCurrent(!withdrawn.contains(q.getAssignmentId()) && effective.add(q.getArchiveId())));
    }

    /** 同规格需求 -> 数量单位必须对应需求 -> 对照第一份满足需求的币税口径 -> 仅同组比较。 */
    static void compare(SrmBidLineVO line, List<SrmBidQuoteVO> prices) {
        // 不能将不同币种、拆分报价作为同一最低价。
        var same = new ArrayList<SrmBidQuoteVO>();
        for (var quote : prices) {
            if (!Boolean.TRUE.equals(quote.getCurrent())) continue;
            // 首个按需求足量报价的口径作为比较基准，其余差异逐项展示。
            var diff = new ArrayList<String>();
            // 保留历史总价原值，旧版含附加费用的报价不能与分列费用的新报价混排直达。
            if (INTERNAL.equalsValue(quote.getSource()) && ((!quote.getTaxIncluded() && quote.getTaxFee().signum() > 0)
                    || (quote.getAllocated() && quote.getMoldFee().signum() > 0))) diff.add("历史费用口径");
            if (!line.getUnitName().equals(quote.getUnitName())) diff.add("单位");
            if (line.getQuantity().compareTo(quote.getQuantity()) != 0) diff.add("数量");
            if (!same.isEmpty()) {
                var first = same.getFirst();
                if (!first.getCurrencyId().equals(quote.getCurrencyId())) diff.add("币种");
                if (!first.getTaxIncluded().equals(quote.getTaxIncluded())) diff.add("含税口径");
            }
            if (diff.isEmpty()) {
                same.add(quote);
            } else quote.setDifference(String.join("、", diff) + "不同");
        }
        // 没有足量同单位报价时不展示最低价。
        if (same.isEmpty()) return;
        // 泛微 06 先比较两位小数总价，再比较两位小数开模费；均相同按报价主键稳定选一条。
        var low = Collections.min(same, Comparator.comparing((SrmBidQuoteVO q) -> q.getTotal().setScale(2, RoundingMode.HALF_UP))
                .thenComparing(q -> q.getMoldFee().setScale(2, RoundingMode.HALF_UP)).thenComparing(SrmBidQuoteVO::getId));
        line.setLowestQuoteId(low.getId());
        // 差额与排名采用同一精度，保留数据库原始报价和历史总价。
        same.forEach(row -> row.setDelta(row.getTotal().setScale(2, RoundingMode.HALF_UP)
                .subtract(low.getTotal().setScale(2, RoundingMode.HALF_UP))));
    }

    /** 已授报价和分配 -> 筛选代录人 -> 同一批次补充来源名称、文件与有效版本。 */
    private List<SrmBidQuoteVO> quoteViews(Long id, List<SrmBidAssignmentEntity> assigned, Map<Long, PartnerArchiveEntity> names) {
        // 无报价组权限不读取任何报价。
        if (!fields.canView(RESOURCE, "quotes")) return List.of();
        var full = comparable();
        var rows = quotes.selectList(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                        .eq(SrmBidQuoteEntity::getBidId, id)
                        .eq(!full, SrmBidQuoteEntity::getCreateBy, RequestUtil.getRequestUserId())
                        .orderByAsc(SrmBidQuoteEntity::getId))
                .stream().filter(q -> names.containsKey(q.getArchiveId()))
                .map(row -> BeanUtil.copy(row, SrmBidQuoteVO.class)).toList();
        if (rows.isEmpty()) return rows;
        // 先限定可见报价，再加载本批币种和凭证。
        var currencyNames = currencyAccess() ? currencies.selectList(Wrappers.lambdaQuery(BasicCurrencyEntity.class)
                .select(BasicCurrencyEntity::getId, BasicCurrencyEntity::getName)
                .in(BasicCurrencyEntity::getId, rows.stream().map(SrmBidQuoteVO::getCurrencyId).toList()))
                .stream().collect(Collectors.toMap(BasicCurrencyEntity::getId, BasicCurrencyEntity::getName)) : Map.<Long,String>of();
        var proofs = fields.canView(RESOURCE, "proofId")
                ? attachments(rows.stream().map(SrmBidQuoteVO::getProofId).filter(Objects::nonNull).distinct().toList()) : Map.<Long,FileVO>of();
        var grades = allowed("srm:relation:query") && directoryAccess()
                ? bids.grades(id).stream().collect(Collectors.toMap(SrmBidQuoteVO::getId, Function.identity())) : Map.<Long,SrmBidQuoteVO>of();
        // 以单个需求行为边界，排除撤回版本。
        var removed = assigned.stream().filter(SrmBidAssignmentEntity::getWithdrawn)
                .map(SrmBidAssignmentEntity::getId).collect(Collectors.toSet());
        rows.stream().collect(Collectors.groupingBy(SrmBidQuoteVO::getLineId)).values().forEach(group -> latest(group, removed));
        // 只在完整比价和转价双方授权内检查供应商来源，整单复用一次权限判断。
        boolean pricingSource = full && pricingSourceAccess();
        for (var row : rows) {
            row.setArchiveName(names.get(row.getArchiveId()).getName());
            // 在审提案与原中标可能属于不同单位，按当前报价分别标记，不能从外协权限反推。
            if (pricingSource && Boolean.TRUE.equals(row.getCurrent())
                    && PartnerArchiveEnum.SUPPLIER.equalsValue(names.get(row.getArchiveId()).getArchiveType())) {
                row.setCanTransferPricing(true);
            }
            row.setCurrencyName(currencyNames.get(row.getCurrencyId()));
            if (row.getCurrencyName() == null) row.setCurrencyId(null);
            if (row.getProofId() != null) row.setProof(SrmBidFiles.preview(proofs.get(row.getProofId()), true,
                    String.valueOf(row.getAssignmentId()), row.getId()));
            if (row.getProof() == null) row.setProofId(null);
            // 受限代录人不可由有效标记、合计反推别人的报价或本行隐藏的成本。
            if (!full) row.setCurrent(null);
            if (COSTS.stream().anyMatch(key -> !fields.canView(RESOURCE, key))) row.setTotal(null);
            var grade = grades.get(row.getId());
            if (grade != null && allowed("srm:score:query") && fields.canView("srmRelation", "effectiveGrade")
                    && fields.canView("srmScore", "effectiveGrade")) row.setGrade(grade.getGrade());
            if (grade != null && allowed("srm:evidence:query") && fields.canView("srmRelation", "archiveId")
                    && fields.canView("srmRelation", "categoryId")) row.setRelationId(grade.getRelationId());
            if (grade != null && fields.canView("srmRelation", "cooperationState")) row.setState(grade.getState());
        }
        // 明细动态列以不可重用的报价主键绑定。
        design.fillRows(RESOURCE, id, "quotes", rows, SrmBidQuoteVO::getId);
        return rows;
    }

    /** 规范供货分类按路径授权 -> 隐藏整个路径时不可通过关联键回推。 */
    private boolean directoryAccess() {
        return fields.canView(RESOURCE, "categoryId") && allowed("srm:directory:query")
                && Stream.of("mainName", "firstName", "name").allMatch(k -> fields.canView("srmDirectory", k));
    }

    /** 读取受控需求及明细 -> 回显授权工艺、报价、审批 -> 不返回跨供方机密。 */
    @Transactional(readOnly = true)
    public SrmBidVO queryDetail(Long id) {
        // 对主单施加同列表的记录范围。
        var query = Wrappers.lambdaQuery(SrmBidEntity.class).eq(SrmBidEntity::getId, id);
        restrict(query);
        var head = bids.selectOne(query);
        require(head != null);
        var view = headers(List.of(head)).getFirst();
        if (!fields.canView(RESOURCE, "lines")) return view;
        // 头明细同一范围，关联名称批量回填。
        var items = lines.selectList(Wrappers.lambdaQuery(SrmBidLineEntity.class)
                .eq(SrmBidLineEntity::getBidId, id).orderByAsc(SrmBidLineEntity::getId))
                .stream().map(row -> {
                    // 需求行状态在字段目录中独立于主单状态。
                    var item = BeanUtil.copy(row, SrmBidLineVO.class);
                    item.setLineStatus(row.getStatus());
                    return item;
                }).toList();
        var category = directoryAccess() && !items.isEmpty() ? bids.categories(items.stream()
                .map(SrmBidLineVO::getCategoryId).toList(), false).stream()
                .collect(Collectors.toMap(SrmBidLineVO::getCategoryId, SrmBidLineVO::getCategoryName)) : Map.<Long,String>of();
        var pictures = fields.canView(RESOURCE, "artworkId") ? attachments(items.stream()
                .map(SrmBidLineVO::getArtworkId).filter(Objects::nonNull).distinct().toList()) : Map.<Long,FileVO>of();
        var assigned = assignments.selectList(Wrappers.lambdaQuery(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getBidId, id).orderByAsc(SrmBidAssignmentEntity::getId));
        var names = suppliers(assigned.stream().map(SrmBidAssignmentEntity::getArchiveId).distinct().toList());
        var allocation = assigned.stream().filter(a -> names.containsKey(a.getArchiveId()))
                .map(a -> BeanUtil.copy(a, SrmBidAssignmentVO.class)).toList();
        var prices = quoteViews(id, assigned, names);
        // 只要一个供方不可见，就不展示不完整的价格排名。
        var compare = comparable() && assigned.size() == allocation.size();
        // 已转出主键按目标入口的记录范围再次收敛。
        var priceIds = items.stream().map(SrmBidLineVO::getPricingId).filter(Objects::nonNull).distinct().toList();
        var visiblePrices = !priceIds.isEmpty() && allowed("material:pricing:query") && fields.canView("materialPricing", "materialId")
                ? pricing.extensionIds(priceIds) : List.<Long>of();
        var processIds = items.stream().map(SrmBidLineVO::getCooperationId).filter(Objects::nonNull).distinct().toList();
        var visibleProcesses = processIds.isEmpty() || !allowed(CooperationKind.process.permission + "query")
                ? Set.<Long>of() : cooperation.selectList(scopes.query(Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId).eq(CooperationDocument::getKind, CooperationKind.process.name())
                .in(CooperationDocument::getId, processIds), CooperationKind.process.scope, CooperationDocument::getDepartmentId))
                .stream().map(CooperationDocument::getId).collect(Collectors.toSet());
        for (var item : items) {
            // 在裁剪分类之前验证图稿原始归属，仍只投影授权字段。
            if (item.getArtworkId() != null) item.setArtwork(SrmBidFiles.preview(pictures.get(item.getArtworkId()), false,
                    head.getSampleId() + "-" + item.getCategoryId(), item.getId()));
            item.setCategoryName(category.get(item.getCategoryId()));
            if (item.getCategoryName() == null) item.setCategoryId(null);
            if (item.getArtwork() == null) item.setArtworkId(null);
            // 已转出后仍须按目标授权保护单据主键。
            if (item.getPricingId() != null && !visiblePrices.contains(item.getPricingId())) item.setPricingId(null);
            if (item.getCooperationId() != null && !visibleProcesses.contains(item.getCooperationId())) item.setCooperationId(null);
            if (!compare) item.setAwardId(null);
            else {
                var group = prices.stream().filter(p -> p.getLineId().equals(item.getId())).toList();
                if (group.stream().allMatch(p -> p.getCurrencyId() != null)) compare(item, group);
                // 复用已授权报价及本批供方投影，仅给可执行的中标行提供关联提示。
                if (OPEN.equalsValue(head.getStatus()) && AWARDED.equalsValue(item.getLineStatus()) && item.getAwardId() != null) {
                    group.stream().filter(q -> item.getAwardId().equals(q.getId())).findFirst()
                            .ifPresent(q -> markCooperation(item, names.get(q.getArchiveId())));
                }
            }
        }
        // 事件只读取同一主单；无比价权时隐藏定标申请及其审批意见。
        var history = events.selectList(Wrappers.lambdaQuery(SrmBidEventEntity.class)
                        .eq(SrmBidEventEntity::getBidId, id).orderByAsc(SrmBidEventEntity::getId)).stream()
                .filter(e -> compare || e.getQuoteId() == null && e.getOldQuoteId() == null)
                .map(e -> BeanUtil.copy(e, SrmBidEventVO.class)).toList();
        var people = new HashSet<Long>();
        history.forEach(e -> Collections.addAll(people, e.getCreateBy(), e.getApproverId(), e.getApplicantId()));
        allocation.forEach(a -> people.add(a.getCreateBy()));
        prices.forEach(q -> people.add(q.getCreateBy()));
        items.forEach(item -> Collections.addAll(people, item.getCreateBy(), item.getApproverId()));
        people.remove(null);
        var actors = allowed("system:user:query") ? users.visibleNames(people) : Map.<Long,String>of();
        // 任何一个时间点的人员信息都应按当前人员范围裁剪。
        for (var item : items) {
            item.setCreateByName(actors.get(item.getCreateBy()));
            if (item.getCreateByName() == null) item.setCreateBy(null);
            if (item.getApproverId() != null && !actors.containsKey(item.getApproverId())) item.setApproverId(null);
        }
        var pending = items.stream().map(SrmBidLineVO::getPendingId).filter(Objects::nonNull).collect(Collectors.toSet());
        for (var event : history) {
            // 仅显示当前未结任务；开发演练授权撤销后同步隐藏自审入口。
            event.setCanApprove(OPEN.equalsValue(head.getStatus()) && pending.contains(event.getId())
                    && allowed("srm:bid:approve") && canDecide(event.getApplicantId(), event.getApproverId()));
            event.setCreateByName(actors.get(event.getCreateBy()));
            if (event.getCreateByName() == null) event.setCreateBy(null);
            if (event.getApplicantId() != null) event.setApplicantName(actors.get(event.getApplicantId()));
            if (event.getApproverId() != null) event.setApproverName(actors.get(event.getApproverId()));
            if (event.getApplicantName() == null) event.setApplicantId(null);
            if (event.getApproverName() == null) event.setApproverId(null);
            if (event.getPricingId() != null && !visiblePrices.contains(event.getPricingId())) event.setPricingId(null);
            if (event.getCooperationId() != null && !visibleProcesses.contains(event.getCooperationId())) event.setCooperationId(null);
            if (APPROVE.equalsValue(event.getAction()) || REJECT.equalsValue(event.getAction()))
                event.setApproved(APPROVE.equalsValue(event.getAction()));
        }
        // 姓名仅来自人员可见集合。
        allocation.forEach(a -> {
            a.setArchiveName(names.get(a.getArchiveId()).getName());
            a.setCreateByName(actors.get(a.getCreateBy()));
            if (a.getCreateByName() == null) a.setCreateBy(null);
        });
        prices.forEach(q -> {
            q.setCreateByName(actors.get(q.getCreateBy()));
            if (q.getCreateByName() == null) q.setCreateBy(null);
        });
        design.fillRows(RESOURCE, id, "lines", items, SrmBidLineVO::getId);
        view.setLines(items);
        view.setAssignments(allocation);
        view.setQuotes(prices);
        view.setEvents(history);
        return view;
    }

    /** 开关和当前会话复查 -> 不允许失效会话沿用先前加载的操作权。 */
    private void begin() {
        check(rules.enabled(SrmSwitchEnum.BID.name()), "公司尚未启用内部询价");
        RequestUtil.verifyCurrentSession();
    }

    /** 建单前核对各工艺必填项 -> 拦截其他工艺的混入值。 */
    static void validateLine(SrmBidLineAddDTO input) {
        // 三组工艺互斥，不允许同一行隐式变更工艺。
        boolean embroidery = input.getPart() != null || input.getStitches() != null || input.getArtworkId() != null;
        boolean metal = input.getSpec() != null || input.getMaterial() != null || input.getMold() != null;
        boolean trim = input.getWidth() != null || input.getTechnique() != null;
        if (EMBROIDERY.equalsValue(input.getKind())) {
            check(!metal && !trim && StringUtils.isNotBlank(input.getPart()) && input.getStitches() != null
                    && input.getArtworkId() != null, "绣花行须填写部位、针数及图稿，不能混入其他工艺");
        } else if (METAL.equalsValue(input.getKind())) {
            check(!embroidery && !trim && StringUtils.isNoneBlank(input.getSpec(), input.getMaterial(), input.getMold()),
                    "金属件行须填写规格、材质及模具，不能混入其他工艺");
        } else {
            check(TRIM.equalsValue(input.getKind()) && !metal && !embroidery && input.getWidth() != null
                    && StringUtils.isNotBlank(input.getTechnique()), "压条行须填写宽度、单位和工艺，不能混入其他工艺");
        }
    }

    /** 图稿上传和建单复用同一份部门与普通记录范围。 */
    private Long creationDepartment() {
        // 申请部门只取当前身份。被指派的审批任务不能扩大建单范围。
        var department = RequestUtil.getRequestUser().getDepartmentId();
        // 查询来源和发号前核对询价自身的写入范围，拒绝无范围及仓库授权。
        var scope = resolver.resolve(DataScopeTypeEnum.SRM_BID);
        require(department != null && department > 0 && switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || scope.departmentId().equals(department);
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        });
        return department;
    }

    /** 样单和款号权限独立 -> 样单未审核不能发出或上传图稿。 */
    private Long approvedSample(Long sampleId) {
        var source = sampleRows(Set.of(sampleId));
        require(fields.canView("sampleOrder", "status") && source.containsKey(sampleId)
                && !styles(source.values()).isEmpty());
        check("APPROVED".equals(source.get(sampleId).getStatus()), "请选已审核的样品订单");
        return source.get(sampleId).getStyleId();
    }

    /** 复核操作、上传和原字段权限 -> 开放平台还须持有对应写入路由。 */
    private void writableFile(boolean proof) {
        require(allowed("srm:bid:query") && allowed("support:file:upload")
                && allowed(proof ? "srm:bid:quote" : "srm:bid:add"));
        RequestUtil.requireOpenRoute(proof ? "POST /openapi/srm/bid/quote" : "POST /openapi/srm/bid");
        var keys = proof ? List.of("quotes", "proofId") : List.of("sampleId", "lines", "kind", "categoryId", "artworkId");
        for (var key : keys) {
            require(fields.canView(RESOURCE, key));
            fields.requireEdit(RESOURCE + "Create", key);
        }
    }

    /** 样单、款号及分类可见 -> 仅签发本来源可用的一次性图稿。 */
    public FileVO uploadArtwork(Long sampleId, Long categoryId, MultipartFile file) {
        begin();
        writableFile(false);
        creationDepartment();
        approvedSample(sampleId);
        require(directoryAccess() && bids.categories(Set.of(categoryId), false).size() == 1);
        return files.upload(file, false, sampleId + "-" + categoryId);
    }

    /** 普通业务范围内的开放询价 -> 当前有效分配 -> 报价凭证，不修改单据版本。 */
    public FileVO uploadProof(Long id, Long assignmentId, MultipartFile file) {
        begin();
        writableFile(true);
        require(currencyAccess() && Stream.of("status", "lines", "lineStatus", "kind", "assignments", "assignmentId", "lineId")
                .allMatch(key -> fields.canView(RESOURCE, key)));
        // 不允许使用指派审批扩大的只读范围上传。
        var query = Wrappers.lambdaQuery(SrmBidEntity.class).eq(SrmBidEntity::getId, id).eq(SrmBidEntity::getStatus, OPEN.name());
        require(bids.exists(scopes.query(query, DataScopeTypeEnum.SRM_BID, SrmBidEntity::getDepartmentId)));
        var assigned = assignment(id, assignmentId);
        quoteLine(id, assigned);
        return files.upload(file, true, String.valueOf(assigned.getId()));
    }

    /** 应用和执行人相符 -> 确认用途授权 -> 回收未使用文件，包括已过期分配留下的临时附件。 */
    @Transactional(rollbackFor = Exception.class)
    public void removeFile(Long fileId) {
        var file = files.temporary(fileId);
        writableFile(SrmBidFiles.matches(file, true, null, true));
        files.remove(file);
    }

    /** 复用原单的范围、比价和字段裁剪 -> 只返回已授权的本行文件流。 */
    public void downloadFile(Long id, Long fileId, HttpServletResponse response) throws IOException {
        RequestUtil.requireOpenRoute("GET /openapi/srm/bid/{id}");
        require(allowed("srm:bid:query") && fields.canView(RESOURCE, "lines"));
        // 无比价权者只会在原单中看到本人代录的报价。
        var view = queryDetail(id);
        if (view.getLines() != null) {
            for (var row : view.getLines()) {
                if (fileId.equals(row.getArtworkId()) && row.getArtwork() != null) {
                    files.download(fileId, row.getId(), false, response);
                    return;
                }
            }
        }
        if (view.getQuotes() != null) {
            for (var row : view.getQuotes()) {
                if (fileId.equals(row.getProofId()) && row.getProof() != null) {
                    files.download(fileId, row.getId(), true, response);
                    return;
                }
            }
        }
        require(false);
    }

    /** 检查来源和模板 -> 发号 -> 主表、工艺明细及公司字段同步保存。 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(SrmBidAddDTO input) {
        begin();
        var department = creationDepartment();
        creation(input, "sampleId designerId teamName processNo description needSample sampleDate deadline lines");
        require(directoryAccess() && allowed("system:user:query") && users.visibleNames(Set.of(input.getDesignerId()))
                .containsKey(input.getDesignerId()));
        // 只在实际提交事务内锁定样单和所指款号，上传图稿时不持有数据库行锁。
        var styleId = approvedSample(input.getSampleId());
        require(styleId != null && input.getSampleId().equals(bids.lockApprovedSample(input.getSampleId(), styleId,
                resolver.resolve(SampleKind.order.scope), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))));
        check(input.getNeedSample() == (input.getSampleDate() != null), "需样日与是否需样不一致");
        // 所有提报分类必须存在且启用。
        var categories = input.getLines().stream().map(SrmBidLineAddDTO::getCategoryId).collect(Collectors.toSet());
        check(bids.categories(categories, true).size() == categories.size(), "请重新选择有效供货分类");
        for (var row : input.getLines()) {
            creation(row, "kind categoryId quantity unitName part stitches artworkId spec material mold width technique");
            validateLine(row);
        }
        // 收集上传文件后批量核验授权。
        var artwork = input.getLines().stream().map(SrmBidLineAddDTO::getArtworkId).filter(Objects::nonNull).distinct().toList();
        if (!artwork.isEmpty()) RequestUtil.requireOpenRoute("POST /openapi/srm/bid/artworks");
        var pictures = attachments(artwork);
        for (var row : input.getLines()) {
            if (row.getArtworkId() != null) SrmBidFiles.validate(pictures.get(row.getArtworkId()), false,
                    input.getSampleId() + "-" + row.getCategoryId());
        }
        var head = BeanUtil.copy(input, SrmBidEntity.class);
        head.setDepartmentId(department);
        head.setStatus(OPEN.name());
        head.setVersion(0);
        head.setBidNo(numbers.generateOrderNo(BizOrderTypeEnum.SRM_BID));
        design.validateRequired(RESOURCE, head, null);
        RequestUtil.verifyCurrentSession();
        check(input.getDeadline().isAfter(DateUtil.now()), "截止时间须晚于发出时间");
        check(bids.insert(head) == 1, "询价需求创建失败");
        // 明细稳定主键按提交顺序配对扩展列。
        var keys = new ArrayList<Long>();
        for (var row : input.getLines()) {
            var line = BeanUtil.copy(row, SrmBidLineEntity.class);
            line.setBidId(head.getId());
            line.setRoundNo(1);
            line.setDeadline(head.getDeadline());
            line.setUnitName(row.getUnitName().strip());
            line.setStatus(OPEN.name());
            check(lines.insert(line) == 1, "需求行创建失败");
            if (row.getArtworkId() != null) files.bind(pictures.get(row.getArtworkId()), line.getId());
            keys.add(line.getId());
        }
        design.save(RESOURCE, head.getId(), input.getExtensions(), true);
        design.saveRows(RESOURCE, head.getId(), "lines", input.getLines(),
                Collections.nCopies(keys.size(), null), keys, true);
        log.info("内部询价 - 创建需求, id: {}", head.getId());
        return head.getId();
    }

    /** 文件类型统一小写 -> 图稿仅图片，凭证可附 PDF。 */
    static boolean validType(FileVO file, boolean proof) {
        var type = StringUtils.lowerCase(StringUtils.defaultString(file.getFileType()), Locale.ROOT);
        return Set.of("png", "jpg", "jpeg", "webp").contains(type) || proof && "pdf".equals(type);
    }

    /** 获取本次写入权 -> 按主单范围、版本和 OPEN 状态原子递增 -> 任一后续错误回滚。 */
    private void claim(Long id, Integer version, SrmBidEnum target, boolean decision) {
        begin();
        require(fields.canView(RESOURCE, "status") && fields.canView(RESOURCE, "lines")
                && fields.canView(RESOURCE, "lineStatus"));
        // 只有提交审批结论才允许走指派人的记录范围，具体申请主键在事务内再次核对。
        var query = Wrappers.lambdaUpdate(SrmBidEntity.class).eq(SrmBidEntity::getId, id)
                .eq(SrmBidEntity::getVersion, version).eq(SrmBidEntity::getStatus, OPEN.name())
                .set(SrmBidEntity::getStatus, target.name()).set(SrmBidEntity::getVersion, version + 1);
        if (decision) query.apply("id IN (SELECT bid_id FROM partner_srm_bid_line WHERE pending_id IS NOT NULL AND approver_id={0})",
                RequestUtil.getRequestUserId());
        else scopes.update(query, DataScopeTypeEnum.SRM_BID, SrmBidEntity::getDepartmentId);
        check(bids.update(new SrmBidEntity(), query) == 1, "询价无权、已结束或版本变化，请刷新");
        RequestUtil.verifyCurrentSession();
        log.info("内部询价 - 受理单据变更, id: {}", id);
    }

    /** 已经锁定的父单 -> 校验行归属，拒绝跨单主键。 */
    private SrmBidLineEntity line(Long id, Long lineId) {
        var row = lines.selectOne(Wrappers.lambdaQuery(SrmBidLineEntity.class)
                .eq(SrmBidLineEntity::getBidId, id).eq(SrmBidLineEntity::getId, lineId));
        check(row != null, "无法定位该询价的需求行");
        return row;
    }

    /** 校验报价窗口 -> 已定标、待审批、已转出都禁止普通操作。 */
    static void available(SrmBidLineEntity row, boolean timed) {
        check(OPEN.equalsValue(row.getStatus()) || WAITING.equalsValue(row.getStatus()) || QUOTED.equalsValue(row.getStatus()),
                "该需求正在审批、已定标或已执行，不能直接更改");
        if (timed) check(row.getDeadline().isAfter(DateUtil.now()), "报价已截止，请申请重报");
    }

    /** 保留原状态和轮次条件 -> 关键指针与状态在同一条语句写入，支持显式置空。 */
    private void move(SrmBidLineEntity row, SrmBidEnum target) {
        RequestUtil.verifyCurrentSession();
        var change = Wrappers.lambdaUpdate(SrmBidLineEntity.class)
                .eq(SrmBidLineEntity::getBidId, row.getBidId()).eq(SrmBidLineEntity::getId, row.getId())
                .eq(SrmBidLineEntity::getStatus, row.getStatus())
                .set(SrmBidLineEntity::getStatus, target.name()).set(SrmBidLineEntity::getDeadline, row.getDeadline())
                .set(SrmBidLineEntity::getRoundNo, row.getRoundNo()).set(SrmBidLineEntity::getPendingId, row.getPendingId())
                .set(SrmBidLineEntity::getApproverId, row.getApproverId()).set(SrmBidLineEntity::getAwardId, row.getAwardId())
                .set(SrmBidLineEntity::getPricingId, row.getPricingId()).set(SrmBidLineEntity::getCooperationId, row.getCooperationId());
        check(lines.update(new SrmBidLineEntity(), change) == 1, "需求行状态已变化，请刷新");
    }

    /** 读取未撤分配 -> 当前轮次检查由目标动作按需求行判断。 */
    private SrmBidAssignmentEntity assignment(Long id, Long assignmentId) {
        var assigned = assignments.selectOne(Wrappers.lambdaQuery(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getBidId, id).eq(SrmBidAssignmentEntity::getId, assignmentId)
                .eq(SrmBidAssignmentEntity::getWithdrawn, false));
        check(assigned != null, "分配已撤回或不属于此单");
        require(suppliers(Set.of(assigned.getArchiveId())).containsKey(assigned.getArchiveId()));
        return assigned;
    }

    /** 供方来源、分配范围和确认项核对 -> 按分类重验当前合作资格。 */
    private PartnerArchiveEntity qualify(SrmBidLineEntity row, Long archiveId, Boolean confirmed, String reason) {
        require(directoryAccess());
        var archive = suppliers(Set.of(archiveId)).get(archiveId);
        require(archive != null);
        selection.bid(row.getCategoryId(), archiveId, confirmed, reason);
        return archive;
    }

    /** 分配前复核资格 -> 排除本轮重复 -> 新建待报记录。 */
    @Transactional(rollbackFor = Exception.class)
    public Long createAssignment(SrmBidAssignmentAddDTO input) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        require(fields.canView(RESOURCE, "assignments"));
        fields.requireEdit(RESOURCE, "archiveId");
        fields.requireEdit(RESOURCE, "confirmed");
        if (input.getReason() != null) fields.requireEdit(RESOURCE, "reason");
        var row = line(input.getId(), input.getLineId());
        available(row, true);
        qualify(row, input.getArchiveId(), input.getConfirmed(), input.getReason());
        check(!assignments.exists(Wrappers.lambdaQuery(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getLineId, row.getId()).eq(SrmBidAssignmentEntity::getRoundNo, row.getRoundNo())
                .eq(SrmBidAssignmentEntity::getArchiveId, input.getArchiveId())), "同一需求行、同一轮、同一供方不可重复分配");
        // 不从操作 DTO 复制 id，分配记录使用独立主键。
        var record = new SrmBidAssignmentEntity();
        record.setBidId(row.getBidId());
        record.setLineId(row.getId());
        record.setArchiveId(input.getArchiveId());
        record.setRoundNo(row.getRoundNo());
        record.setReason(input.getReason());
        record.setConfirmed(input.getConfirmed());
        record.setWithdrawn(false);
        check(assignments.insert(record) == 1, "新增分配失败");
        move(row, QUOTED.equalsValue(row.getStatus()) ? QUOTED : WAITING);
        return record.getId();
    }

    /** 撤回当前轮分配 -> 保留原因及原报价 -> 重新判断行状态。 */
    @Transactional(rollbackFor = Exception.class)
    public Long withdrawAssignment(SrmBidWithdrawalDTO input) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        fields.requireEdit(RESOURCE, "reason");
        require(fields.canView(RESOURCE, "assignments"));
        var assigned = assignment(input.getId(), input.getAssignmentId());
        var row = line(input.getId(), assigned.getLineId());
        available(row, true);
        check(row.getRoundNo().equals(assigned.getRoundNo()), "历史分配不能撤回");
        check(assignments.update(new SrmBidAssignmentEntity(), Wrappers.lambdaUpdate(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getId, assigned.getId()).eq(SrmBidAssignmentEntity::getBidId, input.getId())
                .eq(SrmBidAssignmentEntity::getWithdrawn, false).set(SrmBidAssignmentEntity::getWithdrawn, true)) == 1,
                "分配状态已变化");
        var remaining = assignments.selectList(Wrappers.lambdaQuery(SrmBidAssignmentEntity.class)
                .select(SrmBidAssignmentEntity::getId).eq(SrmBidAssignmentEntity::getLineId, row.getId())
                .eq(SrmBidAssignmentEntity::getRoundNo, row.getRoundNo()).eq(SrmBidAssignmentEntity::getWithdrawn, false));
        var priced = !remaining.isEmpty() && quotes.exists(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .in(SrmBidQuoteEntity::getAssignmentId, remaining.stream().map(SrmBidAssignmentEntity::getId).toList()));
        move(row, remaining.isEmpty() ? OPEN : priced ? QUOTED : WAITING);
        var history = event(row, WITHDRAW, input.getReason());
        history.setAssignmentId(assigned.getId());
        return append(history);
    }

    /** 金属件单价乘单套用量，绣花和压条直接取行报价 -> 税费和开模费单列，不向总价叠加。 */
    static BigDecimal total(SrmBidQuoteAddDTO input, String kind) {
        if (METAL.equalsValue(kind)) return input.getPrice().multiply(input.getQuantity());
        // 非金属件没有开模费，防止传入无关费用影响次级排序。
        check(input.getMoldFee().signum() == 0 && !input.getAllocated(), "绣花和压条报价不填写开模费");
        return input.getPrice();
    }

    /** 上传和正式报价共用当前分配、合作资格、截止和轮次校验。 */
    private SrmBidLineEntity quoteLine(Long id, SrmBidAssignmentEntity assigned) {
        var row = line(id, assigned.getLineId());
        available(row, true);
        qualify(row, assigned.getArchiveId(), assigned.getConfirmed(), assigned.getReason());
        check(row.getRoundNo().equals(assigned.getRoundNo()), "旧轮次已锁定");
        check(!quotes.exists(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .eq(SrmBidQuoteEntity::getAssignmentId, assigned.getId())), "本轮已有报价，请申请重报");
        return row;
    }

    /** 核对分配、凭证及截止 -> 每次唯一分配只写一份报价 -> 追加动态列且不触碰旧版本。 */
    @Transactional(rollbackFor = Exception.class)
    public Long createQuote(SrmBidQuoteAddDTO input) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        creation(input, "price quantity unitName currencyId taxIncluded taxFee moldFee allocated deliveryDate proofId qualityNote remark");
        fields.requireEdit(RESOURCE + "Create", "quotes");
        require(currencyAccess() && fields.canView(RESOURCE, "kind")
                && fields.canView(RESOURCE, "quotes") && fields.canView(RESOURCE, "assignments")
                && currencies.selectById(input.getCurrencyId()) != null);
        var assigned = assignment(input.getId(), input.getAssignmentId());
        var row = quoteLine(input.getId(), assigned);
        RequestUtil.requireOpenRoute("POST /openapi/srm/bid/proofs");
        var proof = attachments(List.of(input.getProofId())).get(input.getProofId());
        SrmBidFiles.validate(proof, true, String.valueOf(assigned.getId()));
        // 只复制单价等输入字段，所属单据、报价轮次和总价都由服务端确定。
        var record = BeanUtil.copy(input, SrmBidQuoteEntity.class);
        record.setId(null);
        record.setBidId(input.getId());
        record.setLineId(row.getId());
        record.setRoundNo(row.getRoundNo());
        record.setArchiveId(assigned.getArchiveId());
        record.setUnitName(input.getUnitName().strip());
        record.setSource(PROCESS_QUOTE.name());
        // 旧版本按原入库金额保留。新版本的报价与开模费独立，整行报价按数量折算采购单价。
        record.setTotal(total(input, row.getKind()));
        if (!METAL.equalsValue(row.getKind())) {
            record.setPrice(record.getTotal().divide(input.getQuantity(), 8, RoundingMode.HALF_UP));
            check(record.getPrice().signum() > 0 && record.getPrice().precision() <= 20, "折算单价超出可保存范围，请核对报价和数量");
        }
        record.setFirstQuote(!quotes.exists(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .eq(SrmBidQuoteEntity::getLineId, row.getId()).eq(SrmBidQuoteEntity::getArchiveId, assigned.getArchiveId())));
        available(row, true);
        check(quotes.insert(record) == 1, "保存报价失败");
        files.bind(proof, record.getId());
        design.saveRowChanges(RESOURCE, input.getId(), "quotes", List.of(input), Collections.singletonList(null),
                List.of(record.getId()), Set.of());
        move(row, QUOTED);
        return record.getId();
    }

    /** 记录原行状态与原中标版本 -> 所有决策追加事件，不修改历史。 */
    private SrmBidEventEntity event(SrmBidLineEntity row, SrmBidEnum action, String reason) {
        var event = new SrmBidEventEntity();
        event.setBidId(row.getBidId());
        event.setLineId(row.getId());
        event.setPreviousStatus(row.getStatus());
        event.setOldQuoteId(row.getAwardId());
        event.setAction(action.name());
        event.setReason(reason);
        return event;
    }

    /** 复核会话 -> 追加事件，唯一申请引用约束阻止重复审批。 */
    private Long append(SrmBidEventEntity event) {
        RequestUtil.verifyCurrentSession();
        check(events.insert(event) == 1, "审批或变更记录写入失败");
        log.info("内部询价 - 追加审批或变更, id: {}", event.getId());
        return event.getId();
    }

    /** 核对本人指派 -> 本人申请仅限开发演练 -> 其他申请继续按原指派处理。 */
    private boolean canDecide(Long applicant, Long approver) {
        // 以服务端会话复核操作人，演练权限不允许代办他人的任务。
        var actor = RequestUtil.getRequestUserId();
        return applicant != null && approver != null && approver.equals(actor)
                && (!applicant.equals(actor) || rules.adminTrial());
    }

    /** 开发演练指派给本人，普通换标、非最低中标和重报均走开发中心副总监 -> 写入待审事件及需求行。 */
    private Long submit(SrmBidLineEntity row, SrmBidEventEntity request) {
        // 申请人、审批人及演练权限均从本次会话取得，禁止通过请求参数代办。
        var userId = RequestUtil.getRequestUserId();
        // 开发演练仍需单独提交审批，避免生成他人的待办。
        var trial = rules.adminTrial();
        // 泛微 03、06、07 共用同一指定节点，授予评分权限并非发起询价的前提。
        var approver = trial ? userId : rules.bidApprover(userId);
        check(approver != null && (trial || !approver.equals(userId)), "审批负责人缺失或与申请人相同");
        request.setApplicantId(userId);
        request.setApproverId(approver);
        row.setApproverId(approver);
        row.setPendingId(append(request));
        move(row, PENDING);
        return request.getId();
    }

    /** 校验报价仍有效 -> 非最低、不可比或换标必须说明依据。 */
    static void reasonRequired(SrmBidQuoteVO selected, boolean change, String reason) {
        check(selected != null && Boolean.TRUE.equals(selected.getCurrent()), "未找到该需求行的有效报价");
        if (change || selected.getDelta() == null || selected.getDelta().signum() > 0)
            check(StringUtils.isNotBlank(reason), "非最低总价、不可比报价或换标必须填写原因");
    }

    /** 核对选中记录与排名首条的主键 -> 排除存在不同口径的有效报价 -> 允许直接归档。 */
    static boolean lowest(SrmBidLineVO line, SrmBidQuoteVO selected, List<SrmBidQuoteVO> prices) {
        // 仅同价不足以直达，须为本次从数据库重新排序选出的同一份报价。
        return selected.getId().equals(line.getLowestQuoteId())
                && prices.stream().filter(q -> Boolean.TRUE.equals(q.getCurrent())).allMatch(q -> q.getDelta() != null);
    }

    /** 复核完整比价权和有效报价 -> 校验选商与选用依据 -> 判断是否满足首次中标直达条件。 */
    private boolean validateAward(SrmBidLineEntity row, SrmBidEventEntity request) {
        require(comparable() && fields.canView(RESOURCE, "current") && fields.canView(RESOURCE, "quoteId")
                && fields.canView(RESOURCE, "assignments") && fields.canView(RESOURCE, "delta")
                && fields.canView(RESOURCE, "difference") && fields.canView(RESOURCE, "lowestQuoteId"));
        var allocations = assignments.selectList(Wrappers.lambdaQuery(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getLineId, row.getId()));
        var names = suppliers(allocations.stream().map(SrmBidAssignmentEntity::getArchiveId).distinct().toList());
        require(allocations.stream().allMatch(a -> names.containsKey(a.getArchiveId())));
        // 独立从数据库比较，绝不采用前端传递的最低价或行合计。
        var prices = quotes.selectList(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .eq(SrmBidQuoteEntity::getLineId, row.getId()).orderByAsc(SrmBidQuoteEntity::getId))
                .stream().map(q -> BeanUtil.copy(q, SrmBidQuoteVO.class)).toList();
        latest(prices, allocations.stream().filter(SrmBidAssignmentEntity::getWithdrawn)
                .map(SrmBidAssignmentEntity::getId).collect(Collectors.toSet()));
        // 重新计算本次申请的唯一最低报价，不能从客户端取得结论。
        var ranked = BeanUtil.copy(row, SrmBidLineVO.class);
        compare(ranked, prices);
        var selected = prices.stream().filter(q -> q.getId().equals(request.getQuoteId())).findFirst().orElse(null);
        // 在途申请保留送审时有效的依据，不因历史口径变更要求申请人重填已锁定的申请。
        if (PENDING.equalsValue(row.getStatus())) {
            check(selected != null && Boolean.TRUE.equals(selected.getCurrent()), "未找到该需求行的有效报价");
        } else {
            reasonRequired(selected, CHANGE.equalsValue(request.getAction()), request.getReason());
        }
        check(!Objects.equals(row.getAwardId(), selected.getId()), "换标须改选其他供方");
        qualify(row, selected.getArchiveId(), request.getConfirmed(), request.getReason());
        // 换标即使改选最低报价也须送审，不能沿用首次中标的直达分支。
        if (PENDING.equalsValue(row.getStatus()) || CHANGE.equalsValue(request.getAction())) return false;
        if (lowest(ranked, selected, prices)) return true;
        // 全部有效供方无法同口径比较时，组内最低值也不能作为自动归档依据。
        check(StringUtils.isNotBlank(request.getReason()), "非最低总价或有效报价无法直接比较，须填写选用原因");
        return false;
    }

    /** 核对行、版本与最新有效报价 -> 最低中标直接归档，其他定标或换标提交审批并保留原中标。 */
    @Transactional(rollbackFor = Exception.class)
    public Long requestAward(SrmBidRequestDTO input, boolean change) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        fields.requireEdit(RESOURCE, "quoteId");
        fields.requireEdit(RESOURCE, "confirmed");
        if (input.getReason() != null) fields.requireEdit(RESOURCE, "reason");
        var picked = quotes.selectOne(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .select(SrmBidQuoteEntity::getLineId).eq(SrmBidQuoteEntity::getBidId, input.getId())
                .eq(SrmBidQuoteEntity::getId, input.getQuoteId()));
        check(picked != null, "未找到本单对应的报价");
        var row = line(input.getId(), picked.getLineId());
        check((change ? AWARDED : QUOTED).equalsValue(row.getStatus()),
                "须有有效报价才能定标，转下游后请另行办理变更");
        var request = event(row, change ? CHANGE : AWARD, input.getReason());
        request.setConfirmed(input.getConfirmed());
        request.setQuoteId(input.getQuoteId());
        // 非最低、口径不一、换标按申请走指定审批人。
        if (!validateAward(row, request)) return submit(row, request);
        // 直达仍落完整申请和归档事件，不设置人工审批人，不派发待办。
        request.setApplicantId(RequestUtil.getRequestUserId());
        append(request);
        // 保留可追溯的生效依据，后续仍由独立转价权限控制下游。
        var archived = event(row, APPROVE, "本批最低总价，系统直接归档");
        archived.setApplicantId(request.getApplicantId());
        archived.setRequestId(request.getId());
        archived.setQuoteId(request.getQuoteId());
        move(row, decide(row, request, true));
        append(archived);
        return request.getId();
    }

    /** 重报申请 -> 只记录拟定截止时间，批准后才开新轮。 */
    @Transactional(rollbackFor = Exception.class)
    public Long requestReopening(SrmBidReopenDTO input) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        fields.requireEdit(RESOURCE, "deadline");
        fields.requireEdit(RESOURCE, "reason");
        var row = line(input.getId(), input.getLineId());
        available(row, false);
        check(input.getDeadline().isAfter(DateUtil.now()), "新轮截止时间须晚于当前时间");
        var request = event(row, REOPEN, input.getReason());
        request.setDeadline(input.getDeadline());
        return submit(row, request);
    }

    /** 审批状态推进 -> 驳回恢复原版；重报另开轮次；定标或换标锁定所选报价。 */
    static SrmBidEnum decide(SrmBidLineEntity row, SrmBidEventEntity request, boolean approved) {
        row.setPendingId(null);
        if (!approved) {
            // 换标退回仍保留原负责人，其余待审指派解除。
            if (row.getAwardId() == null) row.setApproverId(null);
            return SrmBidEnum.valueOf(request.getPreviousStatus());
        }
        if (REOPEN.equalsValue(request.getAction())) {
            check(request.getDeadline().isAfter(DateUtil.now()), "新轮报价截止时间已过，请退回修改");
            row.setDeadline(request.getDeadline());
            row.setRoundNo(row.getRoundNo() + 1);
            row.setApproverId(null);
            return OPEN;
        }
        row.setAwardId(request.getQuoteId());
        return AWARDED;
    }

    /** 按原任务复核审批人 -> 校验批准条件 -> 追加决定并解除当前待办。 */
    @Transactional(rollbackFor = Exception.class)
    public Long decideRequest(SrmBidDecisionDTO input) {
        // 审批联动转价同时是下游写入，必须按普通原单范围取锁，后续仍校验指派人和待审申请。
        claim(input.getId(), input.getVersion(), OPEN, input.getTransfer() == null);
        fields.requireEdit(RESOURCE, "approved");
        if (input.getReason() != null) fields.requireEdit(RESOURCE, "reason");
        require(fields.canView(RESOURCE, "events") && fields.canView(RESOURCE, "action"));
        check(input.getApproved() || StringUtils.isNotBlank(input.getReason()), "退回须说明原因");
        var request = events.selectOne(Wrappers.lambdaQuery(SrmBidEventEntity.class)
                .eq(SrmBidEventEntity::getBidId, input.getId()).eq(SrmBidEventEntity::getId, input.getRequestId())
                .eq(SrmBidEventEntity::getApproverId, RequestUtil.getRequestUserId())
                .in(SrmBidEventEntity::getAction, AWARD.name(), CHANGE.name(), REOPEN.name()));
        // 提交时再次验证自审资格，避免开发演练授权撤销后继续处理。
        require(request != null && canDecide(request.getApplicantId(), request.getApproverId()));
        var row = line(input.getId(), request.getLineId());
        check(PENDING.equalsValue(row.getStatus()) && request.getId().equals(row.getPendingId())
                && request.getApproverId().equals(row.getApproverId()), "审批已结束或负责人已变化");
        // 在途任务按原指派办理，配置调整只影响新申请。
        if (REOPEN.equalsValue(request.getAction())) {
            require(fields.canView(RESOURCE, "deadline") && fields.canView(RESOURCE, "reason"));
        } else {
            // 审批、退回都须能够看到原选择及供方报价，避免越权盲批。
            require(comparable() && fields.canView(RESOURCE, "quoteId"));
            if (request.getReason() != null) require(fields.canView(RESOURCE, "reason"));
            if (input.getApproved()) validateAward(row, request);
        }
        // 决策保留旧、新两个报价键，驳回不修改定标版本。
        var history = event(row, input.getApproved() ? APPROVE : REJECT, input.getReason());
        history.setRequestId(request.getId());
        history.setApproverId(request.getApproverId());
        history.setApplicantId(request.getApplicantId());
        history.setQuoteId(request.getQuoteId());
        history.setDeadline(request.getDeadline());
        var target = resolveDecision(row, request, input.getApproved());
        move(row, target);
        var decisionId = append(history);
        // 仅获明确授权的审批人可请求同事务转价，任一校验失败回滚本次审批。
        if (input.getTransfer() != null) {
            var transfer = input.getTransfer();
            require(allowed("srm:bid:transfer") && fields.canView(RESOURCE, "autoDraft")
                    && rules.enabled(SrmSwitchEnum.BID_DRAFT.name()));
            RequestUtil.requireOpenRoute("POST /openapi/srm/bid/transfer");
            check(input.getApproved() && target == AWARDED && transfer.getCooperationId() == null
                    && input.getId().equals(transfer.getId()) && input.getVersion().equals(transfer.getVersion())
                    && row.getId().equals(transfer.getLineId()), "联动转价只能处理本次通过的中标需求行");
            // 本事务已持有当前单据的版本锁，联合写入共用一次版本变化。
            transfer(transfer, line(input.getId(), row.getId()));
        }
        return decisionId;
    }

    /** 读取询价转价所需的字段与操作权 -> 检查采购价新增和供应商来源，任一不可用时隐藏来源提示。 */
    boolean pricingSourceAccess() {
        // 具体物料、分类、税费、扩展资料和数据范围仍由提交时的采购价服务检查。
        return allowed("srm:bid:transfer") && fields.canEdit(RESOURCE, "confirmed")
                && Stream.of("pricingId", "archiveId", "current", "categoryId", "awardId", "confirmed")
                        .allMatch(key -> fields.canView(RESOURCE, key))
                && allowed("material:pricing:query") && allowed("material:pricing:add")
                && allowed("partner:supplier:query") && fields.canView("partnerSupplier", "name")
                && fields.canView("materialPricing", "supplierId") && fields.canEdit("materialPricingCreate", "supplierId");
    }

    /** 候选提示与提交检查共用目标单据、加工厂和外发工序的来源权限。 */
    private boolean processAccess(String demand) {
        var kind = CooperationKind.process;
        return fields.canView(RESOURCE, "kind") && allowed(kind.permission + "query") && allowed("partner:factory:query")
                && allowed(ProcessEnums.PERM_OUTSOURCE_QUERY) && fields.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "name")
                && fields.canView("partnerFactory", "name")
                && Stream.of("factoryId", "processId", "status").allMatch(k -> fields.canView(kind.resource, k))
                && (!EMBROIDERY.equalsValue(demand) || fields.canView(ProcessEnums.RESOURCE_PROCESS_OUTSOURCE, "businessType"));
    }

    /** 仅在完整比价授权之内调用 -> 隐藏受限的工艺、档案身份或下游操作。 */
    void markCooperation(SrmBidLineVO row, PartnerArchiveEntity winner) {
        if (winner == null || !PartnerArchiveEnum.FACTORY.equalsValue(winner.getArchiveType())
                || !directoryAccess() || !allowed("srm:bid:transfer") || !fields.canEdit(RESOURCE, "cooperationId")
                || !fields.canEdit(RESOURCE, "confirmed") || !fields.canView("partnerFactory", "code")
                || !fields.canView(CooperationKind.process.resource, "number")) return;
        // 不额外输出供方类型和工序详情。
        if (Stream.of("status", "lineStatus", "awardId", "categoryId", "kind", "archiveId", "cooperationId", "confirmed")
                .allMatch(key -> fields.canView(RESOURCE, key)) && processAccess(row.getKind())) row.setCanLinkCooperation(true);
    }

    /** 外协加工单来源授权 -> 核实中标身份 -> 带范围和状态锁定同一加工厂的已审原单。 */
    private void linkProcess(SrmBidTransferDTO input, PartnerArchiveEntity archive, SrmBidLineEntity row) {
        var kind = CooperationKind.process;
        fields.requireEdit(RESOURCE, "cooperationId");
        require(processAccess(row.getKind()));
        check(PartnerArchiveEnum.FACTORY.equalsValue(archive.getArchiveType()), "只有加工厂中标时才能关联外协加工单");
        var filter = Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getId, input.getCooperationId())
                .eq(CooperationDocument::getKind, kind.name()).eq(CooperationDocument::getFactoryId, archive.getId())
                .eq(CooperationDocument::getStatus, "APPROVED").isNotNull(CooperationDocument::getProcessId);
        var linked = cooperation.selectOne(scopes.query(filter.select(CooperationDocument::getId,
                CooperationDocument::getProcessId), kind.scope, CooperationDocument::getDepartmentId).last("FOR UPDATE"));
        check(linked != null, "请选择同一加工厂、有工序且已审核的外协加工单");
        // 外发绣花只关联绣花工序，不能以任意外发工序代替。
        var process = processes.selectForUpdate(linked.getProcessId());
        check(process != null, "外协工序不存在");
        if (EMBROIDERY.equalsValue(row.getKind())) {
            check(ProcessEnums.OutsourceBusinessType.EMBROIDERY.equalsValue(process.getBusinessType()),
                    "绣花需求须关联绣花工序的外协加工单");
        }
    }

    /** 采购价只按最小数量匹配 -> 复查税费口径和物料映射 -> 使用原采购价服务保存未审核草稿。 */
    private Long draft(SrmBidTransferDTO input, SrmBidQuoteEntity quote, Long categoryId) {
        RequestUtil.requireOpenRoute("POST /openapi/material/pricing");
        require(fields.canView(RESOURCE, "pricingId"));
        check(input.getMaterialId() != null && StringUtils.isNotBlank(input.getSpec()) && input.getMinQty() != null
                && input.getMaxQty() == null && input.getValidFrom() != null && input.getValidTo() != null,
                "请指定物料、规格、最小数量和有效期，采购单价不支持数量上限");
        check(quote.getTaxIncluded().equals(input.getTaxIncluded()), "请保持中标单价的含税口径");
        var item = materials.selectOne(Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getAccessoryFlag, MaterialItemEntity::getCategoryId)
                .eq(MaterialItemEntity::getId, input.getMaterialId()));
        require(item != null);
        var type = MaterialArchive.of(item.getAccessoryFlag());
        require(allowed(type.permission + "query") && fields.canView(type.resource, "categoryId")
                && materials.exists(scopes.query(Wrappers.lambdaQuery(MaterialItemEntity.class)
                .eq(MaterialItemEntity::getId, item.getId()), type.scope, MaterialItemEntity::getDepartmentId)));
        check(bids.mappings(categoryId, item.getCategoryId()) == 1, "物料不属于本次询价分类");
        // 只传目标服务允许的字段。开模费、税额保留在中标记录，不摊入重复采购单价。
        var price = BeanUtil.copy(input, MaterialPricingAddDTO.class);
        price.setPrice(quote.getPrice());
        price.setCurrencyId(quote.getCurrencyId());
        price.setSupplierId(quote.getArchiveId());
        price.setUnitName(quote.getUnitName());
        return pricing.create(price);
    }

    /** 确认锁定的中标结果 -> 核对下游范围 -> 单事务创建采购价或关联工序，之后不能覆盖。 */
    @Transactional(rollbackFor = Exception.class)
    public Long createTransfer(SrmBidTransferDTO input) {
        claim(input.getId(), input.getVersion(), OPEN, false);
        return transfer(input, line(input.getId(), input.getLineId()));
    }

    /** 查询当前中标版本的末次通过记录 -> 供换标退回恢复原负责人和转价复核使用。 */
    private SrmBidEventEntity awardApproval(SrmBidLineEntity row) {
        // 同一报价可能多次中标，回退必须按最近一次生效的审批取人。
        var approved = events.selectOne(Wrappers.lambdaQuery(SrmBidEventEntity.class)
                .eq(SrmBidEventEntity::getLineId, row.getId()).eq(SrmBidEventEntity::getAction, APPROVE.name())
                .eq(SrmBidEventEntity::getQuoteId, row.getAwardId()).orderByDesc(SrmBidEventEntity::getId), false);
        check(approved != null, "未找到中标审批");
        return approved;
    }

    /** 换标退回时还原原负责人 -> 复用需求行状态推进，强制结束也执行相同恢复。 */
    private SrmBidEnum resolveDecision(SrmBidLineEntity row, SrmBidEventEntity request, boolean approved) {
        if (!approved && CHANGE.equalsValue(request.getAction())) {
            // 直接归档的原版本没有人工审批人，按生效时的真实值恢复。
            row.setApproverId(awardApproval(row).getApproverId());
        }
        return decide(row, request, approved);
    }

    /** 持有单据锁 -> 重查已审版本和目标授权 -> 单次写入价格或外协引用。 */
    private Long transfer(SrmBidTransferDTO input, SrmBidLineEntity row) {
        fields.requireEdit(RESOURCE, "confirmed");
        require(comparable() && fields.canView(RESOURCE, "awardId"));
        check(Boolean.TRUE.equals(input.getConfirmed()), "请确认转下游的报价和适用范围");
        check(AWARDED.equalsValue(row.getStatus()) && row.getAwardId() != null
                && row.getPricingId() == null && row.getCooperationId() == null, "尚未定标或已转下游，请刷新后核对");
        var quote = quotes.selectOne(Wrappers.lambdaQuery(SrmBidQuoteEntity.class)
                .eq(SrmBidQuoteEntity::getId, row.getAwardId()).eq(SrmBidQuoteEntity::getLineId, row.getId()));
        check(quote != null, "中标报价不存在");
        // 复用生效版本的审批记录，将转价与原申请绑定。
        var approved = awardApproval(row);
        var request = events.selectById(approved.getRequestId());
        check(request != null && row.getId().equals(request.getLineId()) && quote.getId().equals(request.getQuoteId()),
                "定标申请与审批版本不一致，请核对");
        var archive = qualify(row, quote.getArchiveId(), request.getConfirmed(), request.getReason());
        var history = event(row, TRANSFER, null);
        history.setQuoteId(quote.getId());
        if (input.getCooperationId() != null) {
            check(input.getMaterialId() == null, "不能同时生成价格和关联外协");
            linkProcess(input, archive, row);
            row.setCooperationId(input.getCooperationId());
            history.setCooperationId(input.getCooperationId());
        } else {
            // 手动转价与审批联动共用此处，重查中标档案身份，拒绝把加工厂编号当作采购供应商。
            check(PartnerArchiveEnum.SUPPLIER.equalsValue(archive.getArchiveType()), "只有供应商中标时才能生成采购价草稿");
            row.setPricingId(draft(input, quote, row.getCategoryId()));
            history.setPricingId(row.getPricingId());
        }
        move(row, TRANSFERRED);
        append(history);
        return row.getPricingId() != null ? row.getPricingId() : row.getCooperationId();
    }

    /** 强制结束或作废 -> 已执行不允许作废 -> 解除待办与未报价分配，保留全部历史。 */
    @Transactional(rollbackFor = Exception.class)
    public Long terminate(SrmBidClosureDTO input, boolean cancel) {
        claim(input.getId(), input.getVersion(), cancel ? VOID : CLOSED, false);
        fields.requireEdit(RESOURCE, "reason");
        // 关闭任务不改历史中标价，也不回写已进入下游的草稿。
        var rows = lines.selectList(Wrappers.lambdaQuery(SrmBidLineEntity.class)
                .eq(SrmBidLineEntity::getBidId, input.getId()));
        for (var row : rows) {
            check(!cancel || !TRANSFERRED.equalsValue(row.getStatus()), "已有下游执行，请另走变更");
            if (row.getPendingId() != null) {
                var request = events.selectById(row.getPendingId());
                var history = event(row, REJECT, input.getReason());
                history.setRequestId(request.getId());
                history.setQuoteId(request.getQuoteId());
                history.setApplicantId(request.getApplicantId());
                append(history);
                move(row, resolveDecision(row, request, false));
            }
        }
        assignments.update(new SrmBidAssignmentEntity(), Wrappers.lambdaUpdate(SrmBidAssignmentEntity.class)
                .eq(SrmBidAssignmentEntity::getBidId, input.getId()).eq(SrmBidAssignmentEntity::getWithdrawn, false)
                .apply("NOT EXISTS (SELECT 1 FROM partner_srm_bid_quote q WHERE q.assignment_id=partner_srm_bid_assignment.id)")
                .set(SrmBidAssignmentEntity::getWithdrawn, true));
        var history = new SrmBidEventEntity();
        history.setBidId(input.getId());
        history.setReason(input.getReason());
        history.setAction(cancel ? VOID.name() : CLOSE.name());
        return append(history);
    }
}
