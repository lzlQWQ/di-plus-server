package com.diluxue.diplus.boot.module.business.material.conversion.service.impl;

import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.material.conversion.dao.MaterialConversionDao;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单位换算服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialConversionServiceImpl extends ServiceImpl<MaterialConversionDao, MaterialConversionEntity> implements MaterialConversionService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;

    @Resource
    private UserService auditUsers;


    private final FieldAccess fields;
    private final DictDataDao dictionaries;
    /** 相邻调整通过事务代理逐条记录变更。 */
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<MaterialConversionService> audited;
    /** 按业务类型及授权主键查询审计摘要，不回传内部差异。 */
    @Resource
    private com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao logs;
    /**
     * 分页查询单位换算。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<MaterialConversionVO> queryPage(MaterialConversionQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("单位换算 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<MaterialConversionEntity> page = super.page(PageUtil.convert2PageQuery(query), pageFields.restrict(query.toWrapper(), "materialConversion", query.getExtensionFilter()));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /**
     * 查询单位换算详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public MaterialConversionVO queryDetail(Long id) {
        // 详情和列表使用相同的范围来源。
        log.info("单位换算 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        MaterialConversionEntity row = super.lambdaQuery().eq(MaterialConversionEntity::getId, id).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        return views(List.of(row), true).get(0);
    }

    /** 复核原档案存在及停用状态查看权后，只输出最近一百条变更动作和时间。 */
    @Override
    @Transactional(readOnly = true)
    public List<MaterialConversionVO.History> history(Long id) {
        if (!fields.canView("materialConversion", "disabledFlag")) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少单位换算状态查看权限", id);
        }
        // 不接受历史接口自报业务类型，已删除档案不能借历史入口读取。
        queryDetail(id);
        var query = new com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new MaterialConversionVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /**
     * 批量转换单位换算视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<MaterialConversionVO> views(List<MaterialConversionEntity> rows, boolean detail) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<MaterialConversionVO> result = BeanUtil.copyList(rows, MaterialConversionVO.class);
        auditUsers.fillAuditNames(result, "materialConversion", detail);
        return result;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private MaterialConversionEntity lock(Long id, Integer version) {
        // 锁定后事务中的首次一致性读取可见该行最新状态。
        Integer locked = super.baseMapper.lockVersion(id);
        if (locked == null) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        if (!version.equals(locked)) throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        // 锁定记录后继续限定同一范围。
        return super.getById(id);
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(MaterialConversionEntity row) {
        // 统一换算名称的空白语义。
        row.setName(StringUtils.stripToNull(row.getName()));
        // 未指定按克重幅宽换算时采用新建默认值。
        if (row.getByWeight() == null) row.setByWeight(false);
        // 统一备注的空白语义。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增单位换算")
    public String create(MaterialConversionAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("单位换算 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, MaterialConversionEntity.class);
        normalize(row);
        validate(row, null);
        // 顺序由系统追加，客户端不可绕过移动权限直接指定。
        Integer last = super.baseMapper.lockLastOrder();
        check(last == null || last < Integer.MAX_VALUE, "排序号已达上限");
        row.setSortOrder(last == null ? 1 : last + 1);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "这两个单位已有换算，正反向无需重复配置", null);
        }
        var createdId = row.getId().toString();
        pageFields.save("materialConversion",Long.valueOf(createdId),input.getExtensions(),true);
        return createdId;
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改单位换算")
    public void update(MaterialConversionUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("单位换算 - 编辑, id: {}", input.getId());
        var old = lock(input.getId(), input.getVersion());
        var original = BeanUtil.copy(old, MaterialConversionUpdateDTO.class);
        var row = BeanUtil.copy(fields.merge(original, input), MaterialConversionEntity.class);
        normalize(row);
        validate(row, old);
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(MaterialConversionEntity.class).eq(MaterialConversionEntity::getId, old.getId());
        var patch = new MaterialConversionEntity();
        // 换算名称按合并结果比较。
        update.set(!Objects.equals(old.getName(), row.getName()), MaterialConversionEntity::getName, row.getName());
        // 采购单位按合并结果比较。
        update.set(!Objects.equals(old.getPurchaseUnitId(), row.getPurchaseUnitId()), MaterialConversionEntity::getPurchaseUnitId, row.getPurchaseUnitId());
        // 工艺单位按合并结果比较。
        update.set(!Objects.equals(old.getProcessUnitId(), row.getProcessUnitId()), MaterialConversionEntity::getProcessUnitId, row.getProcessUnitId());
        // 按克重幅宽换算按合并结果比较。
        update.set(!Objects.equals(old.getByWeight(), row.getByWeight()), MaterialConversionEntity::getByWeight, row.getByWeight());
        // 采购数量按合并结果比较。
        update.set(!Objects.equals(old.getPurchaseQty() == null ? null : old.getPurchaseQty().stripTrailingZeros(), row.getPurchaseQty() == null ? null : row.getPurchaseQty().stripTrailingZeros()), MaterialConversionEntity::getPurchaseQty, row.getPurchaseQty());
        // 工艺数量按合并结果比较。
        update.set(!Objects.equals(old.getProcessQty() == null ? null : old.getProcessQty().stripTrailingZeros(), row.getProcessQty() == null ? null : row.getProcessQty().stripTrailingZeros()), MaterialConversionEntity::getProcessQty, row.getProcessQty());
        // 备注按合并结果比较。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), MaterialConversionEntity::getRemark, row.getRemark());
        // 共享本次锁定的主记录与版本，扩展值变化也须推进主版本。
        boolean extensionsChanged = input.getExtensions() != null
                && pageFields.save("materialConversion", input.getId(), input.getExtensions(), false);
        if (!extensionsChanged && StringUtils.isBlank(update.getSqlSet())) return;
        persist(old, patch, update);
    }

    /** 执行流程：核实修改权 -> 检查引用或生效条件 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "启停单位换算")
    public void updateStatus(MaterialConversionUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("单位换算 - 启停, id: {}", input.getId());
        fields.requireEdit("materialConversion", "disabledFlag");
        var row = lock(input.getId(), input.getVersion());
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 停用前检查引用，启用前重新校验依赖。
        if (input.getDisabledFlag()) {
            requireUnused(row);
        } else {
            validate(row, row);
        }
        persist(row, new MaterialConversionEntity(), Wrappers.lambdaUpdate(MaterialConversionEntity.class).eq(MaterialConversionEntity::getId, row.getId())
                .eq(MaterialConversionEntity::getDisabledFlag, row.getDisabledFlag()).set(MaterialConversionEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定可见记录 -> 排除引用 -> 在范围内按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#args[0].id", operation = "删除单位换算")
    public void delete(MaterialConversionUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("单位换算 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        requireUnused(row);
        persist(row, new MaterialConversionEntity(), Wrappers.lambdaUpdate(MaterialConversionEntity.class).eq(MaterialConversionEntity::getId, row.getId())
                .set(MaterialConversionEntity::getDeleted, true));
    }

    /** 按完整顺序加锁，复核发起行的版本，交换相邻位置并压紧历史同序号与删除形成的空位。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePosition(MaterialConversionUpdateDTO.Position input) {
        fields.requireEdit("materialConversion", "sortOrder");
        if (!fields.canView("materialConversion", "sortOrder")) {
            throw failure(UserErrorCode.NO_PERMISSION, "无权查看换算顺序", input.getId());
        }
        check("up".equals(input.getDirection()) || "down".equals(input.getDirection()), "移动方向无效");
        // 一次按相同顺序锁住公司的规则，避免两个并发的相反方向先锁各自发起行。
        var rows = new java.util.ArrayList<>(super.baseMapper.lockOrdered());
        int current = rows.stream().map(MaterialConversionEntity::getId).toList().indexOf(input.getId());
        if (current < 0 || !Objects.equals(rows.get(current).getVersion(), input.getVersion())) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", input.getId());
        }
        // 禁止首尾越界；相邻的两条和受空号影响的记录分别留痕。
        int next = "up".equals(input.getDirection()) ? current - 1 : current + 1;
        check(next >= 0 && next < rows.size(), "已到达列表边界");
        java.util.Collections.swap(rows, current, next);
        for (int index = 0; index < rows.size(); index++) {
            MaterialConversionEntity row = rows.get(index);
            if (!Objects.equals(row.getSortOrder(), index + 1)) audited.getObject().applyPosition(row, index + 1);
        }
    }

    /** 已锁定的单行按原版本和序号执行更新，任一失败均回滚整次移动。 */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_CONVERSION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "调整单位换算顺序")
    public void applyPosition(MaterialConversionEntity row, int position) {
        fields.requireEdit("materialConversion", "sortOrder");
        persist(row, new MaterialConversionEntity(), Wrappers.lambdaUpdate(MaterialConversionEntity.class)
                .eq(MaterialConversionEntity::getId, row.getId())
                .eq(MaterialConversionEntity::getSortOrder, row.getSortOrder())
                .set(MaterialConversionEntity::getSortOrder, position));
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(MaterialConversionEntity current, MaterialConversionEntity patch, LambdaUpdateWrapper<MaterialConversionEntity> update) {
        // 乐观锁、审计字段与 JSON 类型处理器由带实体更新触发。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, update)) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "这两个单位已有换算，正反向无需重复配置", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /** 计量单位与款号档案复用同一字典。 */
    private static final String UNIT = "product_unit";
    /** 面料克重以克每平方米计，厘米转米及克转公斤共需除以十万。 */
    private static final BigDecimal KG_CM = BigDecimal.valueOf(100000);
    /** 旧衣智码换米系数。 */
    private static final BigDecimal METRES_PER_YARD = new BigDecimal("0.9144");
    /** 沿用历史公式的公斤转磅系数，保留与旧计算单的可比性。 */
    private static final BigDecimal POUNDS_PER_KG = new BigDecimal("2.2046");
    /** 档案录入的幅宽单位为厘米，旧式卷重按英寸计。 */
    private static final BigDecimal CM_PER_INCH = new BigDecimal("2.54");
    /** 旧衣智按英寸幅宽及克重折算每码磅数时使用的业务系数。 */
    private static final BigDecimal INCH_YARD_POUND_FACTOR = new BigDecimal("0.00005125");
    /** 单位试算只在最后一步舍入。 */
    private static final int SCALE = 8;

    /** 执行流程：核实两个单位 -> 校验公式所需参数 -> 阻止替换在用单位对。固定比例不返回克重公式。 */
    private WeightFormula validate(MaterialConversionEntity row, MaterialConversionEntity old) {
        // 计量单位必须不同，同单位按一比一处理。
        check(!row.getPurchaseUnitId().equals(row.getProcessUnitId()), "相同单位无需配置换算");
        // 对应共享字典的两个有效显示名称。
        String purchase = unit(row.getPurchaseUnitId());
        String process = unit(row.getProcessUnitId());
        // 只使用持锁复核后的计量单位，接口不接收自定义表达式。
        WeightFormula formula = null;
        if (row.getByWeight()) {
            formula = weightFormula(purchase, process);
            check(row.getPurchaseQty() == null && row.getProcessQty() == null, "按克重换算请清空固定数量");
        } else {
            // 两端的基数均须为正。
            requirePositive(row.getPurchaseQty(), row.getProcessQty(), "固定换算的两端数量必须大于零");
        }
        if (old != null && (!old.getPurchaseUnitId().equals(row.getPurchaseUnitId())
                || !old.getProcessUnitId().equals(row.getProcessUnitId()) || !old.getByWeight().equals(row.getByWeight()))) requireUnused(old);
        return formula;
    }

    /** 采购方向与质量方向相反时互换分子分母，按面积换算不使用幅宽。 */
    record WeightFormula(boolean reverse, boolean needsWidth, BigDecimal factor, BigDecimal divisor) {}

    /**
     * 步骤一 -> 从两个已验证的字典标签确定质量端和长度端 -> 步骤二 -> 套用旧端固定系数。
     * @param purchase 采购单位显示名
     * @param process 工艺单位显示名
     * @return 未提前舍入的克重换算参数
     */
    static WeightFormula weightFormula(String purchase, String process) {
        // 只认完整单位名，不能把“厘米”“平方米”模糊识别成米。
        String left = purchase.trim().toLowerCase(java.util.Locale.ROOT);
        String right = process.trim().toLowerCase(java.util.Locale.ROOT);
        boolean reverse = !List.of("公斤", "千克", "kg", "磅", "lb", "lbs", "斤", "jin").contains(left);
        String mass = reverse ? right : left;
        String measure = reverse ? left : right;
        // 旧单位公式的斤转条、斤转厘米另有单独基数。
        if ("斤".equals(mass) || "jin".equals(mass)) {
            boolean strip = "条".equals(measure) || "strip".equals(measure);
            check(strip || "厘米".equals(measure) || "cm".equals(measure), "按克重换算时斤只能与条或厘米配对");
            return new WeightFormula(reverse, strip, BigDecimal.ONE, BigDecimal.valueOf(13200));
        }
        // 公斤或磅乘长度对应的米数。每平方米公斤数直接由克重除以一千得到。
        boolean kg = List.of("公斤", "千克", "kg").contains(mass);
        check(kg || List.of("磅", "lb", "lbs").contains(mass), "按克重换算需要公斤、磅或斤");
        if (kg && List.of("平方米", "㎡", "m²", "m2").contains(measure)) {
            return new WeightFormula(reverse, false, BigDecimal.ONE, BigDecimal.valueOf(1000));
        }
        boolean yard = List.of("码", "碼", "yd", "yds").contains(measure);
        check(yard || "米".equals(measure) || "m".equals(measure), "请选米或码，公斤也可配平方米");
        BigDecimal length = yard ? METRES_PER_YARD : BigDecimal.ONE;
        return new WeightFormula(reverse, true, kg ? length : length.multiply(POUNDS_PER_KG), KG_CM);
    }

    /** 执行流程：锁定字典选项 -> 排除跨字典及失效引用。 */
    private String unit(Long id) {
        // 使用当前读，避免选中后字典发生变化。
        String label = dictionaries.lockActiveLabel(UNIT, id);
        check(label != null, "计量单位不存在或已停用");
        return label;
    }

    /** 执行流程：查找两个方向的引用 -> 有物料使用则拒绝移除。 */
    private void requireUnused(MaterialConversionEntity row) {
        check(!super.baseMapper.referenced(row.getPurchaseUnitId(), row.getProcessUnitId()), "该换算仍有物料引用");
    }

    /** 执行流程：按单位锁定规则 -> 相同单位直接通过，否则校验生效关系与面料参数。 */
    @Override
    public void verifyPair(Long purchase, Long process, BigDecimal weight, BigDecimal width) {
        // 同单位也必须是有效字典值。
        if (purchase.equals(process)) {
            unit(purchase);
            return;
        }
        // 反向关系同样可用于物料建档。
        var pair = super.baseMapper.lockPair(purchase, process);
        check(pair != null, "请先配置并启用这两个单位的换算");
        // 建档与试算复用同一套公式和参数校验，面积模式不要求幅宽。
        bases(pair, validate(pair, null), weight, width);
    }

    /** 执行流程：核对查看权 -> 读取有效规则 -> 按方向进行高精度计算。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal calculate(MaterialConversionQueryDTO.Trial input) {
        // 试算不得成为隐藏系数的旁路。
        for (String key : List.of("purchaseUnitId", "processUnitId", "byWeight", "purchaseQty", "processQty", "disabledFlag")) {
            if (!fields.canView("materialConversion", key)) throw failure(UserErrorCode.NO_PERMISSION, "缺少换算字段查看权限", input.getId());
        }
        // 使用保存后的关系，两端字典必须仍然有效。
        var row = super.getById(input.getId());
        check(row != null && !row.getDisabledFlag(), "换算不存在或已停用");
        return convert(row, validate(row, null), input);
    }

    /** 执行流程：确定采购和工艺基数 -> 选择正反向 -> 一次乘除完成换算。 */
    static BigDecimal convert(MaterialConversionEntity row, WeightFormula formula, MaterialConversionQueryDTO.Trial input) {
        // 乘完全部分子后只做一次除法。
        var ratio = bases(row, formula, input.getGramWeight(), input.getFabricWidth());
        return input.getQuantity().multiply(input.getReverse() ? ratio.purchase() : ratio.process())
                .divide(input.getReverse() ? ratio.process() : ratio.purchase(), SCALE, RoundingMode.HALF_UP);
    }

    @Override
    public Ratio ratio(Long purchase, Long process, BigDecimal weight, BigDecimal width) {
        for (String key : List.of("purchaseUnitId", "processUnitId", "byWeight", "purchaseQty", "processQty", "disabledFlag")) {
            if (!fields.canView("materialConversion", key)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var pair = super.baseMapper.lockPair(purchase, process);
        check(pair != null, "单位换算关系已失效");
        // 只有公式需要幅宽时才读取该字段，不能通过试算推断被隐藏的克重或幅宽。
        WeightFormula formula = validate(pair, null);
        String resource = MaterialArchive.current().resource;
        if (formula != null && (!fields.canView(resource, "gramWeight")
                || (formula.needsWidth() && !fields.canView(resource, "fabricWidth")))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var ratio = bases(pair, formula, weight, width);
        return purchase.equals(pair.getPurchaseUnitId()) ? ratio : new Ratio(ratio.process(), ratio.purchase());
    }

    /** 执行流程：复核采购和辅助单位 -> 按公式检查必要参数 -> 生成未舍入的双向换算基数。 */
    @Override
    public Ratio auxiliaryRatio(Long purchase, Long auxiliary, AuxiliaryInput data) {
        // 严格匹配字典有效标签，避免厘米、平方米等单位误命中。
        String mass = unit(purchase).trim().toLowerCase(java.util.Locale.ROOT);
        String length = unit(auxiliary).trim().toLowerCase(java.util.Locale.ROOT);
        boolean metre = List.of("米", "m").contains(length);
        boolean yard = List.of("码", "碼", "yd", "yds").contains(length);
        boolean kg = List.of("公斤", "千克", "kg").contains(mass);
        boolean lb = List.of("磅", "lb", "lbs").contains(mass);
        BigDecimal gap = data.gap();
        BigDecimal weight = data.weight();
        BigDecimal width = data.width();
        // 旧码米公式以 1.0936 为基数。空差系数和百分比互斥，不按数值猜测。
        if ("YARD_FACTOR".equals(data.mode()) || "YARD_PERCENT".equals(data.mode())) {
            check(metre && List.of("码", "碼", "yd", "yds").contains(mass), "空差换码要求采购单位为码、辅助单位为米");
            BigDecimal metres = new BigDecimal("1.0936");
            if ("YARD_FACTOR".equals(data.mode())) {
                check(gap != null && gap.signum() > 0, "空差系数必须大于零");
                return new Ratio(metres, gap);
            }
            BigDecimal hundred = BigDecimal.valueOf(100);
            check(gap != null && gap.signum() >= 0 && gap.compareTo(hundred) < 0, "空差百分比须大于等于零并小于一百");
            return new Ratio(metres.multiply(hundred), hundred.subtract(gap));
        }
        // 采购和辅助各用独立字典项，不能在同一个单位上重复登记。
        if ("METRE_FACTOR".equals(data.mode())) {
            check(metre && List.of("米", "m").contains(mass) && !purchase.equals(auxiliary), "请选两个不同的米制单位");
            check(gap != null && gap.signum() > 0, "空差系数必须大于零");
            return new Ratio(gap, BigDecimal.ONE);
        }
        // 克重按每码克数或按加宽两英寸的旧口径试算，档案幅宽统一按厘米。
        if ("GRAM_PER_YARD".equals(data.mode())) {
            check(yard && (kg || lb), "每码克重要求采购单位为公斤或磅、辅助单位为码");
            check(weight != null && weight.signum() > 0, "请填写正数克重");
            return new Ratio(kg ? weight : weight.multiply(POUNDS_PER_KG), BigDecimal.valueOf(1000));
        }
        if ("INCH_ALLOWANCE".equals(data.mode())) {
            check(yard && lb, "加宽两英寸要求采购单位为磅、辅助单位为码");
            requirePositive(weight, width, "请输入正数克重和幅宽");
            return new Ratio(weight.multiply(new BigDecimal("1.4")).multiply(width.add(new BigDecimal("5.08"))).multiply(POUNDS_PER_KG),
                    BigDecimal.valueOf(60000).multiply(CM_PER_INCH));
        }
        // 旧衣智 yardToKgInch2 采用独立英寸系数，不能用通用米码换算替代或自动再加两英寸。
        if ("INCH_YARD_KG".equals(data.mode())) {
            // 辅助码与采购公斤双向共用同一比率，参数必须来自有效档案。
            check(yard && kg, "英寸系数换算要求采购单位为公斤、辅助单位为码");
            requirePositive(weight, width, "请输入正数克重和幅宽");
            // 厘米转英寸的除数并入分母，保留完整精度至数量试算的最后一次舍入。
            return new Ratio(width.multiply(weight).multiply(INCH_YARD_POUND_FACTOR), CM_PER_INCH.multiply(POUNDS_PER_KG));
        }
        // 毛净重模式按卷扣除空差，码模式另扣纸筒。
        check(kg && (yard && "NET_YARD".equals(data.mode()) || metre && "NET_METRE".equals(data.mode())), "请核对卷重试算单位和公式");
        check(gap != null && gap.signum() >= 0, "请在辅助单位填写空差");
        if (yard) check(data.paper() != null && data.paper().signum() >= 0, "请在辅助单位填写纸筒重量");
        BigDecimal gross = data.gross();
        BigDecimal deduction = yard ? gap.add(data.paper()) : gap;
        requirePositive(weight, width, "请输入正数克重和幅宽");
        check(gross != null && deduction != null && deduction.signum() >= 0 && gross.compareTo(deduction) > 0,
                "请核对整布重量与扣重，扣除后净重必须大于零");
        // 整布每米公斤数等于净布每米公斤数乘毛重除净重，交叉相乘保留全部小数位。
        WeightFormula formula = weightFormula(mass, length);
        return new Ratio(weight.multiply(width).multiply(formula.factor()).multiply(gross),
                formula.divisor().multiply(gross.subtract(deduction)));
    }

    /** 执行流程：固定模式读取两端基数 -> 动态模式校验必需参数并按规则方向返回未舍入的基数。 */
    private static Ratio bases(MaterialConversionEntity row, WeightFormula formula, BigDecimal weight, BigDecimal width) {
        // 固定比例以双方录入的数量建立等式。
        if (!row.getByWeight()) return new Ratio(row.getPurchaseQty(), row.getProcessQty());
        // 克重以克每平方米输入，幅宽在物料档案中统一以厘米输入。
        check(formula != null && weight != null && weight.signum() > 0, "请输入正数克重");
        BigDecimal mass = weight.multiply(formula.factor());
        if (formula.needsWidth()) {
            check(width != null && width.signum() > 0, "请输入正数幅宽");
            mass = mass.multiply(width);
        }
        return formula.reverse() ? new Ratio(formula.divisor(), mass) : new Ratio(mass, formula.divisor());
    }

    /** 执行流程：检查两端参数 -> 任一缺失或非正即提示调整。 */
    private static void requirePositive(BigDecimal left, BigDecimal right, String message) {
        check(left != null && right != null && left.signum() > 0 && right.signum() > 0, message);
    }
    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("单位换算 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 执行流程：按字典编码分流 -> 保护内置分类 -> 拒绝变更已引用的选项。 */
    @Override
    public void checkRemoval(String code, Long optionId) {
        // 字典服务持有原选项写锁，业务建档通过共享锁与之互斥。
        if (!java.util.Set.of(UNIT, "material_color", "material_year", "product_season").contains(code)) return;
        check(optionId != null, "物料基础字典，不能停用、删除或更换编码");
        check(!super.baseMapper.usesOption(optionId), "该字典项已被物料引用，请先解除引用");
    }
}
