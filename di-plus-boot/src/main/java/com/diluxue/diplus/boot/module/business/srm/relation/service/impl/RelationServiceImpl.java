package com.diluxue.diplus.boot.module.business.srm.relation.service.impl;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.query.RelationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationChangeVO;
import java.util.List;
import java.io.IOException;
import java.util.Locale;
import jakarta.servlet.http.HttpServletResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationChangeDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDecisionDao;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationDecisionEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 同档内按主档、组合、申请顺序锁定。状态和交接以组合为单位，评分与评估在同一事务监听结果。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RelationServiceImpl implements RelationService, DataChangeLogSnapshotProvider, PageRecords.ReferenceSource {

    /** 组合在主档公司内共享。 */
    private static final String RESOURCE = "srmRelation";
    /** 申请受部门、创建人及当前任务限制。 */
    private static final String CHANGE = "srmRelationChange";
    /** 并发冲突不披露其他提交人。 */
    private static final String CONFLICT = "记录已变更，请刷新后重新操作";
    /** 来源主档按供应商和加工厂分别复核。 */
    private static final String QUERY = "srm:relation:query";
    private final RelationDao relations;
    private final RelationChangeDao changes;
    private final RelationDecisionDao decisions;
    private final PartnerArchiveService archives;
    private final SrmRuleService rules;
    private final UserService users;
    private final DataScopeResolver scopes;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final ApplicationEventPublisher events;
    private final BizNoUtil numbers;
    private final FileService files;
    private final IFileStorageService storage;

    /** 复核当前请求身份 -> 仅按实际有效权限判断。 */
    private static boolean granted(String key) {
        // 同时兼容应用执行账号及管理员。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(key));
    }

    /** 失败时记录固定业务原因 -> 抛错回滚，不记录申请内容。 */
    private static void check(boolean condition, String message) {
        if (!condition) {
            // 统一错误链中不回显档案资料。
            log.error("供货组合 - 操作拒绝, reason: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /**
     * 执行流程：检查组合及档案权限 -> 按可用身份校验开放来源 -> 依最终白名单过滤身份，禁止无权计数及下钻。
     * @param code 编码筛选时还须查看对应档案的编码
     * @return 具备完整读权的档案身份编码
     * @throws BusinessException 没有可见身份或缺少依赖接口授权
     */
    private List<Integer> identities(boolean code) {
        // 操作权限独立于主档名称、编码授权。
        check(granted(QUERY), "无供货组合查看权");
        // 先记录实际核验过的档案身份，不能在权限收窄后加入新的身份。
        List<PartnerArchiveEnum> candidates = new ArrayList<>();
        // 各授权路径使用业务登记的固定身份。
        for (var type : PartnerArchiveEnum.values()) {
            // 不因一家有权限而暴露另一类。
            if (archives.canReference(type) && (!code || fields.canView(type.getFieldResourceCode(), "code"))) {
                // 外部应用须逐项取得来源路径授权。
                RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                        ? "GET /openapi/partner/supplier/page" : "GET /openapi/partner/factory/page");
                // 最终有效的身份还取决于后续路径的字段白名单。
                candidates.add(type);
            }
        }
        // 往来档案为组合、变更及筛选共同来源。最后一项授权也能收窄前面身份的名称或编码。
        List<Integer> types = candidates.stream().filter(type -> RequestUtil.getOpenAccount() == null
                        || archives.canReference(type) && (!code || fields.canView(type.getFieldResourceCode(), "code")))
                .map(PartnerArchiveEnum::getValue).toList();
        // 防止空集合变为不带条件的查询。
        check(!types.isEmpty(), "请检查往来单位查询及名称、编码权限");
        return types;
    }

    /** 校验分类与三级名称权限 -> 为接口来源核对应用授权。 */
    private boolean pathsVisible() {
        // 名称只能由可见的完整路径拼接。
        if (!granted("srm:directory:query") || !List.of("mainName", "firstName", "name").stream()
                .allMatch(f -> fields.canView("srmDirectory", f))) return false;
        RequestUtil.requireOpenRoute("GET /openapi/srm/directory/page");
        return true;
    }

    /** 校验等级来源 -> 仅返回可见的最终结论。 */
    private boolean gradesVisible() {
        if (!granted("srm:score:query") || !fields.canView("srmScore", "effectiveGrade")) return false;
        RequestUtil.requireOpenRoute("GET /openapi/srm/score/page");
        return true;
    }

    /** 获取可见档案 -> 对唯一授权身份增加条件，不拼接任意请求字段。 */
    private LambdaQueryWrapper<RelationEntity> visible(LambdaQueryWrapper<RelationEntity> wrapper, String keyword) {
        // 关键字查编码时同步复核该字段。
        var allowed = identities(StringUtils.isNotBlank(keyword));
        var identity = allowed.size() == 1 ? " AND a.archive_type = {0}" : " AND a.archive_type IN (1,2)";
        var sql = "SELECT 1 FROM partner_archive a WHERE a.deleted=0 AND a.id=partner_srm_relation.archive_id";
        wrapper.exists(sql + identity, allowed.size() == 1 ? allowed.toArray() : new Object[0]);
        if (StringUtils.isNotBlank(keyword)) {
            check(fields.canView(RESOURCE, "archiveId"), "无供方筛选权");
            wrapper.exists(sql + " AND (INSTR(a.name,{0})>0 OR INSTR(a.code,{0})>0)", keyword.strip());
        }
        return wrapper;
    }

    /** 专项筛选先验证目标字段 -> 不可见项拒绝参与分页计数。 */
    private void filter(String resource, String field, Object value) {
        if (value != null) check(fields.canView(resource, field), "无筛选字段查看权");
    }

    /** 独立登记组合和变更申请，同号记录须分别复核。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 主档与申请分别使用自身的动态字段资源。
        return Set.of(PageModule.srmRelation, PageModule.srmRelationChange);
    }

    /**
     * 校验来源与供方身份 -> 按原档范围批查组合或申请 -> 仅返回可见记录的真实主键。
     *
     * @param module 供货组合或供货组合申请
     * @param ids 引用入口已校验并去重的本地主键
     * @return 主档中可见的键，申请另受单据范围与本人待办限制
     * @throws BusinessException 来源不匹配或无可读的供方身份
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 空列表也要核验组合查询权、往来单位查询权及名称权，禁止退化为全表读取。
        check(module == PageModule.srmRelation || module == PageModule.srmRelationChange, "供货组合引用来源错误");
        if (ids.isEmpty()) {
            identities(false);
            return List.of();
        }
        if (module == PageModule.srmRelation) {
            // 与组合详情一致，过滤已删除往来单位及不可见的档案身份。
            var query = visible(Wrappers.lambdaQuery(RelationEntity.class), null)
                    .select(RelationEntity::getId).in(RelationEntity::getId, ids);
            return relations.selectList(query).stream().map(RelationEntity::getId).toList();
        }
        // 复用原申请详情的范围，未结节点只对当前受派人额外可见。
        var query = scope(Wrappers.lambdaQuery(RelationChangeEntity.class), false)
                .select(RelationChangeEntity::getId).in(RelationChangeEntity::getId, ids);
        return changes.selectList(query).stream().map(RelationChangeEntity::getId).toList();
    }

    /** 表头与授权条件 -> 业务范围和动态字段过滤 -> 分页填充关联值。 */
    @Override
    public PageResult<RelationVO> queryPage(RelationQueryDTO query) {
        // 标准台账不接受外部指定异常条件。
        return queryPage(query, false);
    }

    /** 复核异常处置与来源授权 -> 按原组合查询范围只列出失败记录。 */
    @Override
    public PageResult<RelationVO> queryScanIncidents(RelationQueryDTO query) {
        // 聚合接口不能替代应用对组合和评估任务本身的授权。
        check(granted("srm:incident:query") && granted("srm:review:query") && granted("srm:review:exceptions"),
                "无评估异常查看权");
        // 开放平台按同一应用逐项复核来源查询。
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/page");
        RequestUtil.requireOpenRoute("GET /openapi/srm/review/page");
        // 异常筛选与档案身份、字段权限和动态条件取交集。
        return queryPage(query, true);
    }

    /** 核对组合筛选和来源 -> 如为异常中心则追加失败条件 -> 分页后按权装配关联及扩展。 */
    private PageResult<RelationVO> queryPage(RelationQueryDTO query, boolean failedOnly) {
        log.info("供货组合 - 查询台账, page: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        // 不接收自由排序，表头只使用登记过的列。
        query.setSortItemList(null);
        filter(RESOURCE, "archiveId", query.getArchiveId());
        filter(RESOURCE, "categoryId", query.getCategoryId());
        filter(RESOURCE, "ownerId", query.getOwnerId());
        filter(RESOURCE, "enabled", query.getEnabled());
        filter(RESOURCE, "primaryFlag", query.getPrimaryFlag());
        filter(RESOURCE, "cooperationState", query.getCooperationState());
        filter(RESOURCE, "effectiveGrade", query.getEffectiveGrade());
        // 先校验组合自身属性，再对跨域筛选追加来源限制。
        var wrapper = visible(query.toWrapper(), query.getKeyword())
                .eq(query.getArchiveId() != null, RelationEntity::getArchiveId, query.getArchiveId())
                .eq(query.getCategoryId() != null, RelationEntity::getCategoryId, query.getCategoryId())
                .eq(query.getOwnerId() != null, RelationEntity::getOwnerId, query.getOwnerId())
                .eq(query.getEnabled() != null, RelationEntity::getEnabled, query.getEnabled())
                .eq(query.getPrimaryFlag() != null, RelationEntity::getPrimaryFlag, query.getPrimaryFlag())
                .eq(query.getCooperationState() != null, RelationEntity::getCooperationState, query.getCooperationState());
        if (query.getOwnerId() != null) {
            check(users.visibleNames(List.of(query.getOwnerId())).containsKey(query.getOwnerId()), "维护人不在可见范围");
        }
        if (query.getCategoryId() != null) check(pathsVisible(), "无分类筛选权");
        if (query.getEffectiveGrade() != null) {
            check(gradesVisible(), "无等级查看权");
            wrapper.exists("SELECT 1 FROM partner_srm_score s WHERE s.relation_id=partner_srm_relation.id AND s.effective_grade={0}", query.getEffectiveGrade());
        }
        if (query.getCenter() != null) {
            check(granted("srm:review:query") && fields.canView("srmReview", "center"), "无评估中心查看权");
            RequestUtil.requireOpenRoute("GET /openapi/srm/review/page");
            // 延用待办本人、接收人、获授权中心及配置异常的可见范围。
            var allowed = rules.canScore(query.getCenter(), RequestUtil.getRequestUserId());
            var exceptions = granted("srm:review:exceptions");
            wrapper.exists("SELECT 1 FROM partner_srm_review v WHERE v.relation_id=partner_srm_relation.id AND v.center={0} AND v.status='PENDING' "
                    + "AND (v.owner_id={1} OR v.receiver_id={1} OR {2}=1 OR ({3}=1 AND (v.receiver_id IS NULL OR v.notice_failed=1)))",
                    query.getCenter(), RequestUtil.getRequestUserId(), allowed, exceptions);
        }
        if (failedOnly) {
            // 只以最新补扫状态筛选，同一组合重复失败也只出现一行。
            wrapper.exists("SELECT 1 FROM partner_srm_review_scan f WHERE f.relation_id=partner_srm_relation.id AND f.failed=1");
        }
        // 数据库统一分页，禁止截取后再筛选。
        var page = relations.selectPage(PageUtil.<RelationEntity>convert2PageQuery(query), design.restrict(wrapper, RESOURCE, query.getExtensionFilter()));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按组合主键复核范围 -> 返回当前组合与扩展。 */
    @Override
    public RelationVO queryDetail(Long id) {
        return views(List.of(find(id)), true).get(0);
    }

    /** 档案过滤 -> 主项优先并保留已解除历史。 */
    @Override
    public List<RelationVO> queryArchive(Long archiveId) {
        filter(RESOURCE, "archiveId", archiveId);
        var wrapper = visible(Wrappers.lambdaQuery(RelationEntity.class), null)
                .eq(RelationEntity::getArchiveId, archiveId)
                .orderByDesc(RelationEntity::getEnabled, RelationEntity::getPrimaryFlag, RelationEntity::getId);
        return views(relations.selectList(wrapper), false);
    }

    /** 按主键收敛 -> 不存在和不可见使用相同错误。 */
    private RelationEntity find(Long id) {
        var row = relations.selectOne(visible(Wrappers.lambdaQuery(RelationEntity.class), null).eq(RelationEntity::getId, id));
        check(row != null, "组合不存在或无权访问");
        return row;
    }

    /** 批量读取来源 -> 核对人员与原字段权 -> 填入公司设计值。 */
    private List<RelationVO> views(List<RelationEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 名称与评分按主键映射，保持原列表次序。
        var refs = relations.references(rows.stream().map(RelationEntity::getId).toList()).stream()
                .collect(Collectors.toMap(RelationVO::getId, Function.identity()));
        var names = users.visibleNames(rows.stream().map(RelationEntity::getOwnerId).distinct().toList());
        var archivesById = archives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType)
                .in(PartnerArchiveEntity::getId, rows.stream().map(RelationEntity::getArchiveId).distinct().toList())
                .list().stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, PartnerArchiveEntity::getArchiveType));
        var paths = pathsVisible();
        var grades = gradesVisible();
        var result = BeanUtil.copyList(rows, RelationVO.class);
        var trial = rules.adminTrial();
        for (var row : result) {
            row.setAdminTrial(trial);
            // 资料失效时只留可追踪的组合，不猜测当前名称。
            var ref = refs.get(row.getId());
            var identity = archivesById.get(row.getArchiveId());
            if (ref != null && identity != null) {
                var source = identity == PartnerArchiveEnum.FACTORY_VALUE ? PartnerArchiveEnum.FACTORY : PartnerArchiveEnum.SUPPLIER;
                row.setArchiveName(ref.getArchiveName());
                if (fields.canView(source.getFieldResourceCode(), "code")) row.setArchiveCode(ref.getArchiveCode());
                if (paths) row.setCategoryPath(ref.getCategoryPath());
                if (grades) row.setEffectiveGrade(ref.getEffectiveGrade());
            }
            // 员工不可见时也不暴露可枚举的人员主键。
            row.setOwnerName(names.get(row.getOwnerId()));
            if (row.getOwnerName() == null) row.setOwnerId(null);
            if (!paths) row.setCategoryId(null);
        }
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 数据范围加本人明确分派任务 -> 限定可见主档。 */
    private LambdaQueryWrapper<RelationChangeEntity> scope(LambdaQueryWrapper<RelationChangeEntity> w, boolean mine) {
        // 校验主档查询权，避免通过归档绕开外部调用权限。
        var types = identities(false);
        var sql = "SELECT 1 FROM partner_archive a WHERE a.deleted=0 AND a.id=partner_srm_relation_change.archive_id";
        if (types.size() == 1) w.exists(sql + " AND a.archive_type={0}", types.get(0));
        else w.exists(sql + " AND a.archive_type IN (1,2)");
        var scope = scopes.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE);
        if (!mine && scope.kind() == ResolvedDataScope.Kind.ALL) return w;
        // 各范围均仅并入本人受派的未结节点，不开放其他历史。
        return w.and(g -> {
            g.eq(RelationChangeEntity::getApproverId, scope.userId()).eq(RelationChangeEntity::getStatus, RelationStatus.PENDING);
            if (!mine) {
                switch (scope.kind()) {
                    case SELF -> g.or().eq(RelationChangeEntity::getCreateBy, scope.userId());
                    case DEPARTMENTS -> g.or().in(RelationChangeEntity::getDepartmentId, scope.departmentIds());
                    case SELF_OR_DEPARTMENTS -> g.or().eq(RelationChangeEntity::getCreateBy, scope.userId())
                            .or().in(RelationChangeEntity::getDepartmentId, scope.departmentIds());
                    default -> { /* 无其他范围。 */ }
                }
            }
        });
    }

    /** 核对头字段 -> 追加本人待办或单据范围 -> 投影本页。 */
    @Override
    public PageResult<RelationChangeVO> queryChanges(RelationChangeQueryDTO query) {
        log.info("供货组合 - 查询变更凭证, page: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请检查分页参数");
        query.setSortItemList(null);
        filter(CHANGE, "archiveId", query.getArchiveId());
        filter(CHANGE, "relationId", query.getRelationId());
        filter(CHANGE, "action", query.getAction());
        filter(CHANGE, "status", query.getStatus());
        // 动态条件在数据库分页前与单据范围求交。
        var wrapper = scope(query.toWrapper(), Boolean.TRUE.equals(query.getMine()))
                .eq(query.getArchiveId() != null, RelationChangeEntity::getArchiveId, query.getArchiveId())
                .eq(query.getRelationId() != null, RelationChangeEntity::getRelationId, query.getRelationId())
                .eq(query.getAction() != null, RelationChangeEntity::getAction, query.getAction())
                .eq(query.getStatus() != null, RelationChangeEntity::getStatus, query.getStatus());
        var page = changes.selectPage(PageUtil.<RelationChangeEntity>convert2PageQuery(query), design.restrict(wrapper, CHANGE, query.getExtensionFilter()));
        return PageUtil.convert2PageResult(page, changeViews(page.getRecords(), false));
    }

    /** 按范围查单 -> 仅详情授权后返回附件名称。 */
    @Override
    public RelationChangeVO queryChange(Long id) {
        return changeViews(List.of(change(id, false)), true).get(0);
    }

    /** 读取可见单据 -> 审批时锁定最新节点。 */
    private RelationChangeEntity change(Long id, boolean lock) {
        var row = changes.selectOne(scope(Wrappers.lambdaQuery(RelationChangeEntity.class), false)
                .eq(RelationChangeEntity::getId, id).last(lock, "FOR UPDATE"));
        check(row != null, "申请不存在或无权访问");
        return row;
    }

    /**
     * 批量加载档案和人员名称 -> 开放调用按来源应用筛选在审档案，本地沿用已有范围 ->
     * 核对申请可见字段与节点权限 -> 裁剪路径及人员标识，授权详情附带附件 -> 填充动态值。
     *
     * @param rows 已核对记录范围的组合变更申请
     * @param detail 是否按详情权限读取附件与审计记录
     * @return 当前操作者可见的申请及可办理提示，空列表不查询关联资料
     * @throws BusinessException 关联资料的开放路由未授权时拒绝访问
     */
    private List<RelationChangeVO> changeViews(List<RelationChangeEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 人员和主档独立复核，旧申请路径以申请当时为准。
        var names = users.visibleNames(rows.stream().flatMap(r -> Stream.of(r.getPreviousOwnerId(), r.getTargetOwnerId(), r.getApproverId()))
                .filter(Objects::nonNull).distinct().toList());
        var companies = archives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                .in(PartnerArchiveEntity::getId, rows.stream().map(RelationChangeEntity::getArchiveId).distinct().toList())
                .list().stream().collect(Collectors.toMap(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName));
        var result = BeanUtil.copyList(rows, RelationChangeVO.class);
        var actor = RequestUtil.getRequestUserId();
        var trial = rules.adminTrial();
        // 动作仅在当前应用有办理权时可用，本地访问不额外查询来源。
        boolean open = PartnerArchiveService.isOpenRequest();
        var pendingArchives = open ? rows.stream().filter(row -> row.getStatus() == RelationStatus.PENDING)
                .map(RelationChangeEntity::getArchiveId).distinct().toList() : List.<Long>of();
        // 同一供方可能有多份待办，按当前页去重批查，不按行查来源。
        var actionable = pendingArchives.isEmpty() ? List.<Long>of()
                : relations.openDecisionArchives(pendingArchives, RequestUtil.getOpenAccount());
        // 仅当本页确有本人发起且待本人审批的状态单才读取矩阵，整页复用一次判断。
        var designated = !trial && rows.stream().anyMatch(item -> item.getAction() == RelationAction.STATE
                && item.getStatus() == RelationStatus.PENDING && actor.equals(item.getCreateBy()) && actor.equals(item.getApproverId()))
                && rules.relationSelf(actor);
        // 审批时须能核对路径及申请，并有权填写意见。批准时另行加锁复核资格，退回和驳回仍可清理失效申请。
        var paths = pathsVisible();
        // 同页的基础字段权一致，状态、接手人及替代分类按实际申请分别判断。
        var decisionFields = paths && fields.canEdit(CHANGE, "opinion")
                && fields.canView(CHANGE, "reason") && fields.canView(CHANGE, "categoryIds")
                && fields.canView(CHANGE, "action") && fields.canView(CHANGE, "archiveId");
        for (var row : result) {
            // 可操作标志不替代提交时的锁内节点校验。
            var pending = row.getStatus() == RelationStatus.PENDING && (!open || actionable.contains(row.getArchiveId()));
            var own = actor.equals(row.getCreateBy());
            row.setAdminTrial(trial && own && actor.equals(row.getApproverId()));
            // 在清除人员标识前按实际目标核对，避免提示无权核实申请内容的接手人办理。
            row.setCanDecide(pending && decisionFields && actor.equals(row.getApproverId()) && (!own || trial || designated && row.getAction() == RelationAction.STATE)
                    && (row.getTargetState() == null || fields.canView(CHANGE, "targetState"))
                    && (row.getTargetOwnerId() == null || fields.canView(CHANGE, "targetOwnerId"))
                    && (row.getReplacementId() == null || fields.canView(CHANGE, "replacementId") && fields.canView(RESOURCE, "primaryFlag"))
                    && granted(row.getAction() == RelationAction.TRANSFER ? "srm:relation:accept" : "srm:relation:approve"));
            row.setCanWithdraw(pending && actor.equals(row.getCreateBy()) && granted("srm:relation:withdraw"));
            row.setArchiveName(companies.get(row.getArchiveId()));
            if (!paths) {
                row.setCategoryPath(null);
                row.setCategoryIds(null);
                row.setReplacementPath(null);
            }
            row.setPreviousOwnerName(row.getPreviousOwnerId() == null ? null : names.get(row.getPreviousOwnerId()));
            row.setTargetOwnerName(row.getTargetOwnerId() == null ? null : names.get(row.getTargetOwnerId()));
            row.setApproverName(row.getApproverId() == null ? null : names.get(row.getApproverId()));
            row.setApproverId(null);
            row.setPreviousOwnerId(null);
            row.setTargetOwnerId(null);
            // 私有文件仅在授权详情中提供元数据，不下发对象键。
            if (detail && row.getAttachmentId() != null && fields.canView(CHANGE, "attachmentId")) {
                row.setAttachment(attachment(row.getAttachmentId(), false));
            }
        }
        users.fillAuditNames(result, CHANGE, detail);
        design.fill(CHANGE, result);
        return result;
    }

    /** 通用文件反查 -> 已经绑定的凭据必须随对应申请授权，不回落上传人规则。 */
    @Override
    public boolean checkFile(Long fileId) {
        // 仅未绑定的临时上传文件交回档案模块继续判断。
        if (!changes.exists(Wrappers.lambdaQuery(RelationChangeEntity.class).eq(RelationChangeEntity::getAttachmentId, fileId))) {
            return false;
        }
        RequestUtil.requireOpenRoute("GET /openapi/srm/relation/changes/{id}/attachment");
        check(fields.canView(CHANGE, "attachmentId") && changes.exists(scope(Wrappers.lambdaQuery(RelationChangeEntity.class), false)
                .eq(RelationChangeEntity::getAttachmentId, fileId)), "无权查看该申请附件");
        return true;
    }

    /** 按文件管理 ID 查有效元数据 -> 复核受保护路径及类型。 */
    private FileVO privateFile(Long id) {
        var list = files.getFileListByIds(List.of(id));
        check(list.size() == 1, "未找到有效凭据");
        var file = list.get(0);
        check(FileFolderTypeEnum.PARTNER_ARCHIVE.equalsValue(file.getFolderType())
                && FileFolderTypeEnum.isPartnerArchiveKey(file.getFileKey()), "须使用往来单位私有凭据");
        check(StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "pdf"), "附件须为 JPG、PNG 或 PDF");
        return file;
    }

    /** 确认私有目录 -> 新申请校验上传者，授权详情仅返回文件名称和类型。 */
    private FileVO attachment(Long id, boolean addition) {
        var file = privateFile(id);
        if (addition) {
            // 主档公用文件锁可阻止同一个私有凭据被不同业务重复占用。
            archives.verifyBinding(id, null, PartnerArchiveService.FIELD_IMAGE_FILE_ID_1);
            check(granted("support:file:upload") && Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId()), "请重新上传本人凭据");
            return null;
        }
        // 单独组装受控文件预览模型，禁止元数据携带可用于其他入口的对象键。
        var preview = new FileVO();
        preview.setId(id);
        preview.setFileName(file.getFileName());
        preview.setFileType(file.getFileType());
        return preview;
    }

    /** 复核申请和文件字段 -> 只打开已登记文件 -> 输出无缓存内容流。 */
    @Override
    public void readAttachment(Long id, HttpServletResponse response) throws IOException {
        RequestUtil.verifyCurrentSession();
        var row = change(id, false);
        check(row.getAttachmentId() != null && fields.canView(CHANGE, "attachmentId"), "无权查看该附件");
        var file = privateFile(row.getAttachmentId());
        var ext = file.getFileType().toLowerCase(Locale.ROOT);
        // 业务权限按次校验，禁止将存储路径或公开链接提供给客户端。
        try (var stream = storage.openStream(file.getFileKey())) {
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setContentType("pdf".equals(ext) ? "application/pdf" : ("png".equals(ext) ? "image/png" : "image/jpeg"));
            stream.transferTo(response.getOutputStream());
        }
    }

    /** 监管影响查看权 -> 按组合查引用类型，不返回来源业务数据。 */
    @Override
    public RelationChangeVO queryImpact(Long id) {
        check(fields.canView(CHANGE, "impact"), "无影响查看权");
        var result = new RelationChangeVO();
        result.setImpact(impact(find(id).getId()));
        return result;
    }

    /** 读取主供物料、在途、评分 -> 无命中时显示核对口径。 */
    private String impact(Long id) {
        return StringUtils.defaultIfBlank(relations.impact(id), "未发现主供物料、未结采购或在审评分");
    }

    /**
     * 识别开放入口并校验应用身份 -> 锁定同源档案 -> 组合生效时复核资格，清理申请只验归属。
     *
     * @param id 往来单位档案主键
     * @param requireActive 初始化、变更与批准需要有效资格，原申请退回、拒绝和撤回不需要
     * @return 已锁定的准入资料
     * @throws BusinessException 开放身份缺失、档案不匹配或生效所需资格失效时抛出
     */
    private ProfileEntity profile(Long id, boolean requireActive) {
        // 委托员工可以相同，来源只能按网关认证的应用专属账号区分。
        var account = RequestUtil.getOpenAccount();
        // 账号缺失的开放调用不得降级到本地维护分支。
        check(account != null || !PartnerArchiveService.isOpenRequest(), "应用身份不可用");
        // 本地编辑保留历史来源标记，应用编辑须在同一档案锁内核对实际绑定。
        var profile = relations.lockProfile(id, account, requireActive);
        // 避免向无权查看原档状态的用户披露来源信息。
        check(profile != null, "请核实供方准入、启用状态及供货资格");
        return profile;
    }

    /** 同档主项唯一 -> 有异常立即阻止写入，不自动修复历史。 */
    static RelationEntity primary(List<RelationEntity> rows) {
        var selected = rows.stream().filter(r -> r.getEnabled() && r.getPrimaryFlag()).toList();
        check(selected.size() == 1, "每份有效档案必须且只能有一个主要分类");
        return selected.get(0);
    }

    /** 组合顺序加锁 -> 对当前读使用一致的源版本。 */
    private List<RelationEntity> locked(Long id) {
        return relations.selectList(Wrappers.lambdaQuery(RelationEntity.class)
                .eq(RelationEntity::getArchiveId, id).orderByAsc(RelationEntity::getId).last("FOR UPDATE"));
    }

    /** 从锁定列表精确匹配 -> 版本不一致或归属不同则拒绝。 */
    static RelationEntity member(List<RelationEntity> rows, Long id, Integer version) {
        var row = rows.stream().filter(r -> r.getId().equals(id)).findFirst().orElse(null);
        check(row != null && (version == null || version.equals(row.getVersion())), CONFLICT);
        return row;
    }

    /** 分类按准入类型求交 -> 仅新增或恢复要求当前可用 -> 保存申请时路径。 */
    private String path(ProfileEntity profile, List<Long> ids, boolean active) {
        check(ids != null && !ids.isEmpty() && new HashSet<>(ids).size() == ids.size(), "请选择不重复的供货分类");
        // 使用规范主类和主档身份，严禁按二级名称猜测类型。
        var categories = relations.categories(ids);
        check(categories.size() == ids.size(), "供货分类不存在");
        for (var row : categories) {
            check(!active || row.getEnabled(), "停用分类不能新选");
            check(matches(profile.getSupplyType(), row.getMainName()), "分类与准入供货类型不符");
        }
        return categories.stream().map(c -> String.join(" / ", c.getMainName(), c.getFirstName(), c.getName()))
                .collect(Collectors.joining("、"));
    }

    /** 先判定身份 -> 对全部供应类别仅允许面料或辅料。 */
    static boolean matches(String supply, String main) {
        return switch (supply) {
            case "FABRIC" -> SrmMainEnum.FABRIC.getValue().equals(main);
            case "TRIM" -> SrmMainEnum.ACCESSORY.getValue().equals(main);
            case "BOTH" -> SrmMainEnum.FABRIC.getValue().equals(main) || SrmMainEnum.ACCESSORY.getValue().equals(main);
            case "FACTORY" -> SrmMainEnum.FACTORY.getValue().equals(main);
            default -> false;
        };
    }

    /** 复核首批分类及唯一主要 -> 生成全部关系 -> 业务事件与准入同时提交。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initialize(Long archiveId, List<Long> categoryIds, Long primaryCategoryId, Long ownerId) {
        log.info("供货组合 - 准入初始化, archiveId: {}", archiveId);
        // 外部准入首次提交和管理端关联准入都核对有效供货范围。
        var source = profile(archiveId, true);
        check(locked(archiveId).isEmpty(), "该档案已有组合，请使用追加或恢复");
        path(source, categoryIds, true);
        check(categoryIds.contains(primaryCategoryId) && Objects.equals(source.getOwnerId(), ownerId), "请指定唯一主要分类和维护人");
        add(source, categoryIds, primaryCategoryId);
    }

    /**
     * 资料变更归档时对照完整分类快照，仅增减或调整主次，原组合评分、状态和维护人随原主键保留。
     * 执行流程：锁主档和组合 -> 校验版本、权限及在审变更 -> 先释放原主要再切换或新增 ->
     * 确认唯一主要后按实际启停变化发布事件，任一步失败回滚整个归档。
     * @param archiveId 往来单位
     * @param categoryIds 归档后的有效分类
     * @param primaryCategoryId 唯一主要分类
     * @param ownerId 新增分类的维护人
     * @param versions 编辑前全量组合版本，键为分类主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void changeCategories(Long archiveId, List<Long> categoryIds, Long primaryCategoryId, Long ownerId, Map<Long, Integer> versions) {
        log.info("供货组合 - 资料变更调整分类, archiveId: {}", archiveId);
        check(granted(QUERY) && pathsVisible() && fields.canView("srmDirectory", "enabled")
                && List.of("archiveId", "categoryId", "primaryFlag", "enabled").stream().allMatch(key -> fields.canView(RESOURCE, key)),
                "请检查供货组合及分类目录查看权");
        var source = writable(archiveId);
        var rows = locked(archiveId);
        var original = primary(rows);
        check(Objects.equals(source.getOwnerId(), ownerId), "档案维护人已变化，请刷新");
        checkVersions(rows, versions);
        path(source, categoryIds, true);
        check(categoryIds.contains(primaryCategoryId), "请指定唯一主要分类");
        var selected = new HashSet<>(categoryIds);
        var additions = categoryIds.stream().filter(id -> !versions.containsKey(id)).toList();
        // 在审申请已固化组合版本和主要分类，禁止资料变更破坏其审批依据。
        var pending = changes.selectList(Wrappers.lambdaQuery(RelationChangeEntity.class)
                .eq(RelationChangeEntity::getArchiveId, archiveId)
                .eq(RelationChangeEntity::getStatus, RelationStatus.PENDING).last("FOR UPDATE"));
        if (!additions.isEmpty()) {
            requireCategoryAction(RelationAction.ADD, "categoryId", "addition");
            check(pending.stream().noneMatch(p -> p.getAction() == RelationAction.ADD), "已有追加分类申请在审");
        }
        if (!original.getCategoryId().equals(primaryCategoryId)) {
            requireCategoryAction(RelationAction.PRIMARY, "primaryFlag", "primary");
            check(pending.stream().noneMatch(p -> p.getAction() == RelationAction.PRIMARY || p.getReplacementId() != null),
                    "主要分类已有在审变更");
        }
        // 原主项先写，避免直接换主时撞上每档唯一主要分类的索引。
        var changed = new ArrayList<RelationEntity>();
        rows.sort(Comparator.comparing(RelationEntity::getPrimaryFlag).reversed());
        for (var row : rows) {
            boolean enabled = selected.contains(row.getCategoryId());
            boolean primary = row.getCategoryId().equals(primaryCategoryId);
            if (row.getEnabled() == enabled && row.getPrimaryFlag() == primary) continue;
            check(pending.stream().noneMatch(p -> row.getId().equals(p.getRelationId()) || row.getId().equals(p.getReplacementId())),
                    "组合已有在审变更");
            var wasEnabled = row.getEnabled();
            if (wasEnabled != enabled) {
                if (enabled) {
                    requireCategoryAction(RelationAction.RESTORE, "enabled", "restoration");
                    check(active(row.getOwnerId()), "原维护人已失效，请先核实维护人");
                } else {
                    requireCategoryAction(RelationAction.REMOVE, "enabled", "removal");
                    check(StringUtils.isBlank(relations.impact(row.getId())), "仍有未结业务或物料引用，不能解除");
                }
                row.setEnabled(enabled);
                row.setRemovedTime(enabled ? null : DateUtil.now());
                changed.add(row);
            }
            row.setPrimaryFlag(primary);
            persist(row, row.getCooperationState(), wasEnabled);
        }
        // 新分类通过原准入入口初始化，已有分类只刷新启停关联，不二次初始化。
        if (!additions.isEmpty()) add(source, additions, primaryCategoryId);
        else primary(locked(archiveId));
        for (var row : changed) {
            publish(row, row.getEnabled() ? RelationAction.RESTORE : RelationAction.REMOVE, row.getCooperationState());
        }
    }

    /**
     * 执行流程：以分类主键还原完整快照 -> 比较包含解除记录的版本，缺失或过期则拒绝。
     * @param rows 同档全部组合
     * @param versions 原组合版本
     */
    static void checkVersions(List<RelationEntity> rows, Map<Long, Integer> versions) {
        check(rows.stream().collect(Collectors.toMap(RelationEntity::getCategoryId, RelationEntity::getVersion)).equals(versions), CONFLICT);
    }

    /**
     * 执行流程：核对资料变更涉及的组合操作 -> 校验原组合字段及外部应用独立授权，缺权拒绝归档。
     * @param action 组合操作
     * @param field 受影响的组合字段
     * @param path 既有组合操作路由后缀
     */
    private void requireCategoryAction(RelationAction action, String field, String path) {
        check(granted("srm:relation:" + action.getPermission()), "缺少对应供货分类变更权限");
        fields.requireEdit(RESOURCE, field);
        RequestUtil.requireOpenRoute("POST /openapi/srm/relation/changes/" + path);
    }

    /** 检查有效维护人 -> 整组落库再校验唯一主项 -> 同事务逐条生成初始分和首评。 */
    private void add(ProfileEntity profile, List<Long> ids, Long primary) {
        check(active(profile.getOwnerId()), "缺少有效维护人");
        var now = DateUtil.now();
        var created = new ArrayList<RelationEntity>();
        for (var id : ids) {
            // 每个组合在各自版本内独立计算，严禁从主要分类复制分数。
            var row = new RelationEntity();
            row.setArchiveId(profile.getArchiveId());
            row.setCategoryId(id);
            row.setOwnerId(profile.getOwnerId());
            row.setEnabled(true);
            row.setPrimaryFlag(id.equals(primary));
            row.setCooperationState(CooperationState.FORMAL);
            row.setFormalRound(1);
            row.setFormalTime(now);
            row.setStateTime(now);
            row.setVersion(0);
            design.validateRequired(RESOURCE, row, null);
            check(relations.insert(row) == 1, CONFLICT);
            design.save(RESOURCE, row.getId(), null, true);
            created.add(row);
        }
        // 验证整档完成后再通知，避免次要分类先写入时被误判缺主项。
        primary(locked(profile.getArchiveId()));
        for (var row : created) publish(row, RelationAction.ADD, null);
    }

    /** 仅在授权操作内检查有效用户 -> 离职、删除不允许接手。 */
    private boolean active(Long id) {
        if (id == null) return false;
        var user = users.getById(id);
        return user != null && Boolean.FALSE.equals(user.getDisabledFlag());
    }

    /** 核对专用写入权限 -> 锁定来源后读取最新已提交的跨域引用 -> 确认审批路由 -> 同事务创建申请或生效。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RELATION_CHANGE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "提交供货组合变更")
    public String create(RelationChangeAddDTO input, RelationAction action) {
        log.info("供货组合 - 提交变更, archiveId: {}", input.getArchiveId());
        check(action == input.getAction() && granted("srm:relation:" + action.getPermission()), "操作与入口权限不符");
        validateShape(input);
        check(pathsVisible() && fields.canView(RESOURCE, "archiveId") && fields.canView(RESOURCE, "categoryId"), "缺少供方或分类查看权");
        var scope = scopes.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE);
        var departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(departmentId != null && scope.kind() != ResolvedDataScope.Kind.NONE
                && (scope.kind() != ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(departmentId)), "无本人部门申请权限");
        // 在同一档案锁内校验当前主次、原状态和维护人，拒绝使用前端原值。
        var source = writable(input.getArchiveId());
        var rows = locked(source.getArchiveId());
        var current = primary(rows);
        var row = BeanUtil.copy(input, RelationChangeEntity.class);
        row.setRelationVersion(input.getVersion());
        row.setVersion(0);
        row.setDepartmentId(departmentId);
        row.setPrimaryId(current.getId());
        row.setPrimaryVersion(current.getVersion());
        row.setCreateBy(RequestUtil.getRequestUserId());
        row.setStage(0);
        // 防止越权修改专用字段。
        fields.requireEdit(RESOURCE, switch (action) {
            case ADD -> "categoryId";
            case PRIMARY -> "primaryFlag";
            case STATE -> "cooperationState";
            case TRANSFER -> "ownerId";
            case REMOVE, RESTORE -> "enabled";
        });
        if (action == RelationAction.STATE && input.getReplacementId() != null) {
            // 同单切主要求额外的切主操作、组合字段以及应用路由授权，不能只凭状态操作变更主次。
            requireCategoryAction(RelationAction.PRIMARY, "primaryFlag", "primary");
            fields.requireEdit("srmRelationChangeCreate", "replacementId");
        }
        // 在相同档案锁内检查重复提交，避免双击生成两份凭证。
        var pending = changes.selectList(Wrappers.lambdaQuery(RelationChangeEntity.class)
                .eq(RelationChangeEntity::getArchiveId, input.getArchiveId())
                .eq(RelationChangeEntity::getStatus, RelationStatus.PENDING).last("FOR UPDATE"));
        for (var existing : pending) {
            if (sameRequest(existing, input)) return existing.getId().toString();
            check(!conflicts(existing, input)
                    && !(existing.getReplacementId() != null && Objects.equals(existing.getPrimaryId(), input.getRelationId()))
                    && !(input.getReplacementId() != null && current.getId().equals(existing.getRelationId())), "组合或主次关系已有在审变更");
        }
        if (input.getAttachmentId() != null) attachment(input.getAttachmentId(), true);
        if (action == RelationAction.ADD) {
            check(fields.canView("srmDirectory", "enabled"), "请检查目录启用状态查看权");
            row.setImpact("追加分类，原组合评分保留");
        } else {
            check(fields.canView(RESOURCE, "enabled"), "无法核对关联状态");
            var target = member(rows, input.getRelationId(), input.getVersion());
            row.setCategoryIds(List.of(target.getCategoryId()));
            row.setPreviousOwnerId(target.getOwnerId());
            row.setPreviousState(target.getCooperationState());
            row.setImpact(impact(target.getId()));
            if (action == RelationAction.REMOVE) {
                check(fields.canView(RESOURCE, "primaryFlag"), "无法核对主次关系");
                if (target.getPrimaryFlag()) fields.requireEdit(RESOURCE, "primaryFlag");
            }
            if (action == RelationAction.TRANSFER) {
                check(granted("system:user:query"), "无员工查询权限");
                check(users.visibleNames(List.of(input.getTargetOwnerId())).containsKey(input.getTargetOwnerId()), "接手人不在可见员工范围");
                if (!row.getCreateBy().equals(target.getOwnerId())) {
                    check(granted("srm:relation:delegate") && (rules.adminTrial() || !active(target.getOwnerId())),
                            "在职维护人须本人发起交接，离职代发需主管权限");
                }
            }
        }
        validateSource(row, source, rows, false);
        // 审批路线固化，审批时再次核对，避免无负责人时悄然跳审。
        var route = route(row);
        row.setRoute(route);
        row.setStatus(route.isEmpty() ? RelationStatus.APPROVED : RelationStatus.PENDING);
        if (!route.isEmpty()) row.setApproverId(route.get(0));
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.SRM_RELATION_CHANGE));
        design.validateRequired(CHANGE, row, null);
        RequestUtil.verifyCurrentSession();
        check(changes.insert(row) == 1, CONFLICT);
        design.save(CHANGE, row.getId(), input.getExtensions(), true);
        if (route.isEmpty()) apply(row, source, rows);
        return row.getId().toString();
    }

    /** 校验互斥入参 -> 拒绝用同一 DTO 夹带其他动作的目标值。 */
    static void validateShape(RelationChangeAddDTO input) {
        var action = input.getAction();
        var add = action == RelationAction.ADD;
        check(add == (input.getCategoryIds() != null) && add == (input.getRelationId() == null)
                && add == (input.getVersion() == null), "追加须选择分类，其他操作须指定组合及原版本");
        check((action == RelationAction.STATE) == (input.getTargetState() != null), "请核对目标合作状态");
        check((action == RelationAction.TRANSFER) == (input.getTargetOwnerId() != null), "请核对接手人");
        check(action == RelationAction.REMOVE || input.getReplacementId() == null
                || action == RelationAction.STATE && input.getReplacementId().equals(input.getRelationId()), "状态变更只可将当前组合设为主要分类");
    }

    /** 明确原业务键和输入 -> 仅返回本人同一未结申请。 */
    private static boolean sameRequest(RelationChangeEntity old, RelationChangeAddDTO input) {
        return Objects.equals(old.getCreateBy(), RequestUtil.getRequestUserId()) && old.getAction() == input.getAction()
                && Objects.equals(old.getRelationId(), input.getRelationId()) && Objects.equals(old.getRelationVersion(), input.getVersion())
                && (input.getAction() != RelationAction.ADD || Objects.equals(old.getCategoryIds(), input.getCategoryIds()))
                && Objects.equals(old.getReplacementId(), input.getReplacementId())
                && Objects.equals(old.getTargetState(), input.getTargetState()) && Objects.equals(old.getTargetOwnerId(), input.getTargetOwnerId())
                && Objects.equals(old.getReason(), input.getReason()) && Objects.equals(old.getAttachmentId(), input.getAttachmentId())
                && (input.getExtensions() == null || input.getExtensions().isEmpty());
    }

    /** 检查同组合或主次冲突 -> 不同类别的状态和交接可独立办理。 */
    static boolean conflicts(RelationChangeEntity old, RelationChangeAddDTO input) {
        if (old.getRelationId() == null || input.getRelationId() == null) return Objects.equals(old.getRelationId(), input.getRelationId());
        return old.getRelationId().equals(input.getRelationId()) || old.getRelationId().equals(input.getReplacementId())
                || input.getRelationId().equals(old.getReplacementId())
                || (old.getAction() == RelationAction.PRIMARY || old.getReplacementId() != null)
                && (input.getAction() == RelationAction.PRIMARY || input.getReplacementId() != null);
    }

    /**
     * 校验供方查询权限与身份 -> 供应商按物料资格锁定，加工厂沿用原引用条件 -> 复核来源应用归属及准入。
     *
     * @param id 待修改组合所属的档案主键
     * @return 当前可维护的准入资料
     * @throws BusinessException 供方无权访问、档案停用或不符合当前入口的核准范围时抛出
     */
    private ProfileEntity writable(Long id) {
        // 档案类型仅取自数据库，避免通过调用方自报身份切换引用条件。
        var archive = archives.getById(id);
        // 同时核对组合查询、原档查询和可见字段。
        check(archive != null && identities(false).contains(archive.getArchiveType()), "档案不存在或无权访问");
        // 供货分类可用于物料维护，不能在这里额外要求已取得采购资格。
        var type = archive.getArchiveType() == PartnerArchiveEnum.SUPPLIER_VALUE
                ? PartnerArchiveEnum.SUPPLIER : PartnerArchiveEnum.FACTORY;
        if (type == PartnerArchiveEnum.SUPPLIER) {
            // 本地与来源应用均只维护供货组合。复用物料资格检查，禁止仅展示、暂停和撤回。
            archives.referenceMaterialSupplier(id);
        } else {
            // 加工厂沿用原档案身份、扩展和启用检查。
            archives.referenceName(type, id);
        }
        // 物料资格不代表归属。继续锁定准入资料，核对应用专属账号、档案身份及清退状态。
        return profile(id, true);
    }

    /** 重新检查分类、原组合和未结业务 -> 审批必须与送审时路径和替代项一致。 */
    private void validateSource(RelationChangeEntity row, ProfileEntity source, List<RelationEntity> rows, boolean approval) {
        var action = row.getAction();
        var promote = action == RelationAction.STATE && row.getReplacementId() != null;
        var path = path(source, row.getCategoryIds(), promote || action == RelationAction.ADD || action == RelationAction.RESTORE || action == RelationAction.PRIMARY);
        check(!approval || path.equals(row.getCategoryPath()), "供货路径已变更，请重新发起");
        row.setCategoryPath(path);
        if (action == RelationAction.ADD) {
            check(rows.stream().noneMatch(r -> row.getCategoryIds().contains(r.getCategoryId())), "分类已存在，已解除的分类须确认历史后恢复");
            return;
        }
        var target = member(rows, row.getRelationId(), row.getRelationVersion());
        check(target.getEnabled() != (action == RelationAction.RESTORE), "请检查组合是否有效");
        if (action == RelationAction.PRIMARY || row.getReplacementId() != null) {
            check(member(rows, row.getPrimaryId(), row.getPrimaryVersion()).getPrimaryFlag(), CONFLICT);
        }
        switch (action) {
            case PRIMARY -> check(!target.getPrimaryFlag(), "该分类已是主要分类");
            case STATE -> {
                check(promote || target.getCooperationState() != row.getTargetState(), "目标状态与现状相同");
                if (promote) {
                    // 申请和审批均按目标版本、原主项版本及路径复查，不允许提审后替换组合。
                    check(target.getId().equals(row.getReplacementId()) && !target.getPrimaryFlag(), "仅有效的其他分类可同时转为主要分类");
                    check(!approval || path.equals(row.getReplacementPath()), CONFLICT);
                    row.setReplacementPath(path);
                }
            }
            case REMOVE -> {
                check(StringUtils.isBlank(relations.impact(target.getId())), "仍有未结业务或物料引用，不能解除");
                check(target.getPrimaryFlag() == (row.getReplacementId() != null), "解除主要分类时必须同时指定有效替代项");
                if (target.getPrimaryFlag()) {
                    var replacement = member(rows, row.getReplacementId(), null);
                    check(!replacement.getPrimaryFlag() && replacement.getEnabled(), "替代分类必须为同档有效的其他分类");
                    var replacementPath = path(source, List.of(replacement.getCategoryId()), true);
                    check(!approval || replacementPath.equals(row.getReplacementPath()), CONFLICT);
                    row.setReplacementPath(replacementPath);
                }
            }
            case RESTORE -> check(active(target.getOwnerId()), "原维护人已失效，请先核实维护人");
            case TRANSFER -> {
                check(!target.getOwnerId().equals(row.getTargetOwnerId()) && active(row.getTargetOwnerId()), "请指定其他有效维护人");
                check(row.getCreateBy().equals(target.getOwnerId()) || !active(target.getOwnerId())
                                || ownTrial(row) && granted("srm:relation:delegate"), "维护人已恢复在职，请本人交接");
            }
            default -> check(false, "未支持的组合操作");
        }
    }

    /**
     * 执行流程：核对当前管理员和发起人 -> 仅允许新申请或已固化为本人办理的单节点演练，历史正常单保持原路由。
     * @param row 待提交或待审批的申请
     * @return 本人可在开发环境办理演练时为真，身份变化时返回假
     */
    private boolean ownTrial(RelationChangeEntity row) {
        var actor = RequestUtil.getRequestUserId();
        return actor != null && actor.equals(row.getCreateBy()) && rules.adminTrial()
                && (row.getRoute() == null || List.of(actor).equals(row.getRoute()));
    }

    /**
     * 执行流程：05 分类资料直接归档 -> 12 由新任确认，10 由直接上级或矩阵指定人本人审批 ->
     * 开发演练将节点指派给本人，旧单保留原节点数，审批人失效或重复则拒绝。
     * @param row 新申请或已锁定的在审申请
     * @return 有序审批人，空列表表示无需额外审批
     */
    List<Long> route(RelationChangeEntity row) {
        var actor = row.getCreateBy();
        if (row.getAction() == RelationAction.TRANSFER) {
            var trial = ownTrial(row);
            check((trial || !actor.equals(row.getTargetOwnerId())) && active(row.getTargetOwnerId()), "接手人已失效或构成自审");
            return List.of(trial ? actor : row.getTargetOwnerId());
        }
        if (row.getAction() != RelationAction.STATE && row.getRoute() == null) return List.of();
        if (row.getAction() == RelationAction.STATE && (row.getRoute() == null || row.getRoute().size() == 1)) {
            // 发起时维护人取自锁定的组合。升级前已送审的单据不追加入场限制，仍校验组合版本。
            var trial = ownTrial(row);
            if (row.getRoute() == null) check(trial || actor.equals(row.getPreviousOwnerId()), "仅当前分类维护人可发起合作状态变更");
            // 只有矩阵明确指定的两位负责人，或开发库本人的演练单可以自审。
            return List.of(trial ? actor : rules.relationApprover(actor));
        }
        // 泛微 10 的双总监网关不在连通路径上，仅保留升级前已经送审的三节点申请。
        var route = new ArrayList<Long>();
        route.add(rules.manager(actor));
        if (row.getAction() == RelationAction.STATE && row.getRoute() != null && row.getRoute().size() == 3) {
            route.addAll(rules.directors(actor));
        }
        check(!route.contains(actor) && new HashSet<>(route).size() == route.size(), "审批节点重复或构成自审");
        return route;
    }

    /** 校验接手与审核入口 -> 锁定当前节点并复查等锁期间已提交的引用 -> 记录意见并推进或生效。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RELATION_CHANGE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审批供货组合变更")
    public void decide(RelationChangeUpdateDTO input, boolean acceptance) {
        log.info("供货组合 - 审批, id: {}", input.getId());
        fields.requireEdit(CHANGE, "opinion");
        check(input.getDecision() == RelationStatus.APPROVED || input.getDecision() == RelationStatus.RETURNED
                || input.getDecision() == RelationStatus.REJECTED, "审批结论无效");
        check(StringUtils.isNotBlank(input.getOpinion()), "请填写审批意见");
        check(granted(acceptance ? "srm:relation:accept" : "srm:relation:approve"), "无节点办理权");
        // 按档案、组合、申请的顺序锁定。批准才要求来源仍在用，驳回可清理失效申请。
        var before = change(input.getId(), false);
        check(acceptance == (before.getAction() == RelationAction.TRANSFER), "审批入口错误");
        var source = input.getDecision() == RelationStatus.APPROVED ? writable(before.getArchiveId()) : null;
        // 退回或拒绝不会修改组合，但应用也不能借同一代办员工处理其他来源的节点。
        if (source == null && PartnerArchiveService.isOpenRequest()) {
            // 只核对原档归属，已停用、暂停合作的申请仍允许原应用收尾。
            profile(before.getArchiveId(), false);
        }
        var rows = source == null ? List.<RelationEntity>of() : locked(source.getArchiveId());
        var row = change(input.getId(), true);
        if (replayed(input, row)) return;
        check(RequestUtil.getRequestUserId().equals(row.getApproverId()), "非当前审批人");
        // 不直接按发起人排除自审。重算当前矩阵，确保只有指定负责人和本人演练能走本人节点。
        check(route(row).equals(row.getRoute()) && row.getStage() >= 0 && row.getStage() < row.getRoute().size()
                && row.getApproverId().equals(row.getRoute().get(row.getStage())), "审批路线已变化，请撤回重提");
        // 避免无权查看目标的人在旧界面盲审。
        check(pathsVisible() && fields.canView(CHANGE, "reason") && fields.canView(CHANGE, "categoryIds")
                && fields.canView(CHANGE, "action") && fields.canView(CHANGE, "archiveId"), "请核实申请资料查看权");
        if (row.getTargetState() != null) check(fields.canView(CHANGE, "targetState"), "无目标状态查看权");
        if (row.getReplacementId() != null) {
            check(fields.canView(CHANGE, "replacementId") && fields.canView(RESOURCE, "primaryFlag"), "请核实替代主要分类及分类属性查看权");
        }
        if (row.getTargetOwnerId() != null) check(fields.canView(CHANGE, "targetOwnerId"), "无接手人查看权");
        if (source != null) validateSource(row, source, rows, true);
        // 通过时先判断是否还有后续节点。最后一个节点才真正更新组合。
        var complete = source != null && row.getStage() + 1 == row.getRoute().size();
        var next = source != null && !complete ? row.getRoute().get(row.getStage() + 1) : null;
        advance(input, row, next);
        if (complete) apply(row, source, rows);
    }

    /** 锁定本人原单 -> 仅撤回待审节点，原组合不变。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RELATION_CHANGE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤回供货组合变更")
    public void withdraw(RelationChangeUpdateDTO input) {
        log.info("供货组合 - 撤回, id: {}", input.getId());
        // 开放应用先按可见申请定位原档，保持先档案后申请的统一加锁顺序。
        if (PartnerArchiveService.isOpenRequest()) {
            // 允许发起人撤回失效申请，仍须匹配供方来源应用。
            profile(change(input.getId(), false).getArchiveId(), false);
        }
        // 锁定申请的最新状态，继续核对发起人与节点版本。
        var row = change(input.getId(), true);
        check(granted("srm:relation:withdraw") && RequestUtil.getRequestUserId().equals(row.getCreateBy()), "仅发起人可撤回");
        check(input.getDecision() == null && input.getOpinion() == null, "撤回不能附带审批内容");
        input.setDecision(RelationStatus.WITHDRAWN);
        if (!replayed(input, row)) advance(input, row, null);
    }

    /** 原节点已推进时核对历史人、版本、意见和结论 -> 同一处理直接返回，其他重放阻断。 */
    private boolean replayed(RelationChangeUpdateDTO input, RelationChangeEntity row) {
        if (row.getVersion().equals(input.getVersion()) && row.getStatus() == RelationStatus.PENDING) return false;
        var old = decisions.selectOne(Wrappers.lambdaQuery(RelationDecisionEntity.class)
                .eq(RelationDecisionEntity::getChangeId, input.getId())
                .eq(RelationDecisionEntity::getStage, input.getVersion()));
        check(old != null && old.getCreateBy().equals(RequestUtil.getRequestUserId())
                && old.getDecision() == input.getDecision() && Objects.equals(old.getOpinion(), input.getOpinion()), CONFLICT);
        return true;
    }

    /** 校验在审前置状态和处理人 -> 推进节点 -> 记录不可覆盖的原始意见。 */
    private void advance(RelationChangeUpdateDTO input, RelationChangeEntity row, Long next) {
        RequestUtil.verifyCurrentSession();
        var update = Wrappers.lambdaUpdate(RelationChangeEntity.class)
                .eq(RelationChangeEntity::getId, row.getId())
                .eq(RelationChangeEntity::getStatus, RelationStatus.PENDING)
                .eq(RelationChangeEntity::getStage, row.getStage())
                .eq(RelationChangeEntity::getVersion, input.getVersion())
                .set(RelationChangeEntity::getStatus, next == null ? input.getDecision() : RelationStatus.PENDING)
                .set(RelationChangeEntity::getStage, row.getStage() + 1)
                .set(RelationChangeEntity::getApproverId, next == null ? row.getApproverId() : next)
                .set(RelationChangeEntity::getOpinion, input.getOpinion())
                .set(RelationChangeEntity::getVersion, row.getVersion() + 1);
        // 受派任务与申请人撤回分别约束，不能只依赖列表权限。
        if (input.getDecision() == RelationStatus.WITHDRAWN) update.eq(RelationChangeEntity::getCreateBy, RequestUtil.getRequestUserId());
        else update.eq(RelationChangeEntity::getApproverId, RequestUtil.getRequestUserId());
        check(changes.update(new RelationChangeEntity(), update) == 1, CONFLICT);
        var decision = new RelationDecisionEntity();
        decision.setChangeId(row.getId());
        decision.setDecision(input.getDecision());
        decision.setOpinion(input.getOpinion());
        decision.setStage(row.getStage());
        check(decisions.insert(decision) == 1, CONFLICT);
    }

    /** 归档生效，先释放原主项 -> 按条件写入目标 -> 恰一主项后通知评分与评估。 */
    private void apply(RelationChangeEntity change, ProfileEntity source, List<RelationEntity> rows) {
        var action = change.getAction();
        if (action == RelationAction.ADD) {
            add(source, change.getCategoryIds(), null);
            return;
        }
        var row = member(rows, change.getRelationId(), change.getRelationVersion());
        var previous = row.getCooperationState();
        switch (action) {
            case PRIMARY, STATE -> {
                if (action == RelationAction.STATE && previous != change.getTargetState()) transition(row, change.getTargetState());
                // 10 只有明确申请转主才切换，先释放旧主项，再把状态和主次合并为目标的一次版本更新。
                if (action == RelationAction.PRIMARY || change.getReplacementId() != null) {
                    var old = primary(rows);
                    old.setPrimaryFlag(false);
                    persist(old, old.getCooperationState(), true);
                    row.setPrimaryFlag(true);
                }
            }
            case REMOVE -> {
                row.setEnabled(false);
                row.setPrimaryFlag(false);
                row.setRemovedTime(DateUtil.now());
            }
            case RESTORE -> {
                row.setEnabled(true);
                row.setRemovedTime(null);
            }
            case TRANSFER -> row.setOwnerId(change.getTargetOwnerId());
            default -> check(false, "操作无效");
        }
        persist(row, previous, action != RelationAction.RESTORE);
        if (action == RelationAction.REMOVE && change.getReplacementId() != null) {
            var replacement = member(rows, change.getReplacementId(), null);
            replacement.setPrimaryFlag(true);
            persist(replacement, replacement.getCooperationState(), true);
        }
        primary(locked(source.getArchiveId()));
        // 仅转主不能重置状态时间、重启评估或再次清零淘汰组合的评分。
        if (action != RelationAction.PRIMARY && (action != RelationAction.STATE || previous != row.getCooperationState())) {
            publish(row, action, previous);
        }
    }

    /** 记录本次状态时间 -> 每次进入正式合作才增加合作起次。 */
    static void transition(RelationEntity row, CooperationState target) {
        check(target != row.getCooperationState(), "当前已是目标状态");
        row.setStateTime(DateUtil.now());
        row.setCooperationState(target);
        if (target == CooperationState.FORMAL) {
            row.setFormalRound(row.getFormalRound() + 1);
            row.setFormalTime(row.getStateTime());
        }
    }

    /** 在原档案及组合版本条件下写入 -> 显式处理解除时间的清空。 */
    private void persist(RelationEntity row, CooperationState previous, boolean enabled) {
        var version = row.getVersion();
        var update = Wrappers.lambdaUpdate(RelationEntity.class)
                .eq(RelationEntity::getArchiveId, row.getArchiveId())
                .eq(RelationEntity::getId, row.getId())
                .eq(RelationEntity::getVersion, version)
                .eq(RelationEntity::getCooperationState, previous)
                .eq(RelationEntity::getEnabled, enabled)
                .set(RelationEntity::getPrimaryFlag, row.getPrimaryFlag())
                .set(RelationEntity::getEnabled, row.getEnabled())
                .set(RelationEntity::getOwnerId, row.getOwnerId())
                .set(RelationEntity::getCooperationState, row.getCooperationState())
                .set(RelationEntity::getFormalRound, row.getFormalRound())
                .set(RelationEntity::getFormalTime, row.getFormalTime())
                .set(RelationEntity::getStateTime, row.getStateTime())
                .set(RelationEntity::getRemovedTime, row.getRemovedTime())
                .set(RelationEntity::getVersion, version + 1);
        check(relations.update(new RelationEntity(), update) == 1, CONFLICT);
        row.setVersion(version + 1);
    }

    /** 发布同事务组合事件 -> 评分和任务监听器按先后次序消费。 */
    private void publish(RelationEntity row, RelationAction action, CooperationState previous) {
        events.publishEvent(new RelationEvent(row.getId(), row.getArchiveId(), action.name(),
                previous == null ? null : previous.name(), row.getCooperationState().name(), row.getOwnerId(), row.getFormalRound()));
    }

    /** 锁定有效组合 -> 保存已授权动态字段 -> 仅有差异时更新组合版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_RELATION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改供货组合说明")
    public void update(RelationUpdateDTO input) {
        log.info("供货组合 - 修改说明, id: {}", input.getId());
        var source = writable(find(input.getId()).getArchiveId());
        var row = member(locked(source.getArchiveId()), input.getId(), input.getVersion());
        check(row.getEnabled(), "已解除的组合只允许查看");
        RequestUtil.verifyCurrentSession();
        if (design.save(RESOURCE, row.getId(), input.getExtensions(), false)) persist(row, row.getCooperationState(), true);
    }

    /** 仅匹配组合 -> 申请由单独的凭证提供器处理。 */
    @Override
    public boolean supports(int type) {
        return type == DataChangeLogBusinessTypeEnum.SRM_RELATION_VALUE;
    }

    /** 按组合标识读取原始数据 -> 日志统一脱敏。 */
    @Override
    public Object snapshot(Long id) {
        return relations.selectById(id);
    }

    /** 审计组件按业务类型独立查找快照提供者，防止申请主键误取组合。 */
    @Component
    @RequiredArgsConstructor
    public static class ChangeSnapshot implements DataChangeLogSnapshotProvider {
        private final RelationChangeDao changes;

        /** 只接收变更申请 -> 其他类型不参与。 */
        @Override
        public boolean supports(int type) {
            return type == DataChangeLogBusinessTypeEnum.SRM_RELATION_CHANGE_VALUE;
        }

        /** 读取申请凭证 -> 授权系统过滤敏感列。 */
        @Override
        public Object snapshot(Long id) {
            return changes.selectById(id);
        }
    }
}
