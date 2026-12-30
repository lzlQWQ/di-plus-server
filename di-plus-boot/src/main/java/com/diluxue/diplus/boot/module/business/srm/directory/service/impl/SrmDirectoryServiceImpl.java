package com.diluxue.diplus.boot.module.business.srm.directory.service.impl;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryAddDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.SrmDirectoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.query.SrmDirectoryQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftEntity;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryDao;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.service.SrmDirectoryService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 固定主类、一级与规范二级组成供货路径。既有物料树、工艺说明仅作来源，绝不回写。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SrmDirectoryServiceImpl extends ServiceImpl<SrmDirectoryDao, SrmDirectoryEntity>
        implements SrmDirectoryService, PageRecords.ReferenceSource {
    /** 公司共享的目录字段与布局资源。 */
    private static final String RESOURCE = "srmDirectory";
    /** 冲突消息不泄露已有档案及映射的原值。 */
    private static final String CONFLICT = "规范编码、完整路径或来源映射已存在，请核对";
    /** 手工编码既不能先裁剪再校验，也不能被特殊字符干扰。 */
    private static final String RESERVED = "/*?~";

    private final FieldAccess access;
    private final PageDesignService pages;
    private final SrmDirectoryNodeDao nodes;
    private final MaterialCategoryService materials;
    private final ProductCraftService crafts;
    private final BizNoUtil numbers;
    private final Validator validator;

    /** 声明供货分类主档来源，不查询材料或工艺映射子行。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅登记本服务原有的动态字段资源。
        return Set.of(PageModule.srmDirectory);
    }

    /**
     * 复核查询权 -> 使用公司共享主表按请求主键批量取交集，不查询材料或工艺映射子行。
     *
     * @param module 供货分类来源
     * @param ids 引用入口已校验并去重的本地主键
     * @return 仍存在且可见的供货分类主键
     * @throws BusinessException 来源不匹配或缺少查询权限
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 与原详情共用查询权，空列表仅核验访问资格。
        require(module == PageModule.srmDirectory && allowed(module.queryPermission()));
        if (ids.isEmpty()) return List.of();
        // 一次只查询主键，不查询材料或工艺映射子行。
        return super.list(Wrappers.lambdaQuery(SrmDirectoryEntity.class)
                        .select(SrmDirectoryEntity::getId).in(SrmDirectoryEntity::getId, ids))
                .stream().map(SrmDirectoryEntity::getId).toList();
    }

    /** 复用表头与动态筛选 -> 分页计数 -> 附加当前页映射与授权家数。 */
    @Override
    public PageResult<SrmDirectoryVO> queryPage(SrmDirectoryQueryDTO input) {
        // 防止通过分页参数请求非分页全量数据或传入白名单以外的排序表达式。
        check(input.getPageNum() > 0 && input.getPageSize() > 0, "分页参数错误");
        input.setSortItemList(null);
        // 普通与动态筛选同时进入分页 SQL。
        Page<SrmDirectoryEntity> page = super.page(PageUtil.convert2PageQuery(input), filter(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 复用相同筛选 -> 返回供货树的规范末级。 */
    @Override
    public List<SrmDirectoryVO> queryList(SrmDirectoryQueryDTO input) {
        // 树不分页，主类、一级和角色由已有路径派生。
        return views(super.list(filter(input)), false);
    }

    /** 查询公司目录 -> 复核权限 -> 按主键补全授权原名称。 */
    @Override
    public SrmDirectoryVO queryDetail(Long id) {
        // 业务内联查时仍验证目录来源。
        require(allowed("srm:directory:query"));
        return views(List.of(load(id, null)), true).get(0);
    }

    /** 先验主字段权限 -> 加入动态筛选条件，树与分页使用同一结果。 */
    private LambdaQueryWrapper<SrmDirectoryEntity> filter(SrmDirectoryQueryDTO input) {
        // 避免过滤内容、关键词写入应用日志。
        log.info("供货分类 - 查询目录, userId: {}", RequestUtil.getRequestUserId());
        return pages.restrict(input.toWrapper(), RESOURCE, input.getExtensionFilter());
    }

    /** 上级及名称均可见才拼接路径 -> 仅返回启用的可选末级。 */
    @Override
    public List<SelectOptionVO> queryOptions(SrmDirectoryQueryDTO input) {
        // 路径缺段会造成异父同名歧义，缺权时拒绝选择。
        require(visible(RESOURCE, "enabled", "mainName", "firstName", "name"));
        var query = filter(input).eq(SrmDirectoryEntity::getEnabled, true)
                .select(SrmDirectoryEntity::getId, SrmDirectoryEntity::getMainName,
                        SrmDirectoryEntity::getFirstName, SrmDirectoryEntity::getName);
        // 不拼接用户无权查看的编码。
        return super.list(query).stream().map(row -> new SelectOptionVO(row.getId(),
                String.join(" / ", row.getMainName(), row.getFirstName(), row.getName()))).toList();
    }

    /** 读取类别身份 -> 判定档案和组合权 -> 仅下钻当前有效名单。 */
    @Override
    public List<SrmDirectoryVO.Partner> queryPartners(Long id) {
        // 名单中包含每种状态，所有对应的分类统计字段均需可见。
        require(visible(RESOURCE, "partnerCount", "pausedCount", "eliminatedCount", "selectableCount")
                && canCount(load(id, null)) && canSeeSelection());
        log.info("供货分类 - 联查名单, id: {}", id);
        return super.baseMapper.queryPartners(id);
    }

    /** 根据目录主类选择来源档案 -> 检查授权，避免从统计反推无权供方。 */
    private boolean canCount(SrmDirectoryEntity row) {
        // 加工厂与供应商的角色、操作权和字段权独立登记。
        var type = isFactory(row) ? PartnerArchiveEnum.FACTORY : PartnerArchiveEnum.SUPPLIER;
        boolean readable = (access.canView(RESOURCE, "partnerCount") || access.canView(RESOURCE, "pausedCount")
                || access.canView(RESOURCE, "eliminatedCount") || access.canView(RESOURCE, "selectableCount"))
                && visible(RESOURCE, "mainName", "enabled") && allowed(type.getQueryPermission())
                && visible(type.getFieldResourceCode(), "name", "code", "status")
                && allowed("srm:relation:query")
                && visible("srmRelation", "archiveId", "categoryId", "enabled", "cooperationState");
        if (readable) {
            // 开放平台应用必须同时具备关联来源的查询许可。
            RequestUtil.requireOpenRoute("GET /openapi/srm/relation/page");
            RequestUtil.requireOpenRoute(type == PartnerArchiveEnum.SUPPLIER
                    ? "GET /openapi/partner/supplier/page" : "GET /openapi/partner/factory/page");
        }
        return readable;
    }

    /** 除有效关系外还要判断清退、供货范围 -> 只有来源可见时才展示可选家数。 */
    private boolean canSeeSelection() {
        if (!access.canView(RESOURCE, "selectableCount") || !allowed("srm:profile:query")
                || !visible("srmProfile", "supplyType", "exited")) return false;
        // 主档扩展不随旧档案查询自动开放。
        RequestUtil.requireOpenRoute("GET /openapi/srm/profile/page");
        return true;
    }

    /** 批量读取当前映射、历史使用及家数 -> 逐个裁剪来源 -> 填充动态值。 */
    private List<SrmDirectoryVO> views(List<SrmDirectoryEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 目录和使用状态按本次命中主键加载，避免逐条查库。
        var ids = rows.stream().map(SrmDirectoryEntity::getId).toList();
        var grouped = nodes.selectList(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                        .in(SrmDirectoryNodeEntity::getCategoryId, ids).orderByAsc(SrmDirectoryNodeEntity::getId))
                .stream().collect(Collectors.groupingBy(SrmDirectoryNodeEntity::getCategoryId));
        // 已有供货组合或询价的分类保留引用锁，发号来源不决定修改权。
        var used = new HashSet<>(super.baseMapper.usedIds(ids));
        // 每种档案身份至多核验一次来源权限，避免逐行查询应用授权。
        var permissions = new HashMap<Boolean, Boolean>();
        var authorized = rows.stream().filter(row -> permissions.computeIfAbsent(isFactory(row), key -> canCount(row)))
                .map(SrmDirectoryEntity::getId).toList();
        // 缺权省略，已授权但没有关联供方则显示零。
        Map<Long, SrmDirectoryVO> counts = authorized.isEmpty() ? Map.of() : super.baseMapper.countPartners(authorized)
                .stream().collect(Collectors.toMap(SrmDirectoryVO::getId, Function.identity()));
        // 查询当前结果涉及的来源一次，避免按目录逐条重复判断开放应用权限。
        boolean selectable = !authorized.isEmpty() && canSeeSelection();
        boolean showMaterial = access.canView(RESOURCE, "materialCategoryIds")
                && (grouped.values().stream().flatMap(List::stream).noneMatch(n -> n.getMaterialCategoryId() != null)
                || canReadMaterials());
        boolean showCraft = access.canView(RESOURCE, "craftIds")
                && (grouped.values().stream().flatMap(List::stream).noneMatch(n -> n.getCraftId() != null)
                || canReadCrafts());
        var result = new ArrayList<SrmDirectoryVO>();
        for (var row : rows) {
            // 裁剪前恢复完整映射，保证视图不会改变持久化对象。
            SrmDirectorySnapshotProvider.hydrate(row, grouped.getOrDefault(row.getId(), List.of()));
            var view = BeanUtil.copy(row, SrmDirectoryVO.class);
            view.setCodeLocked(used.contains(row.getId()));
            if (permissions.get(isFactory(row))) {
                // SQL 结果缺行表示关系为零，权限不足不进入这个分支。
                var count = counts.get(row.getId());
                view.setPartnerCount(count == null ? 0 : count.getPartnerCount());
                view.setPausedCount(count == null ? 0 : count.getPausedCount());
                view.setEliminatedCount(count == null ? 0 : count.getEliminatedCount());
                if (selectable) view.setSelectableCount(count == null ? 0 : count.getSelectableCount());
            }
            // 原资料的来源权限不可由规范目录权限代替。
            attachSources(view, detail, showMaterial, showCraft);
            result.add(view);
        }
        // 主表动态值仅在已有权访问的行内加载。
        pages.fill(RESOURCE, result);
        return result;
    }

    /** 过滤原节点和工艺读取权 -> 单条详情按键关联最新授权名称。 */
    private void attachSources(SrmDirectoryVO view, boolean detail, boolean showMaterial, boolean showCraft) {
        // 原节点及工艺名称必须同时通过来源和目录权限。
        if (!showMaterial) {
            view.setMaterialCategoryIds(null);
        } else if (detail && !view.getMaterialCategoryIds().isEmpty()) {
            // 按持久化顺序回填原节点，同名不同键不会合并。
            var names = materials.lambdaQuery().select(MaterialCategoryEntity::getId, MaterialCategoryEntity::getName)
                    .in(MaterialCategoryEntity::getId, view.getMaterialCategoryIds()).list().stream()
                    .collect(Collectors.toMap(MaterialCategoryEntity::getId, MaterialCategoryEntity::getName));
            view.setMaterialCategoryNames(view.getMaterialCategoryIds().stream().map(names::get).toList());
        }
        if (!showCraft) {
            view.setCraftIds(null);
        } else if (detail && !view.getCraftIds().isEmpty()) {
            // 仅取工艺名称，图片及私有附件不进入目录。
            var names = crafts.lambdaQuery().select(ProductCraftEntity::getId, ProductCraftEntity::getName)
                    .in(ProductCraftEntity::getId, view.getCraftIds()).list().stream()
                    .collect(Collectors.toMap(ProductCraftEntity::getId, ProductCraftEntity::getName));
            view.setCraftNames(view.getCraftIds().stream().map(names::get).toList());
        }
    }

    /** 定位记录 -> 编辑时锁定版本与来源，查询时仅取当前行。 */
    private SrmDirectoryEntity load(Long id, Integer version) {
        // 当前读避免审计快照带来的事务早期一致性视图影响编辑。
        var row = super.lambdaQuery().eq(SrmDirectoryEntity::getId, id).last(version != null, "FOR UPDATE").one();
        check(row != null, "供货分类不存在");
        if (version != null) {
            // 映射与目录共同使用主档版本。
            conflictUnless(version.equals(row.getVersion()));
            SrmDirectorySnapshotProvider.hydrate(row, nodes.selectList(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                    .eq(SrmDirectoryNodeEntity::getCategoryId, id).orderByAsc(SrmDirectoryNodeEntity::getId)
                    .last("FOR UPDATE")));
        }
        return row;
    }

    /** 校验字段和来源 -> 发号或保留原码 -> 同事务写入目录、对应关系和动态值。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_DIRECTORY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增供货分类")
    public String create(SrmDirectoryAddDTO input) {
        // 先验证手工编码及关联权限，预检不消耗号码。
        var row = prepare(input, true);
        row.setAutoCode(StringUtils.isEmpty(row.getCode()));
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.SRM_DIRECTORY));
        // 所有校验在主表首次写入前完成，防止等待行锁期间权限发生变化。
        RequestUtil.verifyCurrentSession();
        try {
            // 主键由 MP 写入后供映射和扩展共用。
            check(super.save(row), "供货分类保存失败");
            saveNodes(row, null);
        } catch (DuplicateKeyException duplicate) {
            // 同步并发创建由数据库唯一键兜底。
            throw duplicateError();
        }
        // 即使没有提交扩展也必须检查必填规则。
        pages.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("供货分类 - 新建, id: {}", row.getId());
        return row.getId().toString();
    }

    /** 分别检查新增和查看权 -> 使用同一组规则校验正式创建与预检。 */
    private SrmDirectoryEntity prepare(SrmDirectoryAddDTO input, boolean locking) {
        // 预检批次中每个内嵌对象也要检查必填和选择性字段的授权。
        for (var key : List.of("mainName", "firstName", "name", "importance")) requireCreate(key);
        if (!StringUtils.isEmpty(input.getCode())) requireCreate("code");
        if (input.getRemark() != null) requireCreate("remark");
        if (input.getMaterialCategoryIds() != null) requireCreate("materialCategoryIds");
        if (input.getCraftIds() != null) requireCreate("craftIds");
        if (input.getAliases() != null) requireCreate("aliases");
        // 新建统一启用，后续启停由独立动作控制。
        var row = BeanUtil.copy(input, SrmDirectoryEntity.class);
        row.setEnabled(true);
        row.setVersion(0);
        validate(row, null, locking);
        return row;
    }

    /** 锁定并合并有权字段 -> 检查已用编码和节点 -> 原子更新版本、映射及扩展。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_DIRECTORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改供货分类")
    public void update(SrmDirectoryUpdateDTO input) {
        // 保留旧客户端未提交、新授权不可写及已隐藏的字段。
        var old = load(input.getId(), input.getVersion());
        var merged = access.merge(BeanUtil.copy(old, SrmDirectoryUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, SrmDirectoryEntity.class);
        row.setEnabled(old.getEnabled());
        row.setAutoCode(old.getAutoCode());
        // 使用历史组合锁定编码与主类，允许原路径内的显示名称修订。
        boolean codeChanged = !Objects.equals(old.getCode(), row.getCode());
        boolean mainChanged = !Objects.equals(old.getMainName(), row.getMainName());
        if (codeChanged || mainChanged) {
            check(!codeChanged || StringUtils.isNotEmpty(row.getCode()), "规范二级编码不可清空");
            // 分类锁之前可能已经读取过审计快照，必须重新读取已提交的使用情况。
            check(!super.baseMapper.referenced(row.getId()), "已有供货组合或询价，不能变更编码或主分类");
        }
        // 按合并后的最终值校验，授权字段允许主动清空。
        validate(row, old, true);
        RequestUtil.verifyCurrentSession();
        boolean dynamic = pages.save(RESOURCE, old.getId(), input.getExtensions(), false);
        // 仅在真实变更时提升版本，无变化不刷新审计字段。
        if (!dynamic && BeanUtil.copy(row, SrmDirectoryUpdateDTO.class)
                .equals(BeanUtil.copy(old, SrmDirectoryUpdateDTO.class))) return;
        // 利用带版本的增量写入保留历史空值并支持真正清除可空列。
        var patch = new SrmDirectoryEntity();
        patch.setVersion(input.getVersion());
        var update = Wrappers.lambdaUpdate(SrmDirectoryEntity.class)
                .eq(SrmDirectoryEntity::getId, old.getId())
                .set(codeChanged, SrmDirectoryEntity::getCode, row.getCode())
                .set(codeChanged, SrmDirectoryEntity::getAutoCode, false)
                .set(mainChanged, SrmDirectoryEntity::getMainName, row.getMainName())
                .set(!Objects.equals(old.getName(), row.getName()), SrmDirectoryEntity::getName, row.getName())
                .set(!Objects.equals(old.getFirstName(), row.getFirstName()), SrmDirectoryEntity::getFirstName, row.getFirstName())
                .set(!Objects.equals(old.getImportance(), row.getImportance()), SrmDirectoryEntity::getImportance, row.getImportance())
                .set(!Objects.equals(old.getRemark(), row.getRemark()), SrmDirectoryEntity::getRemark, row.getRemark())
                .set(!Objects.equals(old.getMaterialCategoryId(), row.getMaterialCategoryId()),
                        SrmDirectoryEntity::getMaterialCategoryId, row.getMaterialCategoryId());
        try {
            // 版本冲突回滚扩展，唯一键冲突同时回滚映射。
            conflictUnless(super.update(patch, update));
            saveNodes(row, old);
        } catch (DuplicateKeyException duplicate) {
            throw duplicateError();
        }
        log.info("供货分类 - 修改, id: {}", row.getId());
    }

    /** 独立核验启停动作与字段 -> 锁定原状态 -> 启用时重新检查关联 -> 条件更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SRM_DIRECTORY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "启停供货分类")
    public void updateStatus(SrmDirectoryUpdateDTO.Status input) {
        // 启停不允许修改路径、名称或其他业务字段。
        access.requireEdit(RESOURCE, "enabled");
        var row = load(input.getId(), input.getVersion());
        if (input.getEnabled().equals(row.getEnabled())) return;
        // 停用保留历史，重新启用需确保来源链仍有效。
        if (input.getEnabled()) validateSources(row, true);
        var patch = new SrmDirectoryEntity();
        patch.setEnabled(input.getEnabled());
        patch.setVersion(input.getVersion());
        // 同时校验原状态及版本，避免旧页面覆盖其他管理员修改。
        RequestUtil.verifyCurrentSession();
        conflictUnless(super.lambdaUpdate().eq(SrmDirectoryEntity::getId, row.getId())
                .eq(SrmDirectoryEntity::getEnabled, row.getEnabled()).update(patch));
        log.info("供货分类 - 启停, id: {}", row.getId());
    }

    /** 检查原始编码 -> 规范名称和别名 -> 验证路径唯一、来源有效、字段规则。 */
    private void validate(SrmDirectoryEntity row, SrmDirectoryEntity old, boolean locking) {
        // 必须先检查原始输入，禁止裁剪后再比较。
        validateCode(row.getCode());
        row.setFirstName(row.getFirstName().strip());
        row.setName(row.getName().strip());
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        // 未填来源时允许先建立独立目录，待人工复核再追加对应。
        row.setMaterialCategoryIds(orEmpty(row.getMaterialCategoryIds()));
        row.setCraftIds(orEmpty(row.getCraftIds()));
        row.setAliases(orEmpty(row.getAliases()).stream().map(String::strip).toList());
        row.setMaterialCategoryId(row.getMaterialCategoryIds().isEmpty() ? null : row.getMaterialCategoryIds().get(0));
        // 同一父路径内二级名称不得重复，异父同名允许。
        check(!super.lambdaQuery().ne(old != null, SrmDirectoryEntity::getId, row.getId())
                .eq(SrmDirectoryEntity::getMainName, row.getMainName())
                .eq(SrmDirectoryEntity::getFirstName, row.getFirstName())
                .eq(SrmDirectoryEntity::getName, row.getName()).exists(), "供货分类完整路径重复");
        if (StringUtils.isNotEmpty(row.getCode())) {
            check(!super.lambdaQuery().ne(old != null, SrmDirectoryEntity::getId, row.getId())
                    .eq(SrmDirectoryEntity::getCode, row.getCode()).exists(), "规范二级编码重复");
        }
        // 每种原标识仅允许关联一个当前末级。无关字段变动无需重新取得来源写权。
        if (old == null || !Objects.equals(old.getMaterialCategoryIds(), row.getMaterialCategoryIds())
                || !Objects.equals(old.getCraftIds(), row.getCraftIds())
                || !Objects.equals(old.getMainName(), row.getMainName())) {
            // 停用中的目录仅能移除旧映射，不能成为新的映射目标。
            if (old != null && !old.getEnabled()) {
                check(old.getMaterialCategoryIds().containsAll(row.getMaterialCategoryIds())
                        && old.getCraftIds().containsAll(row.getCraftIds()), "新增映射前请先启用供货分类");
            }
            if (old != null && !old.getMaterialCategoryIds().isEmpty()) require(canReadMaterials());
            if (old != null && !old.getCraftIds().isEmpty()) require(canReadCrafts());
            validateSources(row, locking);
        }
        // 别名只用于人工查对，不通过名称自动挂接旧资料。
        if (old == null || !row.getAliases().equals(old.getAliases())) {
            // 新别名也不可指向停用目录。
            check(old == null || old.getEnabled() || old.getAliases().containsAll(row.getAliases()),
                    "新增别名前请先启用供货分类");
            distinct(row.getAliases());
            if (!row.getAliases().isEmpty()) check(!nodes.exists(other(row)
                    .in(SrmDirectoryNodeEntity::getAliasName, row.getAliases())), "别名已对应其他规范分类，请以完整路径区分");
        }
        // 公司配置的额外必填及值规则独立于内置约束。
        pages.validateRequired(RESOURCE, row, old);
    }

    /** 保留旧编码内部格式 -> 检查首尾空白、保留符号和长度 -> 空缺时由发号器补齐。 */
    static void validateCode(String code) {
        if (StringUtils.isEmpty(code)) return;
        // 包含全角空格、不换行空格等 Unicode 空白，不改变有效字符。
        check(!blank(code.codePointAt(0)) && !blank(code.codePointBefore(code.length())),
                "规范二级编码首尾不能有空白");
        check(code.chars().noneMatch(c -> RESERVED.indexOf(c) >= 0), "规范二级编码不能含 /、*、?、~");
    }

    /** Unicode 空白分类含普通换行 -> 追加不换行空格等分隔符。 */
    private static boolean blank(int value) {
        return Character.isWhitespace(value) || Character.isSpaceChar(value) || value == '\uFEFF';
    }

    /** 先核对身份 -> 互斥检查物料和工艺 -> 校验原节点有效性与唯一对应。 */
    private void validateSources(SrmDirectoryEntity row, boolean locking) {
        if (!row.getMaterialCategoryIds().isEmpty()) {
            // 仅原料厂允许按物料节点维护对应。
            require(canReadMaterials());
            check(!isFactory(row), "加工厂须按工艺对应，不能关联物料节点");
            distinct(row.getMaterialCategoryIds());
            check(!nodes.exists(other(row).in(SrmDirectoryNodeEntity::getMaterialCategoryId,
                    row.getMaterialCategoryIds())), "原物料节点已对应其他规范分类");
            // 按主键稳定加锁，逐个检查父链，避免名称相同导致自动合并。
            for (var node : row.getMaterialCategoryIds().stream().sorted().toList()) {
                validateChain(node, row.getMainName(), locking);
            }
        }
        if (!row.getCraftIds().isEmpty()) {
            // 加工能力只关联真实工艺，不可关联工艺说明的分类标题。
            require(canReadCrafts());
            check(isFactory(row), "原料厂不能关联加工工艺");
            distinct(row.getCraftIds());
            check(!nodes.exists(other(row).in(SrmDirectoryNodeEntity::getCraftId,
                    row.getCraftIds())), "工艺已对应其他规范分类");
            // 锁定原始工艺，防止检查通过后被删除。
            var valid = crafts.lambdaQuery().select(ProductCraftEntity::getId)
                    .in(ProductCraftEntity::getId, row.getCraftIds()).orderByAsc(ProductCraftEntity::getId)
                    .last(locking, "FOR SHARE").list();
            check(valid.size() == row.getCraftIds().size(), "工艺不存在或已移除");
        }
    }

    /** 读取原节点 -> 沿父链校验启用和类型一致 -> 拦截断链与循环，根节点结束。 */
    private void validateChain(Long id, String mainName, boolean locking) {
        // 节点而非名称用作去重键，允许原树多层或异父同名。
        var seen = new HashSet<Long>();
        Long kind = null;
        while (id != null) {
            check(seen.add(id), "原物料分类存在父链循环");
            // 正式提交读取共享锁，预检不锁物料和类型，保存时重复核实。
            var node = materials.lambdaQuery().select(MaterialCategoryEntity::getId,
                            MaterialCategoryEntity::getParentId, MaterialCategoryEntity::getKindId,
                            MaterialCategoryEntity::getDisabledFlag)
                    .eq(MaterialCategoryEntity::getId, id).last(locking, "FOR SHARE").one();
            check(node != null && Boolean.FALSE.equals(node.getDisabledFlag()), "原物料分类或其父级不存在或已停用");
            if (kind == null) {
                // 按物料类型的稳定字典值匹配主分类，禁止按名称猜测类别。
                kind = node.getKindId();
                String value = super.baseMapper.kindValue(kind, locking);
                check(StringUtils.isNotBlank(value) && SrmMainEnum.forKind(value).getValue().equals(mainName),
                        "物料类型无效或与主分类不一致");
            }
            check(kind.equals(node.getKindId()), "原物料分类父链的类型不一致");
            id = node.getParentId();
        }
    }

    /** 新建检查全部目录 -> 编辑排除当前所属分类，允许保留原映射。 */
    private LambdaQueryWrapper<SrmDirectoryNodeEntity> other(SrmDirectoryEntity row) {
        return Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                .ne(row.getId() != null, SrmDirectoryNodeEntity::getCategoryId, row.getId());
    }

    /** 对比三个映射集合 -> 仅替换有差异的分组 -> 主版本和所有行一同提交。 */
    private void saveNodes(SrmDirectoryEntity row, SrmDirectoryEntity old) {
        // 物料、工艺和别名分别控制权限，单组变化不得重建未提交的分组。
        boolean material = old == null || !row.getMaterialCategoryIds().equals(old.getMaterialCategoryIds());
        boolean craft = old == null || !row.getCraftIds().equals(old.getCraftIds());
        boolean alias = old == null || !row.getAliases().equals(old.getAliases());
        if (old != null && (material || craft || alias)) {
            // 映射表无独立明细动态值，当前集合由主表版本和唯一键保护，审计留原值。
            nodes.delete(Wrappers.lambdaQuery(SrmDirectoryNodeEntity.class)
                    .eq(SrmDirectoryNodeEntity::getCategoryId, row.getId())
                    .and(group -> {
                        if (material) group.or().isNotNull(SrmDirectoryNodeEntity::getMaterialCategoryId);
                        if (craft) group.or().isNotNull(SrmDirectoryNodeEntity::getCraftId);
                        if (alias) group.or().isNotNull(SrmDirectoryNodeEntity::getAliasName);
                    }));
        }
        // 主键顺序保留由用户指定的首选节点。
        if (material) row.getMaterialCategoryIds().forEach(id -> insert(row.getId(), id, null, null));
        if (craft) row.getCraftIds().forEach(id -> insert(row.getId(), null, id, null));
        if (alias) row.getAliases().forEach(value -> insert(row.getId(), null, null, value));
    }

    /** 按类型填入唯一来源 -> 写入当前映射，重复交由事务拒绝。 */
    private void insert(Long category, Long material, Long craft, String alias) {
        // 一行只表达一种来源，数据库同时校验互斥性。
        var item = new SrmDirectoryNodeEntity();
        item.setCategoryId(category);
        item.setMaterialCategoryId(material);
        item.setCraftId(craft);
        item.setAliasName(alias);
        check(nodes.insert(item) == 1, "保存供货分类对应关系失败");
    }

    /** 逐行验证权限及录入规则 -> 按独立键检查批内重复 -> 返回每行结果，不写入。 */
    @Override
    public List<SrmDirectoryVO.Check> checkRows(SrmDirectoryAddDTO.Batch input) {
        // 未授权用户不能用预检探测编码、路径、节点是否存在。
        require(allowed("srm:directory:add"));
        var result = new ArrayList<SrmDirectoryVO.Check>();
        // 路径按三段比较，避免名称中的分隔符导致误判。
        Set<Object> seen = new HashSet<>();
        for (var item : input.getRows()) {
            // 保持原文件顺序以及第一条有效记录，错误不回显输入内容。
            String message = "";
            try {
                // 嵌套输入逐行执行与单笔创建相同的长度、必填和枚举校验。
                var errors = validator.validate(item);
                if (errors.isEmpty()) {
                    var row = prepare(item, false);
                    check(item.getExtensions() == null || item.getExtensions().isEmpty(), "预检仅支持目录及映射固定列");
                    checkBatch(row, seen);
                } else {
                    message = errors.iterator().next().getMessage();
                }
            } catch (BusinessException error) {
                // 仅将确定的业务拒绝标到本行，基础设施错误终止全批。
                message = error.getMessage();
            }
            result.add(new SrmDirectoryVO.Check(result.size() + 1, message));
        }
        log.info("供货分类 - 预检, rows: {}", result.size());
        return result;
    }

    /** 各来源独立标记 -> 校验整行所有键 -> 仅成功行加入批次去重集合。 */
    static void checkBatch(SrmDirectoryEntity row, Set<Object> seen) {
        // 使用分域键避免工艺、原节点和别名的数值重叠。
        var keys = new ArrayList<List<?>>();
        keys.add(List.of(row.getMainName(), row.getFirstName(), row.getName()));
        if (StringUtils.isNotEmpty(row.getCode())) keys.add(List.of("code", row.getCode()));
        row.getMaterialCategoryIds().forEach(id -> keys.add(List.of("node", id)));
        row.getCraftIds().forEach(id -> keys.add(List.of("craft", id)));
        row.getAliases().forEach(value -> keys.add(List.of("alias", value)));
        check(keys.stream().noneMatch(seen::contains), "批内编码、完整路径或对应关系重复");
        seen.addAll(keys);
    }

    /** 缺省映射按空集合处理 -> 明确空数组清空，对未提交编辑项已按原值合并。 */
    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    /** 比较原始行数与去重后行数 -> 重复则拒绝，禁止静默删除。 */
    private static void distinct(List<?> values) {
        check(new HashSet<>(values).size() == values.size(), "同一分类中来源节点、工艺或别名重复");
    }

    /** 核对规范主类 -> 确定是否按加工厂权限。 */
    private static boolean isFactory(SrmDirectoryEntity row) {
        return SrmMainEnum.FACTORY.getValue().equals(row.getMainName());
    }

    /** 物料权限和名称可见共同成立 -> 允许引用物料原节点。 */
    private boolean canReadMaterials() {
        if (!allowed("material:category:query") || !access.canView("materialCategory", "name")) return false;
        // 应用未开通物料分类时不能借助目录关联访问。
        RequestUtil.requireOpenRoute("GET /openapi/material/category/page");
        return true;
    }

    /** 工艺权限和名称可见共同成立 -> 允许引用工艺说明。 */
    private boolean canReadCrafts() {
        if (!allowed(ProductArchiveEnums.PERM_CRAFT_QUERY) || !access.canView(ProductArchiveEnums.RESOURCE_CRAFT, "name")) return false;
        // 工艺说明来源也受应用级白名单控制。
        RequestUtil.requireOpenRoute("GET /openapi/product/craft/page");
        return true;
    }

    /** 先校验原字段可见性 -> 再独立校验该字段的新增填写权。 */
    private void requireCreate(String key) {
        require(access.canView(RESOURCE, key));
        access.requireEdit("srmDirectoryCreate", key);
    }

    /** 逐项检查字段查看权 -> 任一不可见则阻断整组派生值。 */
    private boolean visible(String resource, String... keys) {
        for (var key : keys) if (!access.canView(resource, key)) return false;
        return true;
    }

    /** 识别管理员 -> 普通用户按当前有效权限核验，缺失默认拒绝。 */
    private static boolean allowed(String permission) {
        // 复用当前请求授权，不跨账号缓存。
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var granted = RequestUtil.getUserPermission();
        return granted != null && granted.getPermissionList() != null && granted.getPermissionList().contains(permission);
    }

    /** 拒绝无权读写 -> 返回统一无权错误并隐藏来源。 */
    private static void require(boolean granted) {
        if (!granted) {
            log.error("供货分类 - 授权不足, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /** 判断版本或影响行数 -> 并发冲突时整笔回滚。 */
    private static void conflictUnless(boolean success) {
        if (!success) {
            log.error("供货分类 - 并发冲突, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "供货分类已修改，请刷新后重试");
        }
    }

    /** 判断业务条件 -> 仅返回明确的规则提示，不记录受控原值。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            log.error("供货分类 - 校验拒绝, reason: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 捕获唯一键冲突 -> 转为不包含数据库键值的统一错误。 */
    private static BusinessException duplicateError() {
        log.error("供货分类 - 重复写入, userId: {}", RequestUtil.getRequestUserId());
        return new BusinessException(UserErrorCode.PARAM_ERROR, CONFLICT);
    }
}
