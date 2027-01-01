package com.diluxue.diplus.boot.module.business.material.development.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentDao;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentLineDao;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentTemporaryDao;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentTemporaryEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentLineEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentDecision;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentDimension;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentLineVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSpecDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSpecEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus.*;
import static com.diluxue.diplus.boot.module.business.material.item.MaterialArchive.FABRIC;

/**
 * 对面料开发单、来源及独立授权执行统一范围检查。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DevelopmentService implements PageRecords.ReferenceSource {
    /** 审计类型与菜单范围分别登记。 */
    private static final int TYPE = DataChangeLogBusinessTypeEnum.MATERIAL_DEVELOPMENT_VALUE;
    /** 开发单数据范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MATERIAL_DEVELOPMENT;
    /** 主记录、扩展及筛选的权限资源。 */
    private static final String RESOURCE = "materialDevelopment";
    /** 普通账号和开放平台均须具备查询和本次动作授权。 */
    private static final String PREFIX = "material:development:";
    /** 限制批量反查档案时的参数个数。 */
    private static final int CHUNK = 500;
    /** 申请名称最多可填 120 个字符，超长的档案名只能用于识别。 */
    private static final int DEVELOPMENT_NAME_LENGTH = 120;
    /** 开发明细与动态字段目录的唯一分组。 */
    private static final String LINES = "lines";
    /** 临时资料沿用原面料字段，开发规格及色号分别指向原档案的多选字段。 */
    private static final Map<String, String> TEMPORARY_FIELDS = Map.of(
            "name", "name", "categoryId", "categoryId", "processUnitId", "processUnitId",
            "purchaseUnitId", "purchaseUnitId", "composition", "composition", "gramWeight", "gramWeight",
            "fabricWidth", "fabricWidth", "costPrice", "costPrice", "spec", "specifications", "colors", "colors");
    private final DevelopmentDao dao;
    private final MaterialItemDao materials;
    private final MaterialItemSpecDao specifications;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final DataChangeLogService logs;
    private final DevelopmentTemporaryDao temporary;
    private final DevelopmentLineDao lines;
    private final MaterialCategoryService categories;
    private final MaterialConversionService conversions;
    private final MaterialItemService archive;

    /** 读取当前请求绑定的身份 -> 按操作授权交集判断。 */
    private boolean allowed(String permission) {
        // 开放平台按本次有效执行身份检查。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 校验来源和操作权，不返回不可见单号、档案名称或状态。 */
    private static void require(boolean permitted) {
        if (!permitted) {
            // 拒绝路径仅记录操作者。
            log.error("面料开发单 - 权限或范围不符, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对开发单、关联面料及字段权限");
        }
    }

    /** 校验业务不变量 -> 失败时回滚整单。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 原因来自固定业务文案。
            log.error("面料开发单 - 校验未通过, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 仅关联面料来源，排除辅料、未授来源及不可展示编码名称。 */
    private boolean canSource() {
        // 主单字段和来源展示权同时满足才能定位。
        return fields.canView(RESOURCE, "materialId") && allowed(FABRIC.permission + "query")
                && fields.canView(FABRIC.resource, "code") && fields.canView(FABRIC.resource, "name");
    }

    /**
     * 核对来源入口及字段 -> 核对目标展示与本次填写权，任一不满足即不推荐值。
     * @param target 新增填写目录或编辑目录
     * @param field 开发单字段
     * @param source 面料字段
     * @return 是否可在预览时提供该值
     */
    private boolean suggest(String target, String field, String source) {
        // 同时核对两侧业务字段，避免借开发单读取未授权材料信息。
        return fields.canView(FABRIC.resource, source) && fields.canView(RESOURCE, field)
                && fields.canEdit(target, field);
    }

    /**
     * 核对勾选权限 -> 按面料范围查询可用列 -> 仅给出有权使用的可选值，缺少默认标记时留给用户选择。
     * @param id 正式面料主键
     * @param editing true 按修改授权，false 按新增填写授权
     * @return 只供预览的建议，越界、停用、非面料或入口未授权均拒绝
     */
    @Transactional(readOnly = true)
    public DevelopmentVO.Source querySource(Long id, boolean editing) {
        // 应用只能使用已单独授权的正式面料来源，读取授权与开发入口求交。
        RequestUtil.requireOpenRoute("GET /openapi/material/item/{id}");
        // 禁止通过新增权限推导修改权限或反向借权。
        String target = editing ? RESOURCE : RESOURCE + "Create";
        require(allowed(PREFIX + "query") && allowed(PREFIX + (editing ? "update" : "add"))
                && canSource() && fields.canEdit(target, "materialId"));
        // 未获授权的字段不参与投影或默认选项判断。
        boolean composition = suggest(target, "composition", "composition");
        boolean weight = suggest(target, "weight", "gramWeight");
        boolean spec = suggest(target, "spec", "specifications");
        // 严格限制为正式面料的少数授权列，保留不可见源与不存在的一致反馈。
        var columns = new ArrayList<SFunction<MaterialItemEntity, ?>>();
        Collections.addAll(columns, MaterialItemEntity::getId, MaterialItemEntity::getCode,
                MaterialItemEntity::getName, MaterialItemEntity::getVersion);
        if (composition) columns.add(MaterialItemEntity::getComposition);
        if (weight) columns.add(MaterialItemEntity::getGramWeight);
        if (spec) columns.add(MaterialItemEntity::getSpecifications);
        // 使用原档案映射读取规格摘要，保留历史只有规格名的资料。
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).select(columns)
                .eq(MaterialItemEntity::getId, id).eq(MaterialItemEntity::getAccessoryFlag, false)
                .eq(MaterialItemEntity::getDisabledFlag, false);
        var material = materials.selectOne(scopes.query(query, FABRIC.scope, MaterialItemEntity::getDepartmentId));
        require(material != null);
        // 标识资料只供关联检查。名称可写且完整可容纳时，才作为可复制值提供。
        var source = new DevelopmentVO.Source();
        source.setMaterialId(material.getId());
        source.setMaterialVersion(material.getVersion());
        source.setMaterialCode(material.getCode());
        source.setMaterialName(material.getName());
        if (suggest(target, "name", "name") && material.getName().length() <= DEVELOPMENT_NAME_LENGTH) {
            source.setName(material.getName());
        }
        // 保留零克重并以原档案单位展示，不将精度信息误作公差。
        if (composition) source.setComposition(material.getComposition());
        if (weight && material.getGramWeight() != null) {
            source.setWeight(material.getGramWeight().stripTrailingZeros().toPlainString() + " g/㎡");
        }
        // 默认规格与规格名分开授权；历史默认行缺失或不唯一时只显示候选列表。
        if (spec && material.getSpecifications() != null) {
            source.setSpecifications(material.getSpecifications());
            if (fields.canView(FABRIC.resource, "defaultSpec")) {
                // 规格主键只从已授权面料取得，明细过滤逻辑删除。
                var defaults = specifications.selectList(Wrappers.lambdaQuery(MaterialItemSpecEntity.class)
                        .select(MaterialItemSpecEntity::getName).eq(MaterialItemSpecEntity::getItemId, id)
                        .eq(MaterialItemSpecEntity::getDefaultSpec, true)
                        .orderByAsc(MaterialItemSpecEntity::getSortOrder).orderByDesc(MaterialItemSpecEntity::getCreateTime));
                // 禁止以第一行猜测默认值。
                if (defaults.size() == 1 && source.getSpecifications().contains(defaults.getFirst().getName())) {
                    source.setSpec(defaults.getFirst().getName());
                }
            }
        }
        return source;
    }

    /** 校验原分类入口 -> 至少一个合法展示字段可读才允许使用分类。 */
    private boolean categoryVisible() {
        // 与物料建档原分类的查看要求一致。
        return allowed("material:category:query")
                && (fields.canView("materialCategory", "name") || fields.canView("materialCategory", "code"));
    }

    /** 校验开发明细组 -> 核对待开发来源的最小可识别字段。 */
    private boolean canLines() {
        // 只按当前有效身份判断，不能由页面按钮或历史授权推断。
        return allowed(FABRIC.permission + "query") && fields.canView(RESOURCE, LINES)
                && fields.canView(RESOURCE, "temporaryCode") && fields.canView(FABRIC.resource, "name");
    }

    /**
     * 按本人、部门并集构造受控子查询 -> 无范围时拒绝命中，所有数据使用绑定参数。
     * @param scope 来源对应业务权限
     * @param alias 仅来自本类固定 SQL 的表别名
     * @param args 按顺序传给 Lambda 条件的绑定值
     * @return 已带连接词的范围片段
     */
    private static String sourceScope(ResolvedDataScope scope, String alias, List<Object> args) {
        // 来源仅使用业务写入范围，不能使用额外的本人关联查看。
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return "";
        // 本人和指定部门是并集，同一别名下各自使用独立位置参数。
        var clauses = new StringJoiner(" OR ");
        if (scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            clauses.add(alias + ".create_by={" + args.size() + "}");
            args.add(scope.userId());
        }
        if (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            // 范围由解析器校验非空，每个部门独立绑定。
            var keys = new StringJoiner(",");
            for (var department : scope.departmentIds()) {
                keys.add("{" + args.size() + "}");
                args.add(department);
            }
            clauses.add(alias + ".department_id IN (" + keys + ")");
        }
        // 其他范围不能扩大来源可见性。
        return clauses.length() == 0 ? " AND 1=0" : " AND (" + clauses + ")";
    }

    /**
     * 单头来源 -> 全部临时行的原范围 -> 已建档行的正式来源，任一缺权则在分页计数前排除整单。
     * @return 仍需叠加主记录本人、部门范围的查询条件
     */
    private LambdaQueryWrapper<DevelopmentEntity> visible() {
        // 无明细、无正式面料的旧开发单继续允许单独查看。
        require(allowed(PREFIX + "query"));
        var query = Wrappers.lambdaQuery(DevelopmentEntity.class);
        // 复用同一正式档案范围，严格排除辅料和已删除记录。
        boolean formal = canSource();
        var source = formal ? resolver.resolve(FABRIC.scope) : null;
        if (formal) {
            // 开发单头的历史实时关联。
            var args = new ArrayList<Object>();
            String condition = "EXISTS (SELECT 1 FROM material_item m WHERE m.id=material_development.material_id "
                    + "AND m.deleted=0 AND m.accessory_flag=0" + sourceScope(source, "m", args) + ")";
            query.and(w -> w.isNull(DevelopmentEntity::getMaterialId).or().apply(condition, args.toArray()));
        } else {
            query.isNull(DevelopmentEntity::getMaterialId);
        }
        // 只允许整单可见，不能用部分可见明细推算其他部门的临时料。
        String excludes = "NOT EXISTS (SELECT 1 FROM material_development_line l "
                + "WHERE l.development_id=material_development.id";
        if (!canLines()) return query.apply(excludes + ")");
        // 对临时来源和正式建档分别检查，权限不足时仍支持无正式关联的新草稿。
        var args = new ArrayList<Object>();
        String hidden = "NOT EXISTS (SELECT 1 FROM material_development_temporary t WHERE t.id=l.temporary_id"
                + sourceScope(resolver.resolve(SCOPE), "t", args) + ")";
        String archived = formal
                ? "l.material_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM material_item m "
                        + "WHERE m.id=l.material_id AND m.deleted=0 AND m.accessory_flag=0"
                        + sourceScope(source, "m", args) + ")"
                : "l.material_id IS NOT NULL";
        return query.apply(excludes + " AND (" + hidden + " OR (" + archived + ")))", args.toArray());
    }

    /**
     * 读取建档人部门 -> 校验开发范围 -> 对无归属或指定部门不匹配的请求拒绝建单。
     * @return 当前执行身份的真实部门
     */
    private Long department() {
        // 创建人和归属不能由外部系统代传。
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        require(department != null && department > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(department)));
        return department;
    }

    /**
     * 读取当前非空资料 -> 逐项检查原字段授权，归档时不丢弃无权值或静默创建残缺档案。
     * @param source 临时资料
     * @return 是否具备本次实际使用的全部字段权限
     */
    private boolean sourceFields(DevelopmentTemporaryEntity source) {
        // 受控关联分类必须有真实分类入口和最小辨识字段。
        if (!categoryVisible()) return false;
        var values = new BeanWrapperImpl(source);
        for (var entry : TEMPORARY_FIELDS.entrySet()) {
            // 非空才参与本次操作，数字零也必须授权。
            if (values.getPropertyValue(entry.getKey()) == null) continue;
            if (!fields.canView(FABRIC.resource, entry.getValue()) || !fields.canEdit(FABRIC.resource, entry.getValue())) return false;
        }
        return true;
    }

    /**
     * 按新版面料档案规则校验成对的色号和名称 -> 从提交顺序创建无主键的副本。
     * @param input 待开发颜色列表，空列表表示清空
     * @return 与原临时记录隔离的本次颜色明细，正式档案另行生成行号
     */
    private static List<MaterialItemParts.Color> temporaryColors(List<MaterialItemParts.Color> input) {
        // 没有颜色要求时不生成占位行。
        if (input == null || input.isEmpty()) return null;
        var seen = new HashSet<List<String>>();
        var result = new ArrayList<MaterialItemParts.Color>();
        for (var source : input) {
            // 无法沿用正式档案或其他来源的颜色行号。
            check(source != null && source.getId() == null && !source.isFromSource(), "临时面料不接受外部颜色行号");
            String code = Objects.toString(source.getCode(), "");
            String name = Objects.toString(source.getName(), "");
            check((!code.isBlank() || !name.isBlank()) && code.length() <= 100 && name.length() <= 100,
                    "色号和颜色名称至少填一项，每项最多 100 个字符");
            check(seen.add(List.of(code, name)), "同一物料不能重复填写相同色号和颜色名称");
            // 正式建档会回填颜色行号，不能把该变化带回开发原件。
            var color = new MaterialItemParts.Color();
            color.setCode(code);
            color.setName(name);
            color.setSortOrder(result.size());
            result.add(color);
        }
        return result;
    }

    /**
     * 核实新增或本次重选的分类和单位 -> 排除辅料，避免借其他可写栏位查出受限资料。
     * @param source 已核准的临时料
     * @param old 原始临时料，创建时为空
     */
    private void verifyTemporary(DevelopmentTemporaryEntity source, DevelopmentTemporaryEntity old) {
        // 复用完整分类父链和持久化档案类别，禁止用辅料分类冒充面料。
        if (old == null || !Objects.equals(old.getCategoryId(), source.getCategoryId())) {
            require(categoryVisible());
            categories.active(source.getCategoryId());
            check(Boolean.FALSE.equals(materials.categoryAccessory(source.getCategoryId())), "请选择有效的面料分类");
        }
        // 与正式档案共用单位校验，包括按克重换算的实际参数。
        if (old == null || !Objects.equals(old.getPurchaseUnitId(), source.getPurchaseUnitId())
                || !Objects.equals(old.getProcessUnitId(), source.getProcessUnitId())
                || !Objects.equals(old.getGramWeight(), source.getGramWeight())
                || !Objects.equals(old.getFabricWidth(), source.getFabricWidth())) {
            conversions.verifyPair(source.getPurchaseUnitId(), source.getProcessUnitId(),
                    source.getGramWeight(), source.getFabricWidth());
        }
    }

    /**
     * 核实临时建档权 -> 复核分类、单位与色号 -> 申请临时码并写入独立表。
     * @param input 仅含可录入的临时资料
     * @return 待开发临时料的主键，不对应任何正式面料
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_TEMPORARY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新建临时面料")
    public String createTemporary(DevelopmentTemporaryAddDTO input) {
        // 临时登记不能借用正式新增权，也不会调用正式建档。
        require(allowed(PREFIX + "query") && allowed(PREFIX + "temporary") && allowed(FABRIC.permission + "query")
                && fields.canView(RESOURCE, "temporaryCode"));
        var source = BeanUtil.copy(input, DevelopmentTemporaryEntity.class);
        // 统一首尾空白，空的可选值不生成虚假规格或色号。
        source.setName(source.getName().strip());
        source.setSpec(StringUtils.stripToNull(source.getSpec()));
        source.setColors(temporaryColors(source.getColors()));
        source.setComposition(StringUtils.stripToNull(source.getComposition()));
        source.setDepartmentId(department());
        require(sourceFields(source));
        verifyTemporary(source, null);
        // 临时码仅在第一次真正保存时分配。失败不返回可用于查询的编号。
        source.setTemporaryCode(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_TEMPORARY));
        source.setVersion(0);
        RequestUtil.verifyCurrentSession();
        check(temporary.insert(source) == 1, "保存临时面料失败");
        log.info("面料开发单 - 新建临时面料, id: {}", source.getId());
        return source.getId().toString();
    }

    /**
     * 可识别临时资料的最小字段和入口 -> 独立于正式面料新增及开发单填写权。
     * @return 当前请求能否按临时码和品名定位资料
     */
    private boolean canReadTemporary() {
        // 不以正式面料新增或选择权替代临时资料维护权限。
        return allowed(PREFIX + "query") && allowed(FABRIC.permission + "query")
                && fields.canView(RESOURCE, "temporaryCode") && fields.canView(FABRIC.resource, "name");
    }

    /** 核对勾选入口、临时来源和新增明细授权。 */
    private boolean canSelectTemporary() {
        // 缺少勾选权仍可由独立的维护操作授权访问原档。
        return allowed(PREFIX + "add") && canLines() && fields.canEdit(RESOURCE + "Create", LINES);
    }

    /**
     * 核实读取权限 -> 限定原始创建人和业务范围。临时档案详情与来源回执使用同一条件。
     * @param id 临时资料主键
     * @return 按本次执行人和业务范围过滤的主键查询
     */
    private LambdaQueryWrapper<DevelopmentTemporaryEntity> temporaryScope(Long id) {
        // 仅有新建权时只允许回读本人记录。原有选料或维护权仍按原开发范围读取。
        boolean own = !allowed(PREFIX + "temporaryEdit") && !canSelectTemporary();
        var query = Wrappers.lambdaQuery(DevelopmentTemporaryEntity.class).eq(DevelopmentTemporaryEntity::getId, id)
                .eq(own, DevelopmentTemporaryEntity::getCreateBy, RequestUtil.getRequestUserId());
        if (!canReadTemporary() || own && !allowed(PREFIX + "temporary")) query.apply("1=0");
        return scopes.query(query, SCOPE, DevelopmentTemporaryEntity::getDepartmentId);
    }

    /**
     * 从已验证的来源绑定复核记录可见性，仅检查是否存在，不读取业务资料。
     * @param id 来源绑定保存的本地主键
     * @param isTemporary 是否为临时面料的绑定
     * @return 开发范围及所有已关联来源均可见时允许重放或回查
     */
    @Transactional(readOnly = true)
    public boolean visibleSource(Long id, boolean isTemporary) {
        // 请求来源头不能替代应用路径授权或当前执行人权限。
        if (id == null || !allowed(PREFIX + "query")) return false;
        if (isTemporary) return temporary.exists(temporaryScope(id));
        var query = visible().eq(DevelopmentEntity::getId, id);
        return dao.exists(scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId));
    }

    /**
     * 用真实主键限定临时资料 -> 检查业务范围和操作 -> 计算当前是否还可以修改。
     * @param id 原临时资料的主键
     * @return 仅含当前可见资料的原记录
     */
    @Transactional(readOnly = true)
    public DevelopmentLineVO queryTemporary(Long id) {
        // 仅有新建权时只可回读本人记录，不能以开单权限猜测其他部门的档案。
        boolean edit = allowed(PREFIX + "temporaryEdit");
        var row = temporary.selectOne(temporaryScope(id));
        require(row != null);
        // 已转单只显示原始资料，不向无权账号暴露所转单据和审批结果。
        var view = BeanUtil.copy(row, DevelopmentLineVO.class);
        if (!categoryVisible()) view.setCategoryId(null);
        view.setTemporaryEditable(edit && !lines.exists(Wrappers.lambdaQuery(DevelopmentLineEntity.class)
                .eq(DevelopmentLineEntity::getTemporaryId, id)));
        return view;
    }

    /**
     * 校验独立修改权 -> 锁定临时原料并排除转单 -> 合并授权提交值 -> 按范围与版本条件只写变化。
     * @param input 临时面料主键、原始版本与实际变更项
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_TEMPORARY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改临时面料")
    public void updateTemporary(DevelopmentTemporaryUpdateDTO input) {
        // 与开单操作复用相同原料行锁，转单后的试制资料需要保持原样。
        require(canReadTemporary() && allowed(PREFIX + "temporaryEdit"));
        var old = sources(List.of(input.getId()), true).get(input.getId());
        check(old.getVersion().equals(input.getVersion()), "临时面料已变化，请重新打开");
        check(!lines.exists(Wrappers.lambdaQuery(DevelopmentLineEntity.class)
                .eq(DevelopmentLineEntity::getTemporaryId, input.getId())), "已转开发单的临时面料不能修改");
        var patch = fields.merge(BeanUtil.copy(old, DevelopmentTemporaryUpdateDTO.class), input);
        var row = BeanUtil.copy(patch, DevelopmentTemporaryEntity.class);
        row.setName(row.getName().strip());
        row.setSpec(StringUtils.stripToNull(row.getSpec()));
        row.setComposition(StringUtils.stripToNull(row.getComposition()));
        row.setColors(temporaryColors(row.getColors()));
        // 逐个对比原始值，包括显式清空和小数精度不同但数值未变的情况。
        var before = new BeanWrapperImpl(old);
        var after = new BeanWrapperImpl(row);
        var changed = new HashSet<String>();
        for (var field : TEMPORARY_FIELDS.entrySet()) {
            var a = before.getPropertyValue(field.getKey());
            var b = after.getPropertyValue(field.getKey());
            if (Objects.equals(a, b) || a instanceof java.math.BigDecimal x && b instanceof java.math.BigDecimal y
                    && x.compareTo(y) == 0) continue;
            require(fields.canView(FABRIC.resource, field.getValue()) && fields.canEdit(FABRIC.resource, field.getValue()));
            changed.add(field.getKey());
        }
        if (changed.isEmpty()) return;
        verifyTemporary(row, old);
        // 原主键、临时码和归属永不由客户端更新。实体携带原版本触发乐观锁。
        var entity = new DevelopmentTemporaryEntity();
        entity.setVersion(old.getVersion());
        var update = Wrappers.lambdaUpdate(DevelopmentTemporaryEntity.class)
                .eq(DevelopmentTemporaryEntity::getId, old.getId())
                .notExists("SELECT 1 FROM material_development_line l WHERE l.temporary_id=material_development_temporary.id")
                .set(changed.contains("name"), DevelopmentTemporaryEntity::getName, row.getName())
                .set(changed.contains("categoryId"), DevelopmentTemporaryEntity::getCategoryId, row.getCategoryId())
                .set(changed.contains("purchaseUnitId"), DevelopmentTemporaryEntity::getPurchaseUnitId, row.getPurchaseUnitId())
                .set(changed.contains("processUnitId"), DevelopmentTemporaryEntity::getProcessUnitId, row.getProcessUnitId())
                .set(changed.contains("spec"), DevelopmentTemporaryEntity::getSpec, row.getSpec())
                .set(changed.contains("composition"), DevelopmentTemporaryEntity::getComposition, row.getComposition())
                .set(changed.contains("gramWeight"), DevelopmentTemporaryEntity::getGramWeight, row.getGramWeight())
                .set(changed.contains("fabricWidth"), DevelopmentTemporaryEntity::getFabricWidth, row.getFabricWidth())
                .set(changed.contains("costPrice"), DevelopmentTemporaryEntity::getCostPrice, row.getCostPrice());
        // 非空对象通过字段的 JSON TypeHandler 写入，显式清空则更新为 SQL NULL。
        if (changed.contains("colors")) {
            if (row.getColors() == null) update.set(DevelopmentTemporaryEntity::getColors, null);
            else entity.setColors(row.getColors());
        }
        RequestUtil.verifyCurrentSession();
        check(temporary.update(entity, scopes.update(update, SCOPE, DevelopmentTemporaryEntity::getDepartmentId)) == 1,
                "临时面料已变化或已转单，请重新打开");
    }

    /**
     * 校验新增明细或维护权 -> 默认仅选择未转单临时来源 -> 按本人和部门范围分页。
     * @param input 待开发筛选条件
     * @return 当前用户可以勾选的临时档案
     */
    @Transactional(readOnly = true)
    public PageResult<DevelopmentLineVO> queryTemporaries(DevelopmentTemporaryQueryDTO input) {
        // 先检查必需的来源码、名称授权，不允许通过总数推测受限来源。
        boolean edit = allowed(PREFIX + "temporaryEdit");
        require(canReadTemporary() && (edit || canSelectTemporary()));
        boolean all = Boolean.TRUE.equals(input.getIncludeTransferred());
        require(!all || edit);
        var query = Wrappers.lambdaQuery(DevelopmentTemporaryEntity.class)
                .notExists(!all, "SELECT 1 FROM material_development_line l WHERE l.temporary_id=material_development_temporary.id");
        if (StringUtils.isNotBlank(input.getKeyword())) {
            // 按用户检索的原始文本匹配，百分号和下划线不作为通配符。
            query.apply("(INSTR(temporary_code,{0})>0 OR INSTR(name,{0})>0)", input.getKeyword().strip());
        }
        // 表头值由平台字段授权校验，前端不得传任意列名。
        PageUtil.applyHeaders(input, query, Map.of("name", DevelopmentTemporaryEntity::getName,
                "composition", DevelopmentTemporaryEntity::getComposition, "gramWeight", DevelopmentTemporaryEntity::getGramWeight,
                "fabricWidth", DevelopmentTemporaryEntity::getFabricWidth, "costPrice", DevelopmentTemporaryEntity::getCostPrice));
        query.orderByDesc(DevelopmentTemporaryEntity::getCreateTime, DevelopmentTemporaryEntity::getId);
        // 所有范围限制应用在 count 与翻页之前。
        Page<DevelopmentTemporaryEntity> page = temporary.selectPage(PageUtil.convert2PageQuery(input),
                scopes.query(query, SCOPE, DevelopmentTemporaryEntity::getDepartmentId));
        var result = BeanUtil.copyList(page.getRecords(), DevelopmentLineVO.class);
        // 只按本页授权的来源键批量检查是否转单，维护列表不返回开发单号。
        Set<Long> used = all && !result.isEmpty()
                ? lines.selectList(Wrappers.lambdaQuery(DevelopmentLineEntity.class)
                        .select(DevelopmentLineEntity::getTemporaryId)
                        .in(DevelopmentLineEntity::getTemporaryId, result.stream().map(DevelopmentLineVO::getId).toList()))
                        .stream().map(DevelopmentLineEntity::getTemporaryId).collect(Collectors.toSet())
                : Set.of();
        result.forEach(row -> row.setTemporaryEditable(edit && !used.contains(row.getId())));
        // 分类本身的名称和路径由已有选择器按权查询。
        if (!categoryVisible()) result.forEach(row -> row.setCategoryId(null));
        return PageUtil.convert2PageResult(page, result);
    }

    /**
     * 按可信来源键和本人、部门范围读取 -> 拒绝缺失或重复的来源。
     * @param ids 待复核的临时主键
     * @param lock 写入事务锁定已勾选档案
     * @return 仅本次事务可用的临时资料
     */
    private Map<Long, DevelopmentTemporaryEntity> sources(List<Long> ids, boolean lock) {
        // 每个临时料只能进入一行；从有序锁定结果按原勾选顺序重建。
        check(ids.stream().distinct().count() == ids.size(), "不能重复选择同一临时面料");
        var rows = dao.sources(ids, resolver.resolve(SCOPE), lock).stream()
                .collect(Collectors.toMap(DevelopmentTemporaryEntity::getId, item -> item));
        require(rows.size() == ids.size() && rows.keySet().containsAll(ids));
        return rows;
    }

    /**
     * 核对单头与多行互斥 -> 批量锁定临时料并验证真实版本 -> 排除已经转单的来源。
     * @param input 开发单新增请求
     * @return 仍按勾选顺序的待保存行，手工单头返回空集合
     */
    private List<DevelopmentLineEntity> prepareLines(DevelopmentAddDTO input) {
        // 未使用转单功能的旧账号无须具备新增行授权。
        if (input.getLines() == null) return List.of();
        require(canLines() && fields.canEdit(RESOURCE + "Create", LINES));
        check(input.getMaterialId() == null && input.getMaterialVersion() == null, "不能同时指定关联面料和待开发明细");
        var ids = input.getLines().stream().map(DevelopmentLineAddDTO::getTemporaryId).toList();
        var found = sources(ids, true);
        // 不暴露占用方的记录编号；唯一索引另作并发兜底。
        check(!lines.exists(Wrappers.lambdaQuery(DevelopmentLineEntity.class).in(DevelopmentLineEntity::getTemporaryId, ids)),
                "有临时面料已转入开发单，请刷新待开发列表");
        var result = new ArrayList<DevelopmentLineEntity>();
        for (var selected : input.getLines()) {
            // 只接受原主键和版本，来源实际值不经过提交表单。
            var source = found.get(selected.getTemporaryId());
            check(source.getVersion().equals(selected.getTemporaryVersion()), "临时面料已更新，请重新选择");
            // 开单建立真实关联，不复制受限价格或其他受限业务值。
            var line = new DevelopmentLineEntity();
            line.setTemporaryId(source.getId());
            line.setSortOrder(result.size() + 1);
            line.setVersion(0);
            line.setQualityState(DevelopmentDecision.PENDING.name());
            line.setColorState(DevelopmentDecision.PENDING.name());
            line.setPriceState(DevelopmentDecision.PENDING.name());
            result.add(line);
        }
        return result;
    }

    /**
     * 使用已保存单头 -> 逐行分配稳定主键 -> 新增动态列，任一行失败回滚全部主从记录。
     * @param id 真实开发单主键
     * @param selected 原待开发选择及逐行动态资料
     * @param prepared 锁定后形成的新行
     */
    private void insertLines(Long id, List<DevelopmentLineAddDTO> selected, List<DevelopmentLineEntity> prepared) {
        // 旧手工单不受明细必填规则影响。
        if (prepared.isEmpty()) return;
        for (var line : prepared) {
            // 主键由 MyBatis-Plus 统一生成；加入父标识后再提交。
            line.setDevelopmentId(id);
            try {
                check(lines.insert(line) == 1, "开发明细保存不完整");
            } catch (DuplicateKeyException conflict) {
                // 不返回底层唯一键内容，整单事务回滚。
                log.error("面料开发单 - 重复转入临时面料, id: {}", id);
                throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "临时面料已转单，请刷新待开发列表");
            }
        }
        // 以新行键保存明细扩展，包括新增必填校验。
        design.saveRows(RESOURCE, id, LINES, selected, Collections.nCopies(prepared.size(), null),
                prepared.stream().map(DevelopmentLineEntity::getId).toList(), true);
    }

    /**
     * 工序来源按开发单真实表头和临时明细范围读取，写入时按工作单及来源锁定。
     * @param ids 指定来源集合，空集时没有结果，未指定时按下拉关键词筛选
     * @param keyword 仅用于可见编号和名称
     * @param lock 是否在工序写事务内锁定单个原档
     * @return 只有来源键、当前版本、编号、名称和状态的内部投影
     */
    public List<DevelopmentEntity> processSources(Set<Long> ids, String keyword, boolean lock) {
        require(allowed(PREFIX + "query") && fields.canView(RESOURCE, "number")
                && fields.canView(RESOURCE, "name") && fields.canView(RESOURCE, "status"));
        if (ids != null && ids.isEmpty()) return List.of();
        // 写入先取得原单锁，再复查已有明细与正式面料的范围。已结案开发单只允许查阅。
        if (lock) {
            require(ids != null && ids.size() == 1);
            Long id = ids.iterator().next();
            var row = dao.lock(id, resolver.resolve(SCOPE));
            require(row != null);
            loadLines(id, true);
            lockSource(row.getMaterialId(), false, null);
            check(!DevelopmentStatus.CLOSED.name().equals(row.getStatus()), "原开发单已结案");
        }
        var q = visible().select(DevelopmentEntity::getId, DevelopmentEntity::getNumber, DevelopmentEntity::getName,
                DevelopmentEntity::getVersion, DevelopmentEntity::getStatus);
        if (ids != null) q.in(DevelopmentEntity::getId, ids);
        if (StringUtils.isNotBlank(keyword)) {
            q.and(w -> w.like(DevelopmentEntity::getName, keyword).or().like(DevelopmentEntity::getNumber, keyword));
        }
        scopes.query(q, SCOPE, DevelopmentEntity::getDepartmentId);
        q.orderByDesc(DevelopmentEntity::getId);
        if (lock) q.last("FOR UPDATE");
        return ids == null ? dao.selectList(new Page<>(1, 100, false), q) : dao.selectList(q);
    }

    /** 普通筛选 -> 表头白名单 -> 动态字段交集 -> 排序及单据范围。 */
    private LambdaQueryWrapper<DevelopmentEntity> filter(DevelopmentQueryDTO input) {
        // 所有显式条件均须有查看权。
        var query = visible();
        if (input.getMaterialId() != null) {
            require(canSource());
            // 按正式面料反查单头或已建档的明细，未授权建档状态时仅使用原单头。
            if (canLines() && fields.canView(RESOURCE, "archived")) {
                query.and(w -> w.eq(DevelopmentEntity::getMaterialId, input.getMaterialId())
                        .or().exists("SELECT 1 FROM material_development_line dl "
                                + "WHERE dl.development_id=material_development.id AND dl.material_id={0}", input.getMaterialId()));
            } else {
                query.eq(DevelopmentEntity::getMaterialId, input.getMaterialId());
            }
        }
        if (StringUtils.isNotBlank(input.getName())) {
            require(fields.canView(RESOURCE, "name"));
            query.like(DevelopmentEntity::getName, input.getName().strip());
        }
        if (StringUtils.isNotBlank(input.getStatus())) {
            require(fields.canView(RESOURCE, "status"));
            query.eq(DevelopmentEntity::getStatus, input.getStatus());
        }
        // 受控表头映射，不接受前端拼接列名。
        Map<String,SFunction<DevelopmentEntity,?>> columns = Map.ofEntries(
                Map.entry("name", DevelopmentEntity::getName),
                Map.entry("fillDate", DevelopmentEntity::getFillDate),
                Map.entry("composition", DevelopmentEntity::getComposition),
                Map.entry("spec", DevelopmentEntity::getSpec),
                Map.entry("yarnCount", DevelopmentEntity::getYarnCount),
                Map.entry("density", DevelopmentEntity::getDensity),
                Map.entry("weight", DevelopmentEntity::getWeight),
                Map.entry("technique", DevelopmentEntity::getTechnique),
                Map.entry("demand", DevelopmentEntity::getDemand),
                Map.entry("remark", DevelopmentEntity::getRemark),
                Map.entry("number", DevelopmentEntity::getNumber),
                Map.entry("createTime", DevelopmentEntity::getCreateTime),
                Map.entry("updateTime", DevelopmentEntity::getUpdateTime));
        PageUtil.applyHeaders(input, query, columns);
        // 计数与导出沿用同一查询。
        design.restrict(query, RESOURCE, input.getExtensionFilter())
                .orderByDesc(DevelopmentEntity::getCreateTime, DevelopmentEntity::getId);
        return scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId);
    }

    /**
     * 复核开发单范围 -> 批量读取全部临时及正式来源 -> 缺少任一来源即拒绝。
     * @param id 已通过范围核验的单据
     * @param lock 是否在写事务内按原单及来源上锁
     * @return 已复核并附带来源的原始行
     */
    private List<DevelopmentLineEntity> loadLines(Long id, boolean lock) {
        // 已有手工单没有明细，不需要新权限。
        var rows = dao.lines(id, resolver.resolve(SCOPE), lock);
        if (rows.isEmpty()) return rows;
        require(canLines());
        // 临时料按自己的创建人或部门范围，不能改用开发单归属替代。
        var original = sources(rows.stream().map(DevelopmentLineEntity::getTemporaryId).toList(), lock);
        var ids = rows.stream().map(DevelopmentLineEntity::getMaterialId).filter(Objects::nonNull).toList();
        Map<Long, MaterialItemEntity> formal = Map.of();
        if (!ids.isEmpty()) {
            // 正式建档后仍要检查该面料当前授权，拒绝越权来源、已删除及辅料。
            require(canSource());
            formal = materials.developmentSources(ids, resolver.resolve(FABRIC.scope), lock).stream()
                    .collect(Collectors.toMap(MaterialItemEntity::getId, item -> item));
            require(formal.size() == ids.size() && formal.keySet().containsAll(ids));
        }
        for (var row : rows) {
            // 根据可信原行关联，禁止调用者另传同名档案。
            row.setSource(original.get(row.getTemporaryId()));
            if (row.getMaterialId() != null) row.setMaterial(formal.get(row.getMaterialId()));
        }
        return rows;
    }

    /**
     * 按权装配实际行 -> 批量补齐可见审核人 -> 用稳定行键读取明细扩展。
     * @param document 受控开发单详情
     */
    private void fillLines(DevelopmentVO document) {
        // 在同一只读事务内取当前明细，原有单据不返回空明细容器。
        var rows = loadLines(document.getId(), false);
        if (rows.isEmpty()) return;
        // 人员姓名还需员工查看权和员工范围，不把主键拼入消息或标签。
        var people = new HashSet<Long>();
        for (var row : rows) {
            if (fields.canView(RESOURCE, "qualityState")) people.add(row.getQualityBy());
            if (fields.canView(RESOURCE, "colorState")) people.add(row.getColorBy());
            if (fields.canView(RESOURCE, "priceState")) people.add(row.getPriceBy());
        }
        people.remove(null);
        Map<Long, String> names = people.isEmpty() ? Map.of() : users.visibleNames(people);
        // 原始临时料和正式面料必须分开展示，避免转正后的更名改写当时品名。
        boolean category = categoryVisible();
        var details = new ArrayList<DevelopmentLineVO>();
        for (var row : rows) {
            // 复制原始货品资料，再用真实行主键和版本覆盖来源定位值。
            var line = BeanUtil.copy(row.getSource(), DevelopmentLineVO.class);
            line.setTemporaryVersion(row.getSource().getVersion());
            BeanUtil.copyProperties(row, line);
            if (!category) line.setCategoryId(null);
            // 审批记录不向客户端传递人员主键。
            if (row.getQualityBy() != null) line.setQualityByName(names.get(row.getQualityBy()));
            if (row.getColorBy() != null) line.setColorByName(names.get(row.getColorBy()));
            if (row.getPriceBy() != null) line.setPriceByName(names.get(row.getPriceBy()));
            // 实时回显正式编码与名称，原料临时码保持不变。
            line.setArchived(row.getMaterial() != null);
            // 只给办理提示，不把受限价格、规格或其他字段的缺失原因发送给客户端。
            if (fields.canView(RESOURCE, "qualityState")) {
                line.setQualityAvailable(DRAFT.name().equals(document.getStatus()) && fields.canView(RESOURCE, "status")
                        && (allowed(PREFIX + "lineApprove") || allowed(PREFIX + "lineReject"))
                        && fields.canEdit(RESOURCE, "qualityState") && qualityVisible(row.getSource())
                        && undecided(row.getQualityState()));
            }
            if (fields.canView(RESOURCE, "archived")) {
                line.setArchiveAvailable(row.getMaterialId() == null && fields.canView(RESOURCE, "status")
                        && DRAFT.name().equals(document.getStatus())
                        && allowed(PREFIX + "archive") && allowed(FABRIC.permission + "add")
                        && canSource() && sourceFields(row.getSource()));
            }
            if (row.getMaterial() != null && fields.canView(RESOURCE, "archived")) {
                line.setMaterialCode(row.getMaterial().getCode());
                line.setMaterialName(row.getMaterial().getName());
            } else {
                line.setMaterialId(null);
            }
            details.add(line);
        }
        // 由公共服务裁剪动态列，无权限时不附加任何未授权值。
        design.fillRows(RESOURCE, document.getId(), LINES, details, DevelopmentLineVO::getId);
        document.setLines(details);
    }

    /**
     * 核验原组、操作和单头范围 -> 导入时额外检查草稿及明细修改权 -> 交给通用工作簿。
     * @param id 原单主键
     * @param section 只能指定已登记的开发明细
     * @param writing 是否生成修改预览
     * @return 已授权的稳定行数据，空组或用途不符时拒绝
     */
    @Transactional(readOnly = true)
    public DevelopmentVO lineDocument(Long id, String section, boolean writing) {
        // 导出和导入独立授权，导入不执行持久化。
        require(LINES.equals(section) && allowed(PREFIX + (writing ? "import" : "export")) && canLines());
        var doc = queryDetail(id);
        check(doc.getLines() != null && !doc.getLines().isEmpty(), "没有已保存的开发明细");
        if (writing) {
            require(allowed(PREFIX + "update") && fields.canView(RESOURCE, "status") && fields.canEdit(RESOURCE, LINES));
            check(DRAFT.name().equals(doc.getStatus()), "只能为待审核的开发单导入明细扩展");
        }
        return doc;
    }

    /**
     * 比对原行键、顺序和版本 -> 只保存授权扩展，不允许移动、替换或删除已办理的行。
     * @param row 锁定的原单及全部原行
     * @param submitted 已提交的原行及扩展资料
     * @return 是否实际改变了动态值
     */
    private boolean saveLineFields(DevelopmentEntity row, List<DevelopmentLineUpdateDTO> submitted) {
        if (submitted == null) return false;
        // 即使客户端直接提交，也需复核原组授权。
        require(canLines() && fields.canEdit(RESOURCE, LINES));
        var original = row.getLockedLines();
        check(!original.isEmpty() && original.size() == submitted.size(), "开发明细已变化，请刷新");
        for (int i = 0; i < original.size(); i++) {
            // 动态资料只能随原行提交，不得使用其他开发单的主键。
            var current = original.get(i);
            var patch = submitted.get(i);
            check(current.getId().equals(patch.getId()) && current.getVersion().equals(patch.getVersion()),
                    "请按原开发明细顺序提交当前版本");
        }
        // 稳定行键始终不变，仅实际有变化时由单头乐观锁推进版本。
        var keys = original.stream().map(DevelopmentLineEntity::getId).toList();
        return design.saveRows(RESOURCE, row.getId(), LINES, submitted, keys, keys, false);
    }

    /** 按已授权的主记录分批读取档案 -> 补齐动态列和可见姓名。 */
    private List<DevelopmentVO> project(List<DevelopmentEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 只读取面料编码、名称及反查主键。
        var result = BeanUtil.copyList(rows, DevelopmentVO.class);
        for (int offset = 0; offset < rows.size(); offset += CHUNK) {
            // 导出场景分块，防止过长 IN 参数。
            var part = result.subList(offset, Math.min(result.size(), offset + CHUNK));
            // 可撤审提示按本批已授权且已审的单号批量查询，不加载所有明细或隐含正式档案值。
            if (fields.canView(RESOURCE, "status")) {
                var approved = part.stream().filter(row -> APPROVED.name().equals(row.getStatus()))
                        .map(DevelopmentVO::getId).collect(Collectors.toSet());
                if (!allowed(PREFIX + "revoke")) approved.clear();
                if (!approved.isEmpty()) {
                    // 旧版手工档案只有单头关联，不属于开发行生成的正式结果。
                    var linked = lines.selectList(Wrappers.lambdaQuery(DevelopmentLineEntity.class)
                            .select(DevelopmentLineEntity::getDevelopmentId)
                            .in(DevelopmentLineEntity::getDevelopmentId, approved)
                            .isNotNull(DevelopmentLineEntity::getMaterialId)
                            .groupBy(DevelopmentLineEntity::getDevelopmentId));
                    linked.forEach(line -> approved.remove(line.getDevelopmentId()));
                }
                part.forEach(row -> row.setRevokeAllowed(approved.contains(row.getId())));
            }
            var ids = part.stream().map(DevelopmentVO::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (ids.isEmpty()) continue;
            // 档案独立复核，无权时整批失败。
            require(canSource());
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, false)
                    .orderByDesc(MaterialItemEntity::getCreateTime, MaterialItemEntity::getId);
            var found = materials.selectList(scopes.query(query, FABRIC.scope, MaterialItemEntity::getDepartmentId))
                    .stream().collect(Collectors.toMap(MaterialItemEntity::getId, row -> row));
            require(found.size() == ids.size());
            for (var row : part) {
                if (row.getMaterialId() == null) continue;
                // 当前编码和名称来自同一档案。
                var source = found.get(row.getMaterialId());
                row.setMaterialCode(source.getCode());
                row.setMaterialName(source.getName());
            }
        }
        // 以已授权业务主键填充扩展值和姓名。
        design.fill(RESOURCE, result);
        users.fillAuditNames(result, RESOURCE, detail);
        // 列表和整单导出只查单头，明细只在单条详情中批量展开。
        if (detail) fillLines(result.getFirst());
        return result;
    }

    /** 分页查询 -> 在授权后的页内组装实际面料。 */
    @Transactional(readOnly = true)
    public PageResult<DevelopmentVO> queryPage(DevelopmentQueryDTO input) {
        // 筛选在数据库分页之前完成。
        Page<DevelopmentEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter(input));
        return PageUtil.convert2PageResult(page, project(page.getRecords(), false));
    }

    /** 主键查询 -> 复核来源 -> 裁剪详情。 */
    @Transactional(readOnly = true)
    public DevelopmentVO queryDetail(Long id) {
        // 隐藏记录与不存在使用相同反馈。
        var query = visible().eq(DevelopmentEntity::getId, id);
        var row = dao.selectOne(scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId));
        require(row != null);
        return project(List.of(row), true).getFirst();
    }

    /** 先复核原单和独立历史权限 -> 仅返回最近一百次动作及时间。 */
    @Transactional(readOnly = true)
    public List<DevelopmentVO.History> history(Long id) {
        // 先限制原单以免借历史接口判定存在性。
        require(allowed(PREFIX + "history"));
        queryDetail(id);
        // 不查询快照内容和人员信息。
        var query = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType, TYPE).eq(DataChangeLogEntity::getTargetDataId, id)
                .eq(DataChangeLogEntity::getDeleted, 0)
                .orderByDesc(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getId).last("LIMIT 100");
        return logs.list(query).stream().map(row -> new DevelopmentVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 已授权固定列和动态列交给通用导出器一次生成。 */
    public record ExportData(List<DevelopmentExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 使用原筛选 -> 批量投影 -> 状态和动态值转换为可读文本。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(DevelopmentQueryDTO input) {
        // 导出权限独立于查询。
        require(allowed(PREFIX + "export"));
        var rows = project(dao.selectList(filter(input)), false);
        check(!rows.isEmpty(), "没有符合条件的面料开发单");
        // 状态统一使用业务枚举的中文说明。
        var fixed = rows.stream().map(row -> {
            var value = BeanUtil.copy(row, DevelopmentExcelVO.class);
            value.setStatus(DevelopmentStatus.valueOf(row.getStatus()).getDesc());
            return value;
        }).toList();
        // 动态列按可见字段和批量回读值构造。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 已选面料按真实档案锁定 -> 校验类别、可见范围和启用状态。 */
    private void lockSource(Long id, boolean active, Integer expectedVersion) {
        // 不允许用空关联或未获授权的关联夹带旧预览版本。
        check(id != null || expectedVersion == null, "请重新选择要带入的面料");
        if (id == null) return;
        // 先校验编码名称和原记录锁，再按类别复核；逆向允许停用档案。
        require(canSource());
        // 等待行锁后核对当前来源版本，禁止旧预览静默覆盖表单。
        var current = materials.lockVersion(id, resolver.resolve(FABRIC.scope));
        require(current != null);
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getId, id)
                .eq(MaterialItemEntity::getAccessoryFlag, false).eq(active, MaterialItemEntity::getDisabledFlag, false);
        require(materials.exists(scopes.query(query, FABRIC.scope, MaterialItemEntity::getDepartmentId)));
        check(expectedVersion == null || expectedVersion.equals(current), "面料资料已变化，请重新预览");
    }

    /** 先校验操作和状态可见性 -> 锁定原单 -> 核验并发版本与来源。 */
    private DevelopmentEntity lock(Long id, Integer version, String operation, DevelopmentStatus expected) {
        // 操作点不能替代单据范围。
        require(allowed(PREFIX + "query") && allowed(PREFIX + operation) && fields.canView(RESOURCE, "status"));
        var row = dao.lock(id, resolver.resolve(SCOPE));
        require(row != null);
        // 关联开发行的原始归属与正式档案需在当前写事务内重新核验。
        row.setLockedLines(loadLines(id, true));
        lockSource(row.getMaterialId(), false, null);
        // 旧版逐行办理和正式建档均限定为已保存的待审核开发单。
        verify(row, version, expected);
        return row;
    }

    /** 旧版本和非法状态均需重新读取原单。 */
    static void verify(DevelopmentEntity row, Integer version, DevelopmentStatus expected) {
        // 检查请求版本和当前状态，最终写入还会以条件更新兜底。
        check(version.equals(row.getVersion()) && expected.name().equals(row.getStatus()), "开发单版本或状态已变化，请刷新核对");
    }

    /** 按开发单独立建档 -> 校验可选面料 -> 发号并同事务保存扩展资料。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "新增面料开发单")
    public String create(DevelopmentAddDTO input) {
        // 新增填写权和查看权均满足时可写。
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add"));
        var values = new BeanWrapperImpl(input);
        for (var key : List.of("name", "fillDate", "materialId", "composition", "spec", "yarnCount", "density", "weight", "technique", "demand", "remark")) {
            if (values.getPropertyValue(key) != null) {
                require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
            }
        }
        // 归属按当前执行身份取得，禁止由请求体指定。
        var row = BeanUtil.copy(input, DevelopmentEntity.class);
        row.setDepartmentId(department());
        lockSource(row.getMaterialId(), true, input.getMaterialVersion());
        // 所有临时来源先锁定验旧，任一不可用都不能产生新单号。
        var prepared = prepareLines(input);
        row.setStatus(DRAFT.name());
        row.setVersion(0);
        row.setName(row.getName().strip());
        design.validateRequired(RESOURCE, row, null);
        // 发号和会话复核后保存，任一扩展验证失败将回滚主单。
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_DEVELOPMENT));
        RequestUtil.verifyCurrentSession();
        check(dao.insert(row) == 1, "创建面料开发单失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        // 单头、明细和两级动态值同事务生效。
        insertLines(row.getId(), input.getLines(), prepared);
        log.info("面料开发单 - 创建, id: {}", row.getId());
        return row.getId().toString();
    }

    /** 受控合并 -> 对比新旧值 -> 仅实际变化时递增版本。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "修改面料开发单")
    public void update(DevelopmentUpdateDTO input) {
        // 查询并锁定最新记录，以未裁剪原值合并本次提交。
        var old = lock(input.getId(), input.getVersion(), "update", DRAFT);
        var patch = fields.merge(BeanUtil.copy(old, DevelopmentUpdateDTO.class), input);
        var row = BeanUtil.copy(old, DevelopmentEntity.class);
        BeanUtil.copyProperties(patch, row);
        row.setName(row.getName().strip());
        // 新增引用须核实原档启用；已停用旧档允许移除。
        check(old.getLockedLines().isEmpty() || row.getMaterialId() == null, "多行开发单不能另指定单头关联面料");
        if (!Objects.equals(old.getMaterialId(), row.getMaterialId()) || input.getMaterialVersion() != null) {
            // 重新预览同一面料也要复核新鲜度和当前启用状态。
            lockSource(row.getMaterialId(), true, input.getMaterialVersion());
        }
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean changed = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        // 仅修改动态明细同样推进父记录版本并进入审计。
        changed |= saveLineFields(old, patch.getLines());
        if (changed || !row.equals(old)) persist(row, DRAFT);
    }

    /** 状态和范围条件与版本检查一并写入，冲突时撤销整个事务。 */
    private void persist(DevelopmentEntity row, DevelopmentStatus expected) {
        // 乐观锁由实体 version 生效，清除旧修改人以触发统一填充。
        var filter = Wrappers.lambdaUpdate(DevelopmentEntity.class).eq(DevelopmentEntity::getId, row.getId())
                .eq(DevelopmentEntity::getStatus, expected.name());
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        RequestUtil.verifyCurrentSession();
        check(dao.update(row, scopes.update(filter, SCOPE, DevelopmentEntity::getDepartmentId)) == 1, "开发单已变化，请刷新");
        log.info("面料开发单 - 更新, id: {}", row.getId());
    }

    /**
     * 先按锁内原始行建立映射 -> 按提交标识验证同单归属、唯一性和各行版本。
     * @param document 本次可信单头和明细
     * @param input 操作请求
     * @return 仅含选中原行的有序集合，任一无权或过期时不办理
     */
    private List<DevelopmentLineEntity> selected(DevelopmentEntity document, DevelopmentLineActionDTO input) {
        // 按原单真实归属查找，不按请求主键全库取行。
        var remaining = document.getLockedLines().stream()
                .collect(Collectors.toMap(DevelopmentLineEntity::getId, row -> row));
        var result = new ArrayList<DevelopmentLineEntity>();
        for (var target : input.getLines()) {
            // 取出即移除，相同主键第二次必然无法命中。
            var current = remaining.remove(target.getId());
            check(current != null && document.getId().equals(current.getDevelopmentId())
                    && current.getVersion().equals(target.getVersion()), "请勾选同一开发单中的最新明细，不能重复");
            result.add(current);
        }
        return result;
    }

    /**
     * 关联已锁定单头 -> 绑定当前操作范围、原状态和版本 -> 限制目标明细主键。
     * @param doc 当前开发单
     * @param original 原始开发行
     * @return 仅供本次受控更新的条件
     */
    private LambdaUpdateWrapper<DevelopmentLineEntity> lineCondition(DevelopmentEntity doc, DevelopmentLineEntity original) {
        // 父单主键及版本来自锁内数据，不接受外部拼接的查询条件。
        var args = new ArrayList<Object>(List.of(doc.getId(), doc.getStatus(), doc.getVersion()));
        String scope = sourceScope(resolver.resolve(SCOPE), "d", args);
        return Wrappers.lambdaUpdate(DevelopmentLineEntity.class)
                .eq(DevelopmentLineEntity::getId, original.getId())
                .eq(DevelopmentLineEntity::getDevelopmentId, doc.getId())
                .eq(DevelopmentLineEntity::getTemporaryId, original.getTemporaryId())
                .exists("SELECT 1 FROM material_development d WHERE d.id={0} AND d.status={1} AND d.version={2}" + scope,
                        args.toArray());
    }

    /** 逐项检查质量资料 -> 实际已录入的内容均可见才可作出判断。 */
    private boolean qualityVisible(DevelopmentTemporaryEntity source) {
        // 单独检查质量相关列，不要求价格查看权限。
        return (source.getSpec() == null || fields.canView(FABRIC.resource, "specifications"))
                && (source.getComposition() == null || fields.canView(FABRIC.resource, "composition"))
                && (source.getGramWeight() == null || fields.canView(FABRIC.resource, "gramWeight"))
                && (source.getFabricWidth() == null || fields.canView(FABRIC.resource, "fabricWidth"));
    }

    /** 核对维度状态 -> 仅待审、驳回可再次处理，未知值一律拒绝。 */
    private static boolean undecided(String status) {
        // 读取提示和锁内操作保持同一判断。
        return DevelopmentDecision.PENDING.name().equals(status) || DevelopmentDecision.REJECTED.name().equals(status);
    }

    /**
     * 核对维度字段与所需资料 -> 保留其他维度 -> 已通过的选中项拒绝二次办理。
     * @param row 锁定明细
     * @param dimension 选中维度
     */
    private void decisionAccess(DevelopmentLineEntity row, DevelopmentDimension dimension) {
        // 维度操作需要当前资料可读，且不能通过改写单头绕过。
        require(fields.canView(RESOURCE, dimension.getField()) && fields.canEdit(RESOURCE, dimension.getField()));
        var source = row.getSource();
        // 按维度校验，质量审核不要求开放成本价。
        String prior = switch (dimension) {
            case QUALITY -> {
                // 来源实际存在的质量资料都必须有查看权。
                require(qualityVisible(source));
                yield row.getQualityState();
            }
            case COLOR -> {
                require(fields.canView(FABRIC.resource, "colors"));
                yield row.getColorState();
            }
            case PRICE -> {
                require(fields.canView(FABRIC.resource, "costPrice"));
                yield row.getPriceState();
            }
        };
        // 已通过无论审批或驳回均不可覆盖，驳回后允许重新审批。
        check(undecided(prior),
                "选中明细的" + dimension.getDesc() + "已通过或状态已变化，请重新选择");
    }

    /**
     * 全量核对后按维度追加条件及赋值 -> 清理旧的意见或审批人 -> 以行版本更新当前一行。
     * @param doc 已锁定的待审核开发单
     * @param original 原始选中行
     * @param input 本次各行共同选择的维度和意见
     * @param decision 操作入口决定的结论
     */
    private void writeDecision(DevelopmentEntity doc, DevelopmentLineEntity original,
            DevelopmentLineActionDTO input, DevelopmentDecision decision) {
        // 通过清空驳回意见，驳回则清空通过人及时间。
        boolean approved = decision == DevelopmentDecision.APPROVED;
        var actor = approved ? RequestUtil.getRequestUserId() : null;
        var time = approved ? DateUtil.now() : null;
        String reason = approved ? null : input.getReason().strip();
        // 未选维度不出现在 UPDATE 语句中。
        var update = lineCondition(doc, original);
        for (var dimension : input.getDimensions()) {
            // 只为本次勾选的维度登记原状态、结论和对应审计资料。
            switch (dimension) {
                case QUALITY -> update.eq(DevelopmentLineEntity::getQualityState, original.getQualityState())
                        .set(DevelopmentLineEntity::getQualityState, decision.name())
                        .set(DevelopmentLineEntity::getQualityBy, actor)
                        .set(DevelopmentLineEntity::getQualityTime, time)
                        .set(DevelopmentLineEntity::getQualityReason, reason);
                case COLOR -> update.eq(DevelopmentLineEntity::getColorState, original.getColorState())
                        .set(DevelopmentLineEntity::getColorState, decision.name())
                        .set(DevelopmentLineEntity::getColorBy, actor)
                        .set(DevelopmentLineEntity::getColorTime, time)
                        .set(DevelopmentLineEntity::getColorReason, reason);
                case PRICE -> update.eq(DevelopmentLineEntity::getPriceState, original.getPriceState())
                        .set(DevelopmentLineEntity::getPriceState, decision.name())
                        .set(DevelopmentLineEntity::getPriceBy, actor)
                        .set(DevelopmentLineEntity::getPriceTime, time)
                        .set(DevelopmentLineEntity::getPriceReason, reason);
            }
        }
        // 版本由 MyBatis-Plus 乐观锁插件递增，不确定写入一行则整批回滚。
        var patch = new DevelopmentLineEntity();
        patch.setVersion(original.getVersion());
        RequestUtil.verifyCurrentSession();
        check(lines.update(patch, update) == 1, "开发明细已变化，请刷新后重新选择");
    }

    /**
     * 锁定草稿 -> 验证全部选中维度和来源 -> 逐行办理 -> 最后推进父单版本。
     * @param input 原单及选择项
     * @param decision 由独立审批或驳回入口指定
     */
    private void decide(DevelopmentLineActionDTO input, DevelopmentDecision decision) {
        // 禁止按客户端提供的目标状态分流权限或夹带建档动态数据。
        boolean approved = decision == DevelopmentDecision.APPROVED;
        var doc = lock(input.getId(), input.getVersion(), approved ? "lineApprove" : "lineReject", DRAFT);
        check(input.getDimensions() != null && input.getDimensions().stream().distinct().count() == input.getDimensions().size(),
                "请勾选审批维度，不能重复");
        check(approved ? input.getReason() == null : StringUtils.isNotBlank(input.getReason()),
                approved ? "审批通过不能提交驳回意见" : "请填写驳回意见");
        check(input.getLines().stream().noneMatch(item -> item.getExtensions() != null), "审批不能提交正式建档资料");
        var selected = selected(doc, input);
        // 末行缺权或已通过时，不允许办理前面的行。
        for (var row : selected) {
            for (var dimension : input.getDimensions()) decisionAccess(row, dimension);
        }
        // 所有来源和维度均核验成功后才开始写入。
        for (var row : selected) writeDecision(doc, row, input, decision);
        persist(doc, DRAFT);
    }

    /**
     * 入口决定通过 -> 复核草稿、授权及原行 -> 同事务推进各维度及单头版本。
     * @param input 选中原单、明细和维度
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "审批面料开发明细")
    public void approveLines(DevelopmentLineActionDTO input) {
        // 通过与驳回分属不同操作。
        decide(input, DevelopmentDecision.APPROVED);
    }

    /**
     * 入口决定驳回 -> 核实可修改维度及意见 -> 同事务记录选中行的意见。
     * @param input 选中原单、明细、维度和原因
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "驳回面料开发明细")
    public void rejectLines(DevelopmentLineActionDTO input) {
        // 驳回不能覆盖已经通过的维度。
        decide(input, DevelopmentDecision.REJECTED);
    }

    /**
     * 核实临时原值和目标填写权 -> 组装正式新增模型 -> 验证所有公共建档入口约束。
     * @param source 数据库原始临时料
     * @param target 当前行的正式扩展值
     * @return 原面料新增模型，不复用临时码或任何历史主键
     */
    private MaterialItemAddDTO formalInput(DevelopmentTemporaryEntity source, DevelopmentLineActionDTO.Target target) {
        // 目标建档前逐项核验真实非空值，任何不可见的值都不能复制或无声丢弃。
        require(sourceFields(source));
        var input = BeanUtil.copy(source, MaterialItemAddDTO.class);
        // 正式档案的多规格、色号使用与常规新增相同的输入结构。
        if (source.getSpec() != null) input.setSpecifications(List.of(source.getSpec()));
        input.setColors(temporaryColors(source.getColors()));
        input.setExtensions(target.getExtensions());
        // 内部调用不走控制器参数校验，完整复用正式新增校验。
        check(BeanUtil.verify(input) == null, "临时面料资料不符合正式建档要求");
        return input;
    }

    /**
     * 检查正式新增授权 -> 锁单、核对全部行 -> 调用受审计的原始建档服务 -> 关联新档案并推进版本。
     * @param input 待建档的已保存行，不能携带审批维度或覆盖正式物料编码
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "正式建档面料开发明细")
    public void archiveLines(DevelopmentLineActionDTO input) {
        // 开放应用还必须获准直接新增正式面料。使用该路径的字段交集逐项检查目标。
        RequestUtil.requireOpenRoute("POST /openapi/material/item");
        require(allowed(FABRIC.permission + "add") && canSource() && fields.canView(RESOURCE, "archived"));
        check(input.getDimensions() == null && input.getReason() == null, "正式建档不能夹带审批结论");
        var doc = lock(input.getId(), input.getVersion(), "archive", DRAFT);
        var selected = selected(doc, input);
        // 先核完整批次，禁止重试时同名覆盖或新发重复档案。
        var prepared = new ArrayList<MaterialItemAddDTO>();
        for (int i = 0; i < selected.size(); i++) {
            var line = selected.get(i);
            check(line.getMaterialId() == null, "选中明细已有正式面料，请重新选择");
            prepared.add(formalInput(line.getSource(), input.getLines().get(i)));
        }
        for (int i = 0; i < selected.size(); i++) {
            // 强制使用面料服务的正式新增入口，统一核实分类、单位、选商、动态字段和发号。
            var source = prepared.get(i);
            RequestUtil.verifyCurrentSession();
            String materialId = FABRIC.withImportTarget(() -> archive.create(source));
            // 更新范围、旧版本和空建档关联共同防止重复办理。
            var line = selected.get(i);
            var patch = new DevelopmentLineEntity();
            patch.setVersion(line.getVersion());
            patch.setMaterialId(Long.valueOf(materialId));
            check(lines.update(patch, lineCondition(doc, line).isNull(DevelopmentLineEntity::getMaterialId)) == 1,
                    "开发明细建档状态已变化，请刷新");
        }
        // 明细变化同时推进单头版本，不改变单头审批进度。
        persist(doc, DRAFT);
    }

    /** 锁定审核原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "审核面料开发单")
    public void approve(DevelopmentActionDTO input) {
        // 仅允许从 DRAFT 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "approve", DRAFT);
        // 审核时再次确认面料处于启用状态和字段规则有效。
        lockSource(row.getMaterialId(), true, null);
        // 逐行决策和单头审批相互独立，只禁止审核已失效的正式来源。
        check(row.getLockedLines().stream().map(DevelopmentLineEntity::getMaterial).filter(Objects::nonNull)
                .noneMatch(material -> Boolean.TRUE.equals(material.getDisabledFlag())), "已有建档面料停用，请先核对来源");
        design.validateRequired(RESOURCE, row, null);
        row.setStatus(APPROVED.name());
        persist(row, DRAFT);
    }

    /** 锁定撤审原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "撤审面料开发单")
    public void revoke(DevelopmentActionDTO input) {
        // 仅允许从 APPROVED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "revoke", APPROVED);
        // 旧版明细已正式建档后禁止撤审，不把单头普通关联误作已发档案。
        check(row.getLockedLines().stream().noneMatch(line -> line.getMaterialId() != null),
                "已有开发明细正式建档，不能撤审");
        row.setStatus(DRAFT.name());
        persist(row, APPROVED);
    }

    /** 锁定结案原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "结案面料开发单")
    public void close(DevelopmentActionDTO input) {
        // 仅允许从 APPROVED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "close", APPROVED);
        row.setStatus(CLOSED.name());
        persist(row, APPROVED);
    }

    /** 锁定重开原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "重开面料开发单")
    public void reopen(DevelopmentActionDTO input) {
        // 仅允许从 CLOSED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "reopen", CLOSED);
        row.setStatus(APPROVED.name());
        persist(row, CLOSED);
    }

    /**
     * 登记面料开发单的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.materialDevelopment);
    }

    /**
     * 验证面料开发单主键所属的可见记录。
     * 执行流程：复核开发单、关联面料与全部临时料行的可见条件 -> 空请求只校验授权 -> 有键时按部门或本人范围只返回开发单键。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 旧独立开发单可单独查看。关联权限只计算在有效查询条件内，不借助来源档案号猜开发单。
        require(module == PageModule.materialDevelopment && allowed(PREFIX + "query"));
        if (ids.isEmpty()) return List.of();
        // 共用详情的来源范围，任一明细失权时整张开发单排除。
        var query = visible().select(DevelopmentEntity::getId).in(DevelopmentEntity::getId, ids);
        // 仅向动态字段回填流程交付授权后的开发单头键。
        return dao.selectList(scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId))
                .stream().map(DevelopmentEntity::getId).toList();
    }
}
