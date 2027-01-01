package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity.Line;
import com.diluxue.diplus.boot.module.business.product.pattern.constant.PatternRateUnit;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternQueryDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.vo.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 版单和工艺库共用行校验与工价规则，按固定入口区分字段、状态及范围。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProductPatternService implements PageRecords.ReferenceSource {
    /** 主资源不可由请求体覆盖。 */
    private static final String PATTERN = "productPattern";
    /** 工艺来源对应独立记录范围。 */
    private static final String BANK = "productCraftBank";
    /** 工时及工价可见性须同时复核输入。 */
    private static final List<String> TIME = List.of("actions", "seconds", "frequency");
    /** 版单专属主档输入。 */
    private static final List<String> SPECIAL = List.of("patternCode", "revision", "shape", "itemId", "paperId", "sizes");
    /** 工时和部位特有列不能跨组提交。 */
    private static final List<String> MOTIONS = List.of("sequence", "node", "operation", "motion", "frequency", "seconds", "rate", "rateUnit");
    /** 部位、尺码唯一确定一条比例。 */
    private static final List<String> SIZES = List.of("partName", "sizeName", "measurement", "ratio");
    /** 固定列直接按实体值比较，数值和日期保持原生类型排序。 */
    private static final Map<String, SFunction<ProductPatternEntity, ?>> HEADER_COLUMNS = Map.ofEntries(
            Map.entry("name", ProductPatternEntity::getName),
            Map.entry("category", ProductPatternEntity::getCategory),
            Map.entry("number", ProductPatternEntity::getNumber),
            Map.entry("patternCode", ProductPatternEntity::getPatternCode),
            Map.entry("revision", ProductPatternEntity::getRevision),
            Map.entry("shape", ProductPatternEntity::getShape),
            Map.entry("remark", ProductPatternEntity::getRemark),
            Map.entry("totalSeconds", ProductPatternEntity::getTotalSeconds),
            Map.entry("totalPrice", ProductPatternEntity::getTotalPrice),
            Map.entry("createTime", ProductPatternEntity::getCreateTime),
            Map.entry("updateTime", ProductPatternEntity::getUpdateTime));
    /** 与来源投影、审核展示和审计姓名一致，字段标识不能直接拼为 SQL。 */
    private static final Map<String, String> HEADER_TEXT = Map.of(
            "itemId", "(SELECT pi.code FROM product_item pi WHERE pi.id=product_pattern.item_id AND pi.deleted=0)",
            "bankId", "(SELECT cb.name FROM product_pattern cb WHERE cb.id=product_pattern.bank_id AND cb.kind='BANK' AND cb.deleted=0)",
            "createBy", "(SELECT u.real_name FROM `user` u WHERE u.id=product_pattern.create_by AND u.deleted=0)",
            "updateBy", "(SELECT u.real_name FROM `user` u WHERE u.id=product_pattern.update_by AND u.deleted=0)",
            "approved", "(CASE WHEN approved=1 THEN '已审' ELSE '未审' END)",
            "ieApproved", "(CASE WHEN ie_approved=1 THEN '已审' ELSE '未审' END)");
    /** 只影响新单据，已存版号保持原值。 */
    private static final Key<Boolean> AUTO = Key.flag("patternAutoCode", "版单与版型", "自动生成版号", "新建未填写版号时采用系统单号。");
    /** 工时序号重复时拒绝保存。 */
    private static final Key<Boolean> UNIQUE = Key.flag("patternUniqueSequence", "版单与版型", "工时序号唯一", "同一单据的工艺动作序号不可重复。");
    /** 审核顺序仅在正向审核时校验。 */
    private static final Key<Boolean> IE = Key.flag("patternRequireIe", "版单与版型", "先审工时", "版单审核前必须先完成工时审核。");
    /** 默认沿用整单审批。发起组审后不能跳过部分节点直接整审。 */
    private static final Key<Boolean> NODES = Key.flag("patternRequireNodeApproval", "版单与版型", "先审工艺节点组",
            "版单、工时和工艺库审核前，所有已录入的工艺节点组须已审核。");
    /** 工资取价只适用于已审核的样板进度，独立于生产工票工资。 */
    private static final Key<Boolean> WAGES = Key.flag("patternWagePricing", "版单与版型", "样衣工资按版单取价",
            "批量转工资时可选择同款已审版次，按生产进度节点汇总动作工价生成草稿，不自动发薪。");
    /** 改变精度只在新录入或调整工时后生效。 */
    private static final Key<BigDecimal> DIGITS = Key.decimal("patternTimeDigits", "版单与版型", "标准工时小数位",
            "逐行四舍五入后合计，原已审版本不变。", BigDecimal.valueOf(2)).range("0", "5", "0");

    private final ProductPatternDao dao;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final ProductItemService items;
    private final UserService users;
    private final FileService files;
    private final DataChangeLogDao logs;
    private final BizNoUtil numbers;
    private final ObjectProvider<AutomationService> automation;

    /** 配置注册仅依赖静态定义，避免在公司策略初始化期间构建款号及版单服务。 */
    @Component
    public static final class Registration implements AutomationService.Policies {
        @Override
        public List<Key<?>> keys() {
            return List.of(AUTO, UNIQUE, IE, DIGITS, NODES, WAGES);
        }
    }

    /** 入口白名单 -> 取得独立的记录范围。 */
    private DataScopeTypeEnum scope(String resource) {
        require(PATTERN.equals(resource) || BANK.equals(resource));
        return PATTERN.equals(resource) ? DataScopeTypeEnum.PRODUCT_PATTERN : DataScopeTypeEnum.PRODUCT_CRAFT_BANK;
    }

    /** 固定资源 -> 区分同表的工艺库及版单。 */
    private static String kind(String resource) {
        return PATTERN.equals(resource) ? "PATTERN" : "BANK";
    }

    /** 读取会话权限 -> 用户及应用代办均须满足操作点。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var access = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || access != null && access.getPermissionList() != null && access.getPermissionList().contains(permission);
    }

    /** 对照页面权限前缀 -> 复核当前会话。 */
    private void allow(String resource, String action) {
        require(granted((PATTERN.equals(resource) ? "product:pattern:" : "product:craftBank:") + action));
    }

    /** 当前人未获授权 -> 隐藏记录存在性。 */
    private static void require(boolean ok) {
        if (!ok) {
            log.error("版单与工艺库 - 拒绝访问, 身份: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对版单、来源和字段权限");
        }
    }

    /** 业务规则不成立 -> 回滚整个动作。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("版单与工艺库 - 操作被拒, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 检查查看权 -> 新增取独立授权，编辑取原资源授权。 */
    private void writable(String resource, String key, boolean create) {
        require(fields.canView(resource, key) && fields.canEdit(create ? resource + "Create" : resource, key));
    }

    /**
     * 校验当前入口 -> 版单额外复核款号查询及关联字段，工艺库仅校验自身入口。
     *
     * @param resource 版单或工艺库的固定资源名
     * @throws BusinessException 原档或必需的款号来源无权查看
     */
    private void requireReadAccess(String resource) {
        // 共表两类业务有独立操作权。
        allow(resource, "query");
        if (PATTERN.equals(resource)) {
            // 用户看不到所关联的款号时，不能仅探测版单的来源字段目录。
            require(granted("product:item:query") && fields.canView("productItem", "code") && fields.canView(resource, "itemId"));
        }
    }

    /** 复核款号和工艺来源 -> 在计数和分页之前排除范围外记录。 */
    private LambdaQueryWrapper<ProductPatternEntity> visible(String resource) {
        // 有键与仅查列定义均执行同一组必需权限检查。
        requireReadAccess(resource);
        var query = scopes.query(Wrappers.lambdaQuery(ProductPatternEntity.class)
                .eq(ProductPatternEntity::getKind, kind(resource)), scope(resource),
                ProductPatternEntity::getDepartmentId, ProductPatternEntity::getCreateBy);
        if (PATTERN.equals(resource)) {
            // 款号必须从允许查询的来源选择，工艺库可选。
            source(query, false);
            if (!granted("product:craftBank:query") || !fields.canView(BANK, "name") || !fields.canView(PATTERN, "bankId")) {
                query.isNull(ProductPatternEntity::getBankId);
            } else {
                query.and(q -> {
                    q.isNull(ProductPatternEntity::getBankId).or();
                    source(q, true);
                });
            }
        }
        return query;
    }

    /** 执行流程：根据固定来源选择表名 -> 款号按权限收窄阶段，工艺库保留类别 -> 追加部门或本人范围后绑定参数。 */
    private void source(LambdaQueryWrapper<ProductPatternEntity> query, boolean bank) {
        var source = resolver.resolve(bank ? DataScopeTypeEnum.PRODUCT_CRAFT_BANK : DataScopeTypeEnum.PRODUCT_ITEM);
        // 固定表名与类别，不接受前端提供 SQL 字段或范围。
        String sql = bank ? "bank_id IN (SELECT s.id FROM product_pattern s WHERE s.deleted=0 AND s.kind='BANK'"
                : "item_id IN (SELECT s.id FROM product_item s WHERE s.deleted=0";
        if (!bank) {
            // 版单的款号表头、计数、详情和操作均经过该子查询，工艺库没有款号阶段。
            sql += switch (source.productStage()) {
                case FORMAL -> " AND s.design_flag=0";
                case DESIGN -> " AND s.design_flag=1";
                case BOTH -> " AND s.design_flag IN (0,1)";
                default -> " AND 1=0";
            };
        }
        var args = new ArrayList<Object>();
        if (source.kind() == ResolvedDataScope.Kind.SELF) {
            sql += " AND s.create_by={0}";
            args.add(source.userId());
        } else if (source.kind() == ResolvedDataScope.Kind.DEPARTMENTS || source.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
            var slots = new StringJoiner(",");
            for (Long id : source.departmentIds()) {
                slots.add("{" + args.size() + "}");
                args.add(id);
            }
            sql += " AND (s.department_id IN (" + slots + ")";
            if (source.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                sql += " OR s.create_by={" + args.size() + "}";
                args.add(source.userId());
            }
            sql += ")";
        } else if (source.kind() != ResolvedDataScope.Kind.ALL) sql += " AND 1=0";
        query.apply(sql + ")", args.toArray());
    }

    /** 先校验筛选授权 -> 合并主表条件和动态条件 -> 保持分页与导出同序。 */
    private LambdaQueryWrapper<ProductPatternEntity> filtered(String resource, ProductPatternQueryDTO query) {
        var q = visible(resource);
        if (StringUtils.isNotBlank(query.getKeyword())) {
            require(fields.canView(resource, "name"));
            q.like(ProductPatternEntity::getName, query.getKeyword().strip());
        }
        if (query.getApproved() != null) {
            require(fields.canView(resource, "approved"));
            q.eq(ProductPatternEntity::getApproved, query.getApproved());
        }
        if (query.getItemId() != null) {
            require(PATTERN.equals(resource) && fields.canView(resource, "itemId"));
            q.eq(ProductPatternEntity::getItemId, query.getItemId());
        }
        if (query.getBankId() != null) {
            require(PATTERN.equals(resource) && fields.canView(resource, "bankId") && granted("product:craftBank:query"));
            q.eq(ProductPatternEntity::getBankId, query.getBankId());
        }
        if (StringUtils.isNotBlank(query.getPatternCode())) {
            require(PATTERN.equals(resource) && fields.canView(resource, "patternCode"));
            q.like(ProductPatternEntity::getPatternCode, query.getPatternCode().strip());
        }
        // 同表两个资源的授权不同，校验实际入口和计算依据后才允许表头参与查询。
        applyHeaders(query, q, PATTERN.equals(resource), key -> fields.canView(resource, key)
                && (!"bankId".equals(key) || granted("product:craftBank:query") && fields.canView(BANK, "name"))
                && (!"itemId".equals(key) || granted("product:item:query") && fields.canView("productItem", "code"))
                && (!"totalSeconds".equals(key) || canCalculate(resource, false))
                && (!"totalPrice".equals(key) || canCalculate(resource, true)));
        return design.restrict(q, resource, query.getExtensionFilter()).orderByDesc(ProductPatternEntity::getId);
    }

    /** 拒绝旧列名排序 -> 按入口及逐列授权复核 -> 在计数、分页及完整导出之前加入表头条件。 */
    static void applyHeaders(ProductPatternQueryDTO query, LambdaQueryWrapper<ProductPatternEntity> wrapper,
                             boolean pattern, Predicate<String> allowed) {
        // 不接受绕开表头白名单的历史排序参数。
        check(query.getSortItemList() == null || query.getSortItemList().isEmpty(), "请使用表头排序");
        PageUtil.validateHeaders(query);
        // 只允许查询当前入口可见的数据，工艺库没有版次和来源列。
        var requested = new HashSet<String>();
        if (query.getHeaderFilters() != null) query.getHeaderFilters().forEach(f -> requested.add(f.getField()));
        if (query.getHeaderSort() != null) requested.add(query.getHeaderSort().getField());
        for (String key : requested) {
            check(pattern || !SPECIAL.contains(key) && !"ieApproved".equals(key) && !"bankId".equals(key),
                    "工艺库不支持该表头条件");
            check(allowed.test(key), "表头字段不可用，请重置筛选条件");
        }
        // 统一转义通配符和参数绑定，主键次序由调用者最后追加。
        PageUtil.applyHeaders(query, wrapper, HEADER_COLUMNS, HEADER_TEXT);
    }

    /** 按范围查询 -> 编辑时加排他锁并核对乐观版本。 */
    private ProductPatternEntity load(String resource, Long id, Integer version) {
        check(id != null, "请选择原单");
        var q = visible(resource).eq(ProductPatternEntity::getId, id);
        if (version != null) q.last("FOR UPDATE");
        var row = dao.selectOne(q);
        check(row != null && (version == null || row.getVersion().equals(version)), "记录不可见或版本已变化，请刷新");
        return row;
    }

    /** 工作簿限定原单范围 -> 空集立即返回。 */
    public List<Long> extensionIds(String resource, List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        return dao.selectList(visible(resource).select(ProductPatternEntity::getId)
                .in(subset != null, ProductPatternEntity::getId, subset)).stream().map(ProductPatternEntity::getId).toList();
    }

    /** 工作簿复核写权限 -> 锁定草稿并校验来源。 */
    public void verifyExtensionUpdate(String resource, Long id) {
        allow(resource, "update");
        var row = dao.selectOne(visible(resource).eq(ProductPatternEntity::getId, id).last("FOR UPDATE"));
        check(row != null && !row.getApproved() && !row.getIeApproved(), "已审核或不可编辑");
        validateSources(resource, row);
    }

    /** 校验款号当前启用及可见性 -> 验证引用的工艺库仍处于已审状态。 */
    private void validateSources(String resource, ProductPatternEntity row) {
        validateSources(resource, row, false);
    }

    /** 工时复制没有所属套装上下文，只可使用能够独立选择的款号。 */
    private void validateSources(String resource, ProductPatternEntity row, boolean independentOnly) {
        if (BANK.equals(resource)) return;
        require(granted("product:item:query") && fields.canView("productItem", "code") && fields.canView(PATTERN, "itemId"));
        var item = scopes.query(items.lambdaQuery().eq(ProductItemEntity::getId, row.getItemId()),
                DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).last("FOR SHARE").one();
        check(item != null && !Boolean.TRUE.equals(item.getDisabledFlag()), "请选择可用款号");
        if (independentOnly) check(item.getOwnerSetId() == null && Boolean.FALSE.equals(item.getDisabledFlag()),
                "请选择可独立使用的有效款号");
        if (row.getBankId() != null) {
            require(fields.canView(PATTERN, "bankId") && fields.canView(BANK, "name"));
            var bank = dao.selectOne(visible(BANK).eq(ProductPatternEntity::getId, row.getBankId())
                    .eq(ProductPatternEntity::getApproved, true).last("FOR SHARE"));
            check(bank != null, "来源工艺已变化");
        }
    }

    /**
     * 执行流程：先核版单、款号及尺寸字段 -> 写入口核独立修改权 -> 锁定原版及关联来源。
     * @param id 路径中的版单主键
     * @param expected 只读与导入预检传空，实际写入须提供乐观版本
     * @param editing 工作簿预览、导入及保存需要版单可编辑
     * @param importing 业务尺码比导入专属权限，不替代行动态列导入
     * @return 原版单记录，未经过整单详情数据的前端裁剪
     */
    ProductPatternEntity ratioRecord(Long id, Integer expected, boolean editing, boolean importing) {
        // 开放调用分别要求原单、款号详情。提交和导入还须具有独立尺码比查询权。
        RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        // 版单和款号在当前人范围内，分组、原尺码以及新增系数授权均为必要条件。
        requireReadAccess(PATTERN);
        require(List.of("patternCode", "revision", "approved", "ieApproved", "sizes", "sizeName", "ratio",
                "sizeRatios", "ratioItemSizeId", "ratioCoefficient").stream().allMatch(key -> fields.canView(PATTERN, key)));
        require(fields.canView("productItem", "sizes") && fields.canView("productItemSize", "disabledFlag"));
        if (editing) {
            // 修改只处理已保存版单的独立子行，不借用版单新建权限。
            RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}/size-ratios");
            allow(PATTERN, "update");
            writable(PATTERN, "sizeRatios", false);
            writable(PATTERN, "ratioCoefficient", false);
            if (importing) allow(PATTERN, "importSizeRatios");
        }
        // 唯一版单键和当前记录范围初筛，预览不持锁，保存按原版本排他锁定。
        var original = load(PATTERN, id, expected);
        if (original.getBankId() != null) {
            // 有来源工艺库的版单保持其开放应用隔离。
            RequestUtil.requireOpenRoute("GET /openapi/product/craft-bank/{id}");
        }
        if (editing) {
            // 有任一整单审核标志时不得改写尺码比或预览写入。
            check(Boolean.FALSE.equals(original.getApproved()) && Boolean.FALSE.equals(original.getIeApproved()),
                    "请先撤销版单和工时审核");
            if (expected != null) validateSources(PATTERN, original, true);
        }
        return original;
    }

    /**
     * 执行流程：按版单已存款号和当前范围查询 -> 写入前持有共享锁 -> 校验款号与有效状态。
     * @param row 已核准的原版单
     * @param edit 是否还需验证可用状态
     * @param lock 是否处于写入事务
     * @return 本款版本及真实来源
     */
    ProductItemEntity ratioItem(ProductPatternEntity row, boolean edit, boolean lock) {
        // 查询端不按版号、款名、最新修改顺序选取默认款号。
        var query = scopes.query(items.lambdaQuery().eq(ProductItemEntity::getId, row.getItemId()),
                DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId);
        if (lock) query.last("FOR SHARE");
        // 独立版单没有套装上下文，禁止把内建子款作为可独立登记尺码的主款。
        var item = query.one();
        check(item != null && item.getOwnerSetId() == null && (!edit || Boolean.FALSE.equals(item.getDisabledFlag())),
                "请核对本版关联款号和权限");
        return item;
    }

    /** 仅变更独立明细时仍使用原版范围、乐观锁、状态与会话写回，保留原版全部业务值。 */
    void updateRatioVersion(ProductPatternEntity original) {
        // 以完整已锁原件复制，避免更新策略为 ALWAYS 的可空字段被清空。
        var next = new ProductPatternEntity();
        BeanUtils.copyProperties(original, next);
        // 版单仍为草稿，不重新计算工时工价，不调用用料联动。
        design.validateRequired(PATTERN, next, original);
        write(PATTERN, next, original);
    }

    /** 按文件主键读取 -> 新绑定限本人上传或文件管理人员 -> 只输出预览字段。 */
    private FileVO paper(Long id, boolean bind) {
        if (id == null) return null;
        if (bind) require(granted("support:file:upload"));
        var list = files.getFileListByIds(List.of(id));
        check(list.size() == 1, "样板文件已失效");
        var source = list.getFirst();
        require(FileFolderTypeEnum.COMMON.equalsValue(source.getFolderType()) && (!bind
                || granted("support:file:query") || Objects.equals(source.getCreateBy(), RequestUtil.getRequestUserId())));
        var file = new FileVO();
        file.setId(id);
        file.setFileName(source.getFileName());
        file.setFileType(source.getFileType());
        file.setFileUrl(source.getFileUrl());
        return file;
    }

    /** 计算结果受原始数据授权约束 -> 单列隐藏时不返回可倒推的合计。 */
    private boolean canCalculate(String resource, boolean price) {
        return TIME.stream().allMatch(k -> fields.canView(resource, k)) && (!price
                || fields.canView(resource, "rate") && fields.canView(resource, "rateUnit"));
    }

    /** 明细按组和单列裁剪 -> 按稳定主键批量读取动态列。 */
    private List<Line> project(String resource, ProductPatternEntity row, String group) {
        if (!fields.canView(resource, group)) return null;
        var rows = "actions".equals(group) ? row.getActions() : row.getSizes();
        var keys = "actions".equals(group) ? MOTIONS : SIZES;
        var visibleKeys = keys.stream().filter(k -> fields.canView(resource, k)).toList();
        // 节点不可见时不能通过审核结果判断哪些动作同组。
        boolean showApproval = visibleKeys.contains("node") && fields.canView(resource, "nodeApproved");
        var result = rows.stream().map(source -> {
            var value = new Line();
            value.setId(source.getId());
            var input = PropertyAccessorFactory.forBeanPropertyAccess(source);
            var output = PropertyAccessorFactory.forBeanPropertyAccess(value);
            for (String key : visibleKeys) output.setPropertyValue(key, input.getPropertyValue(key));
            // 历史数据没有状态，按未审投影。
            if (showApproval) value.setNodeApproved(Boolean.TRUE.equals(source.getNodeApproved()));
            if (canCalculate(resource, false) && fields.canView(resource, "standardSeconds")) value.setStandardSeconds(source.getStandardSeconds());
            if (canCalculate(resource, true) && fields.canView(resource, "price")) value.setPrice(source.getPrice());
            return value;
        }).toList();
        design.fillRows(resource, row.getId(), group, result, Line::getId);
        return result;
    }

    /** 按页批量取授权来源名称 -> 生成独立主表投影 -> 详情才组装明细与文件。 */
    private <T extends PageDesignService.Row & UserService.AuditRow> List<T> views(String resource, List<ProductPatternEntity> rows,
                                                                                 Supplier<T> factory, boolean detail) {
        if (rows.isEmpty()) return List.of();
        var itemCodes = new HashMap<Long,String>();
        var bankNames = new HashMap<Long,String>();
        if (PATTERN.equals(resource)) {
            var itemIds = rows.stream().map(ProductPatternEntity::getItemId).distinct().toList();
            var bankIds = rows.stream().map(ProductPatternEntity::getBankId).filter(Objects::nonNull).distinct().toList();
            scopes.query(items.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getCode)
                    .in(ProductItemEntity::getId, itemIds), DataScopeTypeEnum.PRODUCT_ITEM,
                    ProductItemEntity::getDepartmentId).list().forEach(i -> itemCodes.put(i.getId(), i.getCode()));
            if (!bankIds.isEmpty()) dao.selectList(visible(BANK).select(ProductPatternEntity::getId, ProductPatternEntity::getName)
                    .in(ProductPatternEntity::getId, bankIds)).forEach(i -> bankNames.put(i.getId(), i.getName()));
        }
        var result = rows.stream().map(row -> {
            var view = factory.get();
            BeanUtils.copyProperties(row, view, "actions", "sizes", "totalPrice", "totalSeconds");
            var wrapper = PropertyAccessorFactory.forBeanPropertyAccess(view);
            if (canCalculate(resource, false)) wrapper.setPropertyValue("totalSeconds", row.getTotalSeconds());
            if (canCalculate(resource, true)) wrapper.setPropertyValue("totalPrice", row.getTotalPrice());
            if (detail) wrapper.setPropertyValue("actions", project(resource, row, "actions"));
            if (view instanceof ProductPatternVO pattern) {
                pattern.setItemCode(itemCodes.get(row.getItemId()));
                pattern.setBankName(bankNames.get(row.getBankId()));
                if (detail) {
                    pattern.setSizes(project(resource, row, "sizes"));
                    if (fields.canView(resource, "paperId")) pattern.setPaper(paper(row.getPaperId(), false));
                }
            }
            return view;
        }).toList();
        users.fillAuditNames(result, resource, detail);
        design.fill(resource, result);
        return result;
    }

    /** 导出固定授权列及本次已发布动态列。 */
    public record ExportData<T>(List<T> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 读取详情前核验目标分组 -> 预览还需复核草稿状态。 */
    public void checkSheet(String resource, String section, Long id, boolean edit) {
        require(("actions".equals(section) || PATTERN.equals(resource) && "sizes".equals(section))
                && fields.canView(resource, section));
        if (edit) {
            writable(resource, section, false);
            verifyExtensionUpdate(resource, id);
        }
    }

    /** 按原主键合并行 -> 新行分配服务端主键 -> 删除须有全部原列编辑权。 */
    private List<Line> merge(String resource, String group, List<ProductPatternDTO.Line> input, List<Line> old, boolean create) {
        check(input != null, "请使用空列表清空明细");
        var keys = "sizes".equals(group) ? SIZES : MOTIONS;
        var previous = old.stream().collect(Collectors.toMap(Line::getId, Function.identity()));
        var rows = new ArrayList<Line>();
        for (var part : input) {
            var row = new Line();
            if (part.getId() == null) {
                row.setId(IdWorker.getId());
            } else {
                var existing = previous.remove(part.getId());
                check(existing != null, "原行不存在、重复或不属于该组");
                BeanUtils.copyProperties(existing, row);
            }
            var target = PropertyAccessorFactory.forBeanPropertyAccess(row);
            var source = PropertyAccessorFactory.forBeanPropertyAccess(part);
            for (String key : part.supplied()) {
                require(keys.contains(key));
                writable(resource, key, create);
                var value = source.getPropertyValue(key);
                target.setPropertyValue(key, value instanceof String text ? text.strip() : value);
            }
            row.setRowExtensions(part.getRowExtensions());
            rows.add(row);
        }
        if (!previous.isEmpty()) keys.forEach(k -> writable(resource, k, false));
        // 核对合并后的真实成员，防止换名、增删和动态列导入绕过已审节点锁定。
        if ("actions".equals(group)) verifyFrozenNodes(old, rows);
        return rows;
    }

    /** 从旧单取已审组 -> 按节点筛选新成员 -> 对比稳定键、行序、输入和扩展补丁，差异拒绝保存。 */
    static void verifyFrozenNodes(List<Line> before, List<Line> after) {
        // 保存统一以数据库原行为准，不能信任界面是否传回状态。
        var locked = before.stream().filter(line -> Boolean.TRUE.equals(line.getNodeApproved()))
                .map(Line::getNode).collect(Collectors.toSet());
        if (locked.isEmpty()) return;
        // 未审组可以调整。拒绝改动已审组内容、移出或转入其他行。
        check(before.stream().filter(line -> locked.contains(line.getNode())).toList()
                .equals(after.stream().filter(line -> locked.contains(line.getNode())).toList()), "已审节点组不能修改，请先撤审该组");
    }

    /** 单据级尺寸唯一性 -> 数值范围 -> 同一尺码各部位比例一致。 */
    static void validateSizes(List<Line> rows) {
        var seen = new HashSet<List<String>>();
        var ratios = new HashMap<String, BigDecimal>();
        for (var row : rows) {
            check(StringUtils.isNoneBlank(row.getPartName(), row.getSizeName()) && row.getMeasurement() != null
                    && row.getMeasurement().signum() > 0 && row.getRatio() != null && row.getRatio().signum() > 0, "请填写部位、尺码和正数尺寸及比例");
            check(seen.add(List.of(row.getPartName(), row.getSizeName())), "同一尺码和部位不可重复");
            var previous = ratios.put(row.getSizeName(), row.getRatio());
            check(previous == null || previous.compareTo(row.getRatio()) == 0, "同一尺码的版型比例须一致");
        }
    }

    /** 校验动作 -> 按单次秒数乘频次逐行舍入 -> 按费率单位计算工价后合计。 */
    static void calculate(ProductPatternEntity row, int digits, boolean unique) {
        var seen = new HashSet<String>();
        var seconds = BigDecimal.ZERO;
        var price = BigDecimal.ZERO;
        for (var part : row.getActions()) {
            check(StringUtils.isNoneBlank(part.getSequence(), part.getNode(), part.getOperation(), part.getMotion()),
                    "请填写序号、工艺节点、工序和动作");
            check(!unique || seen.add(part.getSequence()), "工时序号重复");
            // 已审组冻结当时的舍入结果，编辑其他组时不能按新精度回刷。
            if (Boolean.TRUE.equals(part.getNodeApproved())) {
                // 只累加锁定的原值，不接受客户端提交计算量。
                seconds = seconds.add(part.getStandardSeconds());
                price = price.add(part.getPrice());
                continue;
            }
            check(part.getSeconds() != null && part.getSeconds().signum() > 0 && part.getFrequency() != null
                    && part.getFrequency().signum() > 0 && part.getRate() != null && part.getRate().signum() >= 0,
                    "频次、秒数必须为正，费率不能为负");
            var unit = Arrays.stream(PatternRateUnit.values()).filter(u -> u.name().equals(part.getRateUnit())).findFirst();
            check(unit.isPresent(), "请选择费率单位");
            var time = part.getSeconds().multiply(part.getFrequency()).setScale(digits, RoundingMode.HALF_UP);
            check(time.signum() > 0, "工时舍入后为零，请提高精度或核对频次");
            part.setStandardSeconds(time);
            part.setPrice(unit.orElseThrow().price(time, part.getRate()));
            seconds = seconds.add(time);
            price = price.add(part.getPrice());
        }
        row.setTotalSeconds(seconds);
        row.setTotalPrice(price);
    }

    /** 使用服务端原行和新行键保存额外列 -> 清除临时值，禁止动态列落入主记录 JSON。 */
    private boolean saveLines(String resource, ProductPatternEntity row, ProductPatternEntity old, String group) {
        var actions = "actions".equals(group);
        var lines = actions ? row.getActions() : row.getSizes();
        var previous = old == null ? List.<Line>of() : actions ? old.getActions() : old.getSizes();
        var changed = design.saveRows(resource, row.getId(), group, lines, priorKeys(lines, previous),
                lines.stream().map(Line::getId).toList(), old == null);
        lines.forEach(l -> l.setRowExtensions(null));
        return changed;
    }

    /** 按当前顺序反查旧主键 -> 新行对应空键，删除行不占位置。 */
    static List<Long> priorKeys(List<Line> lines, List<Line> previous) {
        // 编辑时允许换序，未授权动态值必须跟随原行而非数组位置。
        var persisted = previous.stream().map(Line::getId).collect(Collectors.toSet());
        return lines.stream().map(line -> persisted.contains(line.getId()) ? line.getId() : null).toList();
    }

    /** 锁定期间复核身份 -> 更新带原状态、范围和版本的记录 -> 并发失败整体回滚。 */
    private void write(String resource, ProductPatternEntity row, ProductPatternEntity old) {
        RequestUtil.verifyCurrentSession();
        try {
            if (old == null) {
                check(dao.insert(row) == 1, "新建失败");
            } else {
                var update = Wrappers.lambdaUpdate(ProductPatternEntity.class).eq(ProductPatternEntity::getId, old.getId())
                        .eq(ProductPatternEntity::getKind, kind(resource)).eq(ProductPatternEntity::getApproved, old.getApproved())
                        .eq(ProductPatternEntity::getIeApproved, old.getIeApproved());
                check(dao.update(row, scopes.update(update, scope(resource), ProductPatternEntity::getDepartmentId,
                        ProductPatternEntity::getCreateBy)) == 1, "版本已变化，请重新打开");
            }
        } catch (DuplicateKeyException duplicate) {
            log.error("版单与工艺库 - 业务键冲突, 记录: {}", row.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "单号或同款版号及版次重复");
        }
        log.info("版单与工艺库 - 保存成功, 记录: {}", row.getId());
    }

    /** 核对动作和建档范围 -> 按键合并 -> 校验来源与明细 -> 同事务保存动态列和主记录。 */
    private Long save(String resource, ProductPatternDTO input, boolean create, Long bankId) {
        allow(resource, "query");
        allow(resource, create ? "add" : "update");
        check(create ? input.getId() == null && input.getVersion() == null : input.getId() != null && input.getVersion() != null,
                "请核对单据主键和版本");
        var old = create ? null : load(resource, input.getId(), input.getVersion());
        var row = new ProductPatternEntity();
        var policy = automation.getObject();
        if (create) {
            var department = RequestUtil.getRequestUser().getDepartmentId();
            var range = resolver.resolve(scope(resource));
            require(department != null && department > 0 && (range.kind() == ResolvedDataScope.Kind.ALL
                    || range.kind() == ResolvedDataScope.Kind.SELF || range.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                    || range.departmentIds().contains(department)));
            row.setDepartmentId(department);
            row.setId(IdWorker.getId());
            row.setKind(kind(resource));
            row.setApproved(false);
            row.setIeApproved(false);
            row.setVersion(0);
            row.setSizes(List.of());
            row.setActions(List.of());
            row.setNumber(numbers.generateOrderNo(PATTERN.equals(resource) ? BizOrderTypeEnum.PRODUCT_PATTERN : BizOrderTypeEnum.PRODUCT_CRAFT_BANK));
        } else {
            require(fields.canView(resource, "approved") && (BANK.equals(resource) || fields.canView(resource, "ieApproved")));
            check(!old.getApproved() && !old.getIeApproved(), "已审核，须先撤审");
            BeanUtils.copyProperties(old, row);
        }
        var source = PropertyAccessorFactory.forBeanPropertyAccess(input);
        var target = PropertyAccessorFactory.forBeanPropertyAccess(row);
        for (String key : input.supplied()) {
            require(PATTERN.equals(resource) || !SPECIAL.contains(key));
            writable(resource, key, create);
            if ("sizes".equals(key)) row.setSizes(merge(resource, key, input.getSizes(), row.getSizes(), create));
            else if ("actions".equals(key)) row.setActions(merge(resource, key, input.getActions(), row.getActions(), create));
            else {
                var value = source.getPropertyValue(key);
                target.setPropertyValue(key, value instanceof String text ? StringUtils.stripToNull(text) : value);
            }
        }
        check(StringUtils.isNotBlank(row.getName()), "请填写名称");
        // 独立系数绑定原款码，换绑款号前必须从本版主动清除所有系数。
        if (old != null && PATTERN.equals(resource) && !Objects.equals(old.getItemId(), row.getItemId())) {
            // 调整名称、版号等不改款号时不触碰尺码比。
            check(dao.linkedRatio(old.getId()) == null, "版单仍有尺码系数，请先清除后更换款号");
        }
        // 防止通过替换版次或关联款号把原审批搬到另一份资料。
        if (old != null && old.getActions().stream().anyMatch(line -> Boolean.TRUE.equals(line.getNodeApproved()))) {
            // 锁定组审所针对的来源和版本；普通描述、未审动作仍可维护。
            check(Objects.equals(old.getItemId(), row.getItemId()) && Objects.equals(old.getPatternCode(), row.getPatternCode())
                    && Objects.equals(old.getRevision(), row.getRevision()), "更换款号、版号或版次前请先撤审节点组");
        }
        if (PATTERN.equals(resource)) {
            if (create && row.getPatternCode() == null && policy.get(AUTO)) row.setPatternCode(row.getNumber());
            check(row.getItemId() != null && StringUtils.isNoneBlank(row.getPatternCode(), row.getRevision()), "请填写款号、版号和版次");
            if (input.supplied().contains("paperId")) paper(row.getPaperId(), true);
            if (bankId != null) row.setBankId(bankId);
            validateSizes(row.getSizes());
        }
        validateSources(resource, row);
        // 扩展备注单独变化时不根据新配置重算旧工价。
        if (create || input.supplied().contains("actions") && (input.getActions().stream().anyMatch(line -> line.getId() == null || !line.supplied().isEmpty())
                || old.getActions().size() != row.getActions().size())) {
            calculate(row, policy.get(DIGITS).intValueExact(), policy.get(UNIQUE));
        }
        design.validateRequired(resource, row, old);
        boolean changed = design.save(resource, row.getId(), input.getExtensions(), create);
        if (create || input.supplied().contains("actions")) changed |= saveLines(resource, row, old, "actions");
        if (PATTERN.equals(resource) && (create || input.supplied().contains("sizes"))) changed |= saveLines(resource, row, old, "sizes");
        check(changed || !row.equals(old), "没有实际变更");
        write(resource, row, old);
        return row.getId();
    }

    /** 冻结或解冻单据 -> 先判断上游工时和下游引用 -> 仅更新原版本。 */
    private Long transition(String resource, ProductPatternDTO.Action input, boolean ie, boolean approve) {
        allow(resource, (approve ? "approve" : "unapprove") + (ie ? "Ie" : ""));
        require(fields.canView(resource, "approved") && (BANK.equals(resource) || fields.canView(resource, "ieApproved")));
        var old = load(resource, input.id(), input.version());
        var row = new ProductPatternEntity();
        BeanUtils.copyProperties(old, row);
        check((ie ? old.getIeApproved() : old.getApproved()) != approve, "已执行，请刷新");
        if (approve) {
            validateSources(resource, row);
            // 组审一旦开始，必须全部完成或全部撤销才能按公司策略继续。
            verifyNodeCompletion(row.getActions(), automation.getObject().get(NODES));
            if (row.getPaperId() != null) paper(row.getPaperId(), false);
            if (ie || BANK.equals(resource)) check(!row.getActions().isEmpty(), "请先维护工艺动作");
            if (!ie && PATTERN.equals(resource) && automation.getObject().get(IE)) check(row.getIeApproved(), "请先审核工时");
        } else if (BANK.equals(resource)) {
            // 与引用操作共用工艺库排他锁，按当前读防止并发引用穿透。
            check(dao.selectList(Wrappers.lambdaQuery(ProductPatternEntity.class).select(ProductPatternEntity::getId)
                    .eq(ProductPatternEntity::getBankId, row.getId()).last("LIMIT 1 FOR SHARE")).isEmpty(), "工艺库已被版单引用，请复制后调整");
        }
        if (ie) {
            check(!row.getApproved(), "请先撤销版单审核");
            row.setIeApproved(approve);
        } else row.setApproved(approve);
        write(resource, row, old);
        return row.getId();
    }

    /** 判断公司策略及已有审核 -> 只要有待审节点且已启用组审就拒绝推进。 */
    static void verifyNodeCompletion(List<Line> actions, boolean mandatory) {
        // 空白版单能否整审仍由原有工时策略决定。
        long reviewed = actions.stream().filter(line -> Boolean.TRUE.equals(line.getNodeApproved())).count();
        // 可选模式下从未组审的历史资料可以继续沿用原流程。
        check(reviewed == actions.size() || !mandatory && reviewed == 0, "请先完成全部工艺节点组审核");
    }

    /** 校验单据锁定状态 -> 按稳定行号反查节点 -> 复制同组所有动作并统一变更状态。 */
    static List<Line> changeNode(ProductPatternEntity original, Long lineId, boolean approve) {
        // 工时审和整单审均冻结组审。
        check(!original.getApproved() && !original.getIeApproved(), "请先撤销整单和工时审核");
        // 防止客户端传入其他版次或已移除的行号。
        var node = original.getActions().stream().filter(line -> lineId.equals(line.getId())).map(Line::getNode)
                .filter(StringUtils::isNotBlank).findFirst();
        check(node.isPresent(), "请选择本单已保存的工艺节点");
        // 不原地修改原行，保留审计前值。异常时整个节点组保持原状。
        return original.getActions().stream().map(line -> {
            if (!node.get().equals(line.getNode())) return line;
            // 重复审批或历史状态不一致时整组拒绝。
            check(Boolean.TRUE.equals(line.getNodeApproved()) != approve, "节点组审核状态已变化，请刷新后重试");
            // 复用原主键及工价，动态列沿用原行关联。
            var updated = new Line();
            BeanUtils.copyProperties(line, updated);
            updated.setNodeApproved(approve);
            return updated;
        }).toList();
    }

    /** 核对动作、字段和来源 -> 锁定原单并核对版本 -> 切换一个工艺节点组 -> 按状态和版本条件写入。 */
    private Long transitionNode(String resource, ProductPatternDTO.NodeAction input, boolean approve) {
        // 审核人与经办人独立授权，不要求普通编辑权。
        allow(resource, approve ? "approveNode" : "unapproveNode");
        // 审核人须能核实全部动作、工时和费率，不能盲审。
        require(List.of("actions", "approved", "nodeApproved", "standardSeconds", "price").stream().allMatch(k -> fields.canView(resource, k))
                && MOTIONS.stream().allMatch(k -> fields.canView(resource, k)) && (BANK.equals(resource) || fields.canView(resource, "ieApproved")));
        // 读操作带原单和关联资料的记录范围，校验时加锁至提交。
        var old = load(resource, input.id(), input.version());
        // 撤审允许解除已停用来源的锁定，仍受原范围限制。
        if (PATTERN.equals(resource)) {
            RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
            if (old.getBankId() != null) RequestUtil.requireOpenRoute("GET /openapi/product/craft-bank/{id}");
        }
        if (approve) validateSources(resource, old);
        // 只变更原动作组标记，保留版本作为乐观锁原值。
        var row = new ProductPatternEntity();
        BeanUtils.copyProperties(old, row);
        row.setActions(changeNode(old, input.lineId(), approve));
        // 保存检查受影响行数，旧版本不得覆盖其他节点的新审批。
        write(resource, row, old);
        return row.getId();
    }

    /** 验证同款、版次与双审 -> 汇总每个工艺节点的单件价格，仅供当次计件草稿取价。 */
    static Map<String, BigDecimal> nodePrices(ProductPatternEntity row, Long itemId) {
        // 只用已审批价格，禁止用当前公司精度重新计算历史版次。
        check(itemId != null && itemId.equals(row.getItemId()) && row.getApproved() && row.getIeApproved()
                && !row.getActions().isEmpty(), "请选择同款、已审工时且已审核的版单");
        // 同一工艺节点的所有动作合计一次，不按工序说明或近似名称匹配。
        return row.getActions().stream().collect(Collectors.toMap(Line::getNode, Line::getPrice, BigDecimal::add));
    }

    /**
     * 验证取价授权和公司开关 -> 锁定版单及来源 -> 返回同款已审节点的单件工价。
     * @param id 版单主键
     * @param version 操作者选择的已审版本
     * @param itemId 已锁定样品订单的款号主键
     * @return 本次工资草稿的节点单价，来源失效或权限不足时中止整批
     */
    public Map<String, BigDecimal> wagePrices(Long id, Integer version, Long itemId) {
        // 复核调用应用和实际经办人的取价权限，不向工资草稿泄漏未授权价格。
        RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        require(granted("sample:wage:pattern") && canCalculate(PATTERN, true)
                && List.of("approved", "ieApproved", "node", "price", "patternCode", "revision").stream().allMatch(k -> fields.canView(PATTERN, k)));
        // 仅允许明确开启的公司使用，不能凭失效页面绕过最新策略。
        check(automation.getObject().get(WAGES), "公司尚未开启样衣工资按版单取价");
        // 复查工艺库、版单、款号的权限、在用状态和当前版本。
        var row = load(PATTERN, id, version);
        if (row.getBankId() != null) RequestUtil.requireOpenRoute("GET /openapi/product/craft-bank/{id}");
        validateSources(PATTERN, row);
        return nodePrices(row, itemId);
    }

    /** 只复制授权且可新增的业务列 -> 新行重新生成主键，来源扩展按可新增权限裁剪。 */
    private List<ProductPatternDTO.Line> copiedLines(String resource, ProductPatternEntity row, String group, boolean same) {
        var lines = "sizes".equals(group) ? row.getSizes() : row.getActions();
        var columns = "sizes".equals(group) ? SIZES : MOTIONS;
        require(fields.canView(resource, group) && columns.stream().allMatch(k -> fields.canView(resource, k)));
        if (same) design.fillRows(resource, row.getId(), group, lines, Line::getId);
        var allowed = same ? design.schema(resource).fields().stream().filter(PageDesignService.Visible::create)
                .map(f -> f.field().code()).collect(Collectors.toSet()) : Set.<String>of();
        return lines.stream().map(line -> {
            var target = new ProductPatternDTO.Line();
            var access = PropertyAccessorFactory.forBeanPropertyAccess(target);
            var source = PropertyAccessorFactory.forBeanPropertyAccess(line);
            columns.forEach(k -> access.setPropertyValue(k, source.getPropertyValue(k)));
            if (same && line.getRowExtensions() != null) target.setRowExtensions(line.getRowExtensions().entrySet().stream()
                    .filter(e -> allowed.contains(e.getKey())).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
            return target;
        }).toList();
    }

    /** 锁定后的工时快照。校验新行可录入的精度，保留已保存行的历史舍入值。 */
    private static void checkIeLine(Line line) {
        check(line != null && line.getId() != null && line.getId() > 0, "动作原行无效，请先核对版单");
        for (var value : Arrays.asList(line.getSequence(), line.getNode(), line.getOperation(), line.getMotion(), line.getRateUnit())) {
            check(StringUtils.isNotBlank(value) && value.equals(value.strip()) && value.length() <= 80, "原动作资料不完整，请先核对版单");
        }
        for (var value : Arrays.asList(line.getFrequency(), line.getSeconds(), line.getRate())) {
            check(value != null && value.signum() >= 0 && value.scale() <= 5 && value.precision() - value.scale() <= 7,
                    "原动作频次、秒数或费率超出可复制范围");
        }
        check(line.getFrequency().signum() > 0 && line.getSeconds().signum() > 0
                && Arrays.stream(PatternRateUnit.values()).anyMatch(unit -> unit.name().equals(line.getRateUnit()))
                && line.getStandardSeconds() != null && line.getStandardSeconds().signum() > 0
                && line.getPrice() != null && line.getPrice().signum() >= 0, "原工时或工价不完整，请先核对版单");
    }

    /** 组内审批须一致，旧行没有标记时与普通版单一样按未审处理。 */
    private static void checkIeRows(ProductPatternEntity row) {
        check(row.getActions() != null && row.getActions().size() <= 200 && row.getApproved() != null && row.getIeApproved() != null,
                "版单工时或审核状态异常");
        var ids = new HashSet<Long>();
        var nodes = new HashMap<String, Boolean>();
        BigDecimal seconds = BigDecimal.ZERO, price = BigDecimal.ZERO;
        for (var line : row.getActions()) {
            checkIeLine(line);
            check(ids.add(line.getId()), "版单动作原行重复");
            boolean approved = Boolean.TRUE.equals(line.getNodeApproved());
            var previous = nodes.putIfAbsent(line.getNode(), approved);
            check(previous == null || previous == approved, "同一节点组审核状态不一致，请先核对版单");
            seconds = seconds.add(line.getStandardSeconds());
            price = price.add(line.getPrice());
        }
        check(row.getTotalSeconds() != null && row.getTotalPrice() != null
                && seconds.compareTo(row.getTotalSeconds()) == 0 && price.compareTo(row.getTotalPrice()) == 0,
                "版单工时或工价合计不一致，请先核对版单");
    }

    /** 节点允许重复工序，同一序号、节点、工序及动作才视作同一业务内容。 */
    private static List<String> motionKey(Line line) {
        return List.of(line.getSequence(), line.getNode(), line.getOperation(), line.getMotion());
    }

    /** 对照锁定原单和用户明确选中的行键 -> 按来源顺序复制固定输入 -> 只计算新行与合计。 */
    static ProductPatternEntity copiedIeRows(ProductPatternEntity target, ProductPatternEntity source,
                                              ProductPatternDTO.IeCopy input, int digits, boolean unique) {
        // 两份记录必须都是当前可见版单。无法核对原行的旧单或整单工艺库引用不能被覆盖。
        check(kind(PATTERN).equals(target.getKind()) && kind(PATTERN).equals(source.getKind())
                && !target.getId().equals(source.getId()) && target.getId().equals(input.id()) && source.getId().equals(input.sourceId())
                && target.getVersion().equals(input.version()) && source.getVersion().equals(input.sourceVersion()), "来源或目标版本已变化，请刷新");
        checkIeRows(target);
        checkIeRows(source);
        check(!target.getApproved() && !target.getIeApproved() && target.getBankId() == null, "请选择未审且未引用工艺库的目标版单");
        check(target.getActions().stream().map(Line::getId).toList().equals(input.targetLineIds()), "目标动作已变化，请重新确认全部原行");
        check(input.replace() != null && input.lineIds() != null && !input.lineIds().isEmpty() && input.lineIds().size() <= 200,
                "请明确选择复制方式和工时行");
        boolean append = !input.replace();
        if (!append) check(!target.getActions().isEmpty(), "目标工时为空，请选择追加");
        var selected = new HashSet<>(input.lineIds());
        check(selected.size() == input.lineIds().size() && !selected.contains(null), "来源动作缺失或重复");
        check(selected.size() + (append ? target.getActions().size() : 0) <= 200, "复制后工时最多 200 行");

        var combined = new ArrayList<Line>();
        var sequences = new HashSet<String>();
        var motions = new HashSet<List<String>>();
        var origins = new HashSet<Long>();
        if (append) {
            // 对历史原行不重新舍入，不替换主键，也不把客户端的展示值写回。
            for (var old : target.getActions()) {
                combined.add(old);
                sequences.add(old.getSequence());
                motions.add(motionKey(old));
                if (source.getId().equals(old.getOriginPatternId())) origins.add(old.getOriginLineId());
            }
        }
        var added = new ArrayList<Line>();
        for (var original : source.getActions()) {
            if (!selected.remove(original.getId())) continue;
            check(!origins.contains(original.getId()) && motions.add(motionKey(original)), "动作已存在，不能重复追加");
            check(!unique || sequences.add(original.getSequence()), "工时序号重复");
            var line = new Line();
            line.setId(IdWorker.getId());
            line.setOriginPatternId(source.getId());
            line.setOriginPatternVersion(source.getVersion());
            line.setOriginLineId(original.getId());
            // 白名单只包括八项输入，不带走原主键、审核、展示扩展、人员、部位和历史报价。
            line.setSequence(original.getSequence());
            line.setNode(original.getNode());
            line.setOperation(original.getOperation());
            line.setMotion(original.getMotion());
            line.setFrequency(original.getFrequency());
            line.setSeconds(original.getSeconds());
            line.setRate(original.getRate());
            line.setRateUnit(original.getRateUnit());
            added.add(line);
        }
        check(selected.isEmpty(), "请选择来源版单内的已保存动作");
        combined.addAll(added);
        verifyFrozenNodes(target.getActions(), combined);
        var row = new ProductPatternEntity();
        BeanUtils.copyProperties(target, row);
        row.setActions(added);
        calculate(row, digits, unique);
        if (append) {
            row.setTotalSeconds(target.getTotalSeconds().add(row.getTotalSeconds()));
            row.setTotalPrice(target.getTotalPrice().add(row.getTotalPrice()));
        }
        row.setActions(combined);
        return row;
    }

    /** 校验原版本 -> 复用原资料和已授权扩展 -> 新单号、新审核状态和新行键。 */
    private Long copy(String resource, ProductPatternDTO.Copy request) {
        allow(resource, "copy");
        allow(resource, "add");
        var original = load(resource, request.id(), request.version());
        var input = new ProductPatternDTO();
        input.setName(request.name());
        if (fields.canView(resource, "category") && original.getCategory() != null) input.setCategory(original.getCategory());
        if (fields.canView(resource, "remark") && original.getRemark() != null) input.setRemark(original.getRemark());
        if (!original.getActions().isEmpty()) input.setActions(copiedLines(resource, original, "actions", true));
        if (PATTERN.equals(resource)) {
            require(fields.canView(resource, "patternCode") && fields.canView(resource, "revision"));
            input.setItemId(original.getItemId());
            input.setPatternCode(original.getPatternCode());
            input.setRevision(request.revision());
            if (fields.canView(resource, "shape") && original.getShape() != null) input.setShape(original.getShape());
            if (fields.canView(resource, "paperId") && original.getPaperId() != null) input.setPaperId(original.getPaperId());
            if (!original.getSizes().isEmpty()) input.setSizes(copiedLines(resource, original, "sizes", true));
        }
        var values = new ProductPatternVO();
        values.setId(original.getId());
        design.fill(resource, List.of(values));
        if (values.getExtensions() != null) {
            var allowed = design.schema(resource).fields().stream().filter(PageDesignService.Visible::create)
                    .map(f -> f.field().code()).collect(Collectors.toSet());
            input.setExtensions(values.getExtensions().entrySet().stream().filter(e -> allowed.contains(e.getKey()))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        }
        return save(resource, input, true, original.getBankId());
    }

    /** 复核范围与筛选 -> 分页读取主表和扩展。 */
    @Transactional(readOnly = true)
    public PageResult<ProductPatternVO> pagePattern(ProductPatternQueryDTO input) {
        // 先校验原始排序参数，再构造分页对象。
        var query = filtered(PATTERN, input);
        Page<ProductPatternEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), query);
        return PageUtil.convert2PageResult(page, views(PATTERN, page.getRecords(), ProductPatternVO::new, false));
    }

    /** 读取单条原单 -> 填充可见明细和来源。 */
    @Transactional(readOnly = true)
    public ProductPatternVO detailPattern(Long id) {
        return views(PATTERN, List.of(load(PATTERN, id, null)), ProductPatternVO::new, true).getFirst();
    }

    /** 当前范围内查询历史 -> 隐去快照及敏感业务值。 */
    @Transactional(readOnly = true)
    public List<ProductPatternVO.History> historyPattern(Long id) {
        allow(PATTERN, "history");
        load(PATTERN, id, null);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(log -> new ProductPatternVO.History(log.getOccurTime(), log.getOperation())).toList();
    }

    /** 全部命中记录按可见授权转换 -> 输出动态列和固定列。 */
    @Transactional(readOnly = true)
    public ExportData<ProductPatternExcelVO> exportPattern(ProductPatternQueryDTO input) {
        allow(PATTERN, "export");
        var rows = views(PATTERN, dao.selectList(filtered(PATTERN, input)), ProductPatternVO::new, false);
        check(!rows.isEmpty(), "当前筛选没有可导出记录");
        var fixed = rows.stream().map(row -> {
            var value = new ProductPatternExcelVO();
            BeanUtils.copyProperties(row, value);
            value.setApproved(row.getApproved() ? "已审核" : "草稿");
            value.setIeApproved(row.getIeApproved() ? "已审核" : "未审核");
            return value;
        }).toList();
        // 普通列表按授权和公司上表设置选列，原样输出文本字段。
        var dynamic = PageWorkbook.reportColumns(design.schema(PATTERN)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData<>(fixed, dynamic);
    }

    /** 新增版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增版单与版型")
    public Long createPattern(ProductPatternDTO input) {
        return save(PATTERN, input, true, null);
    }

    /** 修改版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改版单与版型")
    public Long updatePattern(ProductPatternDTO input) {
        return save(PATTERN, input, false, null);
    }

    /** 复制版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "复制版单与版型")
    public Long copyPattern(ProductPatternDTO.Copy input) {
        return copy(PATTERN, input);
    }

    /**
     * 核对工时复制权限 -> 按主键顺序锁定两份原版 -> 按目标现行规则计算新动作 -> 同事务更改目标及动态行。
     *
     * @param input 版本取自两份详情，来源只传选中动作键，目标传完整原行键
     * @return 原目标主键
     * @throws BusinessException 来源失效、越权、已锁定或任一明细校验失败
     */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "复制版单工时")
    public Long copyIePattern(ProductPatternDTO.IeCopy input) {
        requireReadAccess(PATTERN);
        allow(PATTERN, "copyIe");
        allow(PATTERN, "copy");
        allow(PATTERN, "update");
        RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        // 两边共用字段资源。固定输入既要能从来源读取，也要具备修改既有目标的授权。
        writable(PATTERN, "actions", false);
        MOTIONS.forEach(key -> writable(PATTERN, key, false));
        require(List.of("patternCode", "revision", "approved", "ieApproved", "nodeApproved", "standardSeconds", "price")
                .stream().allMatch(key -> fields.canView(PATTERN, key)));
        check(input != null && input.id() != null && input.id() > 0 && input.sourceId() != null && input.sourceId() > 0
                && !input.id().equals(input.sourceId()) && input.version() != null && input.version() >= 0
                && input.sourceVersion() != null && input.sourceVersion() >= 0, "请选择两份不同的已保存版单并核对版本");
        // 反向同时复制时也以先小后大的顺序加锁。每次 load 重新应用当前版单、款号和工艺库记录范围。
        boolean targetFirst = input.id() < input.sourceId();
        var first = targetFirst ? load(PATTERN, input.id(), input.version()) : load(PATTERN, input.sourceId(), input.sourceVersion());
        var second = targetFirst ? load(PATTERN, input.sourceId(), input.sourceVersion()) : load(PATTERN, input.id(), input.version());
        var target = targetFirst ? first : second;
        var source = targetFirst ? second : first;
        if (source.getBankId() != null || target.getBankId() != null) RequestUtil.requireOpenRoute("GET /openapi/product/craft-bank/{id}");
        validateSources(PATTERN, target, true);
        validateSources(PATTERN, source, true);
        var policy = automation.getObject();
        var row = copiedIeRows(target, source, input, policy.get(DIGITS).intValueExact(), policy.get(UNIQUE));
        // 覆盖不能代替普通删行。所有原动作都须无动态值，停用列、无权字段和人员引用一并保护。
        if (input.replace()) check(dao.occupiedAction(target.getId(), input.targetLineIds()) == null,
                "原动作仍有动态列资料，请先核对原单或改用追加");
        design.validateRequired(PATTERN, row, target);
        saveLines(PATTERN, row, target, "actions");
        write(PATTERN, row, target);
        return row.getId();
    }

    /** 审核版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核版单与版型")
    public Long approvePattern(ProductPatternDTO.Action input) {
        return transition(PATTERN, input, false, true);
    }

    /** 撤审版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤审版单与版型")
    public Long unapprovePattern(ProductPatternDTO.Action input) {
        return transition(PATTERN, input, false, false);
    }

    /** 校验版单原单 -> 审核整组工艺动作 -> 记录操作和原单变更。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核版单节点组")
    public Long approvePatternNode(ProductPatternDTO.NodeAction input) {
        // 操作所属资源和目标状态由服务端固定。
        return transitionNode(PATTERN, input, true);
    }

    /** 校验版单原单 -> 撤审整组工艺动作 -> 记录操作和原单变更。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤审版单节点组")
    public Long unapprovePatternNode(ProductPatternDTO.NodeAction input) {
        // 操作所属资源和目标状态由服务端固定。
        return transitionNode(PATTERN, input, false);
    }

    /** 审核工时版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核工时版单与版型")
    public Long approveIePattern(ProductPatternDTO.Action input) {
        return transition(PATTERN, input, true, true);
    }

    /** 撤审工时版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤审工时版单与版型")
    public Long unapproveIePattern(ProductPatternDTO.Action input) {
        return transition(PATTERN, input, true, false);
    }

    /** 引用工艺库版单与版型 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_PATTERN_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "引用工艺库版单与版型")
    public Long applyBankPattern(ProductPatternDTO.Apply input) {
        allow(PATTERN, "applyBank");
        var original = load(PATTERN, input.id(), input.version());
        check(original.getActions().isEmpty() && original.getBankId() == null, "只允许空白工时引用一次工艺库");
        var source = load(BANK, input.bankId(), input.bankVersion());
        check(source.getApproved() && !source.getActions().isEmpty(), "请选择已审工艺库");
        var target = new ProductPatternDTO();
        target.setId(input.id());
        target.setVersion(input.version());
        target.setActions(copiedLines(BANK, source, "actions", false));
        return save(PATTERN, target, false, source.getId());
    }

    /** 复核范围与筛选 -> 分页读取主表和扩展。 */
    @Transactional(readOnly = true)
    public PageResult<ProductCraftBankVO> pageCraftBank(ProductPatternQueryDTO input) {
        // 先校验原始排序参数，再构造分页对象。
        var query = filtered(BANK, input);
        Page<ProductPatternEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), query);
        return PageUtil.convert2PageResult(page, views(BANK, page.getRecords(), ProductCraftBankVO::new, false));
    }

    /** 读取单条原单 -> 填充可见明细和来源。 */
    @Transactional(readOnly = true)
    public ProductCraftBankVO detailCraftBank(Long id) {
        return views(BANK, List.of(load(BANK, id, null)), ProductCraftBankVO::new, true).getFirst();
    }

    /** 当前范围内查询历史 -> 隐去快照及敏感业务值。 */
    @Transactional(readOnly = true)
    public List<ProductCraftBankVO.History> historyCraftBank(Long id) {
        allow(BANK, "history");
        load(BANK, id, null);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(log -> new ProductCraftBankVO.History(log.getOccurTime(), log.getOperation())).toList();
    }

    /** 全部命中记录按可见授权转换 -> 输出动态列和固定列。 */
    @Transactional(readOnly = true)
    public ExportData<ProductCraftBankExcelVO> exportCraftBank(ProductPatternQueryDTO input) {
        allow(BANK, "export");
        var rows = views(BANK, dao.selectList(filtered(BANK, input)), ProductCraftBankVO::new, false);
        check(!rows.isEmpty(), "当前筛选没有可导出记录");
        var fixed = rows.stream().map(row -> {
            var value = new ProductCraftBankExcelVO();
            BeanUtils.copyProperties(row, value);
            value.setApproved(row.getApproved() ? "已审核" : "草稿");

            return value;
        }).toList();
        // 普通列表按授权和公司上表设置选列，原样输出文本字段。
        var dynamic = PageWorkbook.reportColumns(design.schema(BANK)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData<>(fixed, dynamic);
    }

    /** 新增工艺库 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增工艺库")
    public Long createCraftBank(ProductPatternDTO input) {
        return save(BANK, input, true, null);
    }

    /** 修改工艺库 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改工艺库")
    public Long updateCraftBank(ProductPatternDTO input) {
        return save(BANK, input, false, null);
    }

    /** 复制工艺库 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "复制工艺库")
    public Long copyCraftBank(ProductPatternDTO.Copy input) {
        return copy(BANK, input);
    }

    /** 审核工艺库 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核工艺库")
    public Long approveCraftBank(ProductPatternDTO.Action input) {
        return transition(BANK, input, false, true);
    }

    /** 撤审工艺库 -> 复核权限、状态和来源 -> 同事务持久化并记录审计。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤审工艺库")
    public Long unapproveCraftBank(ProductPatternDTO.Action input) {
        return transition(BANK, input, false, false);
    }

    /** 校验工艺库原单 -> 审核整组工艺动作 -> 记录操作和原单变更。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核工艺库节点组")
    public Long approveCraftBankNode(ProductPatternDTO.NodeAction input) {
        // 操作所属资源和目标状态由服务端固定。
        return transitionNode(BANK, input, true);
    }

    /** 校验工艺库原单 -> 撤审整组工艺动作 -> 记录操作和原单变更。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PRODUCT_CRAFT_BANK_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤审工艺库节点组")
    public Long unapproveCraftBankNode(ProductPatternDTO.NodeAction input) {
        // 操作所属资源和目标状态由服务端固定。
        return transitionNode(BANK, input, false);
    }

    /** 仅公开工艺库和版单对应的主档服务 -> 由公共层校验来源与查询权。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 映射固定在业务端，不允许通过请求选择实际表名或服务。
        return Set.of(PageModule.productCraftBank, PageModule.productPattern);
    }

    /**
     * 复核工艺库和版单的原档入口 -> 空集合仅检查权限，非空集合按本批条件过滤 -> 只输出可见主键。
     *
     * @param module 公共层已核验查询权的来源
     * @param ids 已去重、限量的本地档案主键
     * @return 原档范围与本批主键的交集
     * @throws BusinessException 来源不匹配或缺少必要授权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 日志只保留请求规模，禁止记录具体档案和来源值。
        log.info("工艺库和版单 - 复核引用范围, size: {}", ids.size());
        // 同表中 BANK 与 PATTERN 的查询范围不同。只认可已登记的资源，禁用按编号猜测。
        require(module == PageModule.productCraftBank || module == PageModule.productPattern);
        if (ids.isEmpty()) {
            // 即使没有绑定值，版单字段目录仍受款号来源的查询和字段权限约束。
            requireReadAccess(module.source);
            return List.of();
        }
        // 复用工作簿的主键批量筛选，包含共表类别、部门和跨档案关联条件。
        return extensionIds(module.source, ids);
    }
}
