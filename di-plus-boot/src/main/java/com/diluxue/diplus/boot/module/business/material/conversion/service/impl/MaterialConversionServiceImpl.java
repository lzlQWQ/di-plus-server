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
import com.diluxue.diplus.boot.module.business.material.conversion.dao.MaterialConversionDao;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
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
    public String create(MaterialConversionAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("单位换算 - 新建, userId: {}", RequestUtil.getRequestUserId());
        var row = BeanUtil.copy(input, MaterialConversionEntity.class);
        normalize(row);
        validate(row, null);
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
    public void delete(MaterialConversionUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("单位换算 - 删除, id: {}", input.getId());
        var row = lock(input.getId(), input.getVersion());
        requireUnused(row);
        persist(row, new MaterialConversionEntity(), Wrappers.lambdaUpdate(MaterialConversionEntity.class).eq(MaterialConversionEntity::getId, row.getId())
                .set(MaterialConversionEntity::getDeleted, true));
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
    /** 单位试算只在最后一步舍入。 */
    private static final int SCALE = 8;

    /** 执行流程：核实两个单位 -> 校验公式所需参数 -> 阻止替换在用单位对。 */
    private void validate(MaterialConversionEntity row, MaterialConversionEntity old) {
        // 计量单位必须不同，同单位按一比一处理。
        check(!row.getPurchaseUnitId().equals(row.getProcessUnitId()), "相同单位无需配置换算");
        // 对应共享字典的两个有效显示名称。
        String purchase = unit(row.getPurchaseUnitId());
        String process = unit(row.getProcessUnitId());
        if (row.getByWeight()) {
            // 动态公式的输入量纲固定，避免把件数误作重量。
            check("公斤".equals(purchase) && "米".equals(process), "按克重换算须选采购单位公斤、工艺单位米");
            check(row.getPurchaseQty() == null && row.getProcessQty() == null, "按克重换算请清空固定数量");
        } else {
            // 两端的基数均须为正。
            requirePositive(row.getPurchaseQty(), row.getProcessQty(), "固定换算的两端数量必须大于零");
        }
        if (old != null && (!old.getPurchaseUnitId().equals(row.getPurchaseUnitId())
                || !old.getProcessUnitId().equals(row.getProcessUnitId()) || !old.getByWeight().equals(row.getByWeight()))) requireUnused(old);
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
        unit(purchase);
        if (purchase.equals(process)) return;
        unit(process);
        // 反向关系同样可用于物料建档。
        var pair = super.baseMapper.lockPair(purchase, process);
        check(pair != null, "请先配置并启用这两个单位的换算");
        if (pair.getByWeight()) {
            validate(pair, null);
            requirePositive(weight, width, "按克重换算需要填写正数克重及幅宽");
        }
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
        validate(row, null);
        return convert(row, input);
    }

    /** 执行流程：确定采购和工艺基数 -> 选择正反向 -> 一次乘除完成换算。 */
    static BigDecimal convert(MaterialConversionEntity row, MaterialConversionQueryDTO.Trial input) {
        var ratio = bases(row, input.getGramWeight(), input.getFabricWidth());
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
        if (pair.getByWeight() && (!fields.canView("materialItem", "gramWeight") || !fields.canView("materialItem", "fabricWidth"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var ratio = bases(pair, weight, width);
        return purchase.equals(pair.getPurchaseUnitId()) ? ratio : new Ratio(ratio.process(), ratio.purchase());
    }

    private static Ratio bases(MaterialConversionEntity row, BigDecimal weight, BigDecimal width) {
        // 固定比例以双方录入的数量建立等式。
        BigDecimal purchase = row.getPurchaseQty();
        BigDecimal process = row.getProcessQty();
        if (row.getByWeight()) {
            // 每十万米所需公斤数恰为克重乘幅宽。
            requirePositive(weight, width, "请输入正数克重和幅宽");
            purchase = weight.multiply(width);
            process = KG_CM;
        }
        return new Ratio(purchase, process);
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
