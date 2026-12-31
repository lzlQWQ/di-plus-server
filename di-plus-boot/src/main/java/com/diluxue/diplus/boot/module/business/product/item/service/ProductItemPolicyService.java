package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSequenceDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSequenceEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 款号、用料、配色分码共用的公司规则。和所属档案一起提交或回滚。
 *
 * @author lhm
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class ProductItemPolicyService {
    /** 对齐 MySQL [[:space:]]，包含从表格粘贴的不换行空格和全角空格。 */
    private static final Pattern DESIGN_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private final AutomationService automation;
    private final ProductItemDao items;
    private final ProductItemSequenceDao sequences;
    private final ProductCategoryDao categories;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;

    private static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 先锁住公司内固定记录再执行条件唯一性检查，锁持续至主档事务提交。 */
    private void lock() {
        check(items.lockPolicy() != null, "款号流水未初始化，请联系管理员");
    }

    /** 新建、恢复和编辑在合并受控字段后检查。未修改的旧档不因启用开关而被追改。 */
    public void validate(ProductItemEntity previous, ProductItemEntity item) {
        if (automation.get(LEAF) && (previous == null || !Objects.equals(previous.getCategoryId(), item.getCategoryId()))) {
            check(item.getCategoryId() != null && items.lockCategory(item.getCategoryId(),
                    resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY)) != null
                    && !items.hasChildCategory(item.getCategoryId()), "请选择可用的末级款号分类");
        }
        if (automation.get(DESIGN) && item.getDesignNo() != null
                && (previous == null || !Objects.equals(previous.getDesignNo(), item.getDesignNo()))) {
            // 与批量导入使用同一个查重键，保留历史显示值。
            String number = designKey(item.getDesignNo());
            check(StringUtils.isNotBlank(number), "设计款号不能只含空格");
            lock();
            check(!items.designConflict(item.getId(), number), "设计款号已存在");
        }
        // 手填名称也须与同一事务中生成的款名有序写入。
        if (automation.get(NAME) && (previous == null || !Objects.equals(previous.getName(), item.getName()))) {
            lock();
            if (previous == null && StringUtils.isBlank(item.getName())) {
                fields.requireEdit("productItem", "name");
                item.setName(generateName(item));
            }
        }
        check(StringUtils.isNotBlank(item.getName()), "请填写款名");
    }

    /**
     * 执行流程：去除 Unicode 空白 -> 合并等价的组合字符，对齐数据库区分重音和大小写的比较。
     * @param number 非空设计号原文
     * @return 仅用于比较的设计号，纯空白时为空串
     */
    private static String designKey(String number) {
        // 规范化限于比对，不改写用户提交的设计资料。
        return Normalizer.normalize(DESIGN_SPACE.matcher(number).replaceAll(""), Normalizer.Form.NFC);
    }

    /**
     * 执行流程：读取已有策略 -> 汇总每个输入键的原始行号 -> 批量查库并标记所有冲突行。
     * 关闭的策略不查对应档案。校验不占号，真正保存时仍须在事务中复核。
     * @param inputs 已按本次字段授权解析的导入行
     * @param rowNumbers 同序原始 Excel 行号，允许不连续
     * @param errors 模板列错误集合，业务问题可修正重传，权限或数据库异常继续抛出
     */
    void validateImport(List<ProductItemAddDTO> inputs, List<Integer> rowNumbers, ExcelImportErrors errors) {
        // 保存时仍锁内重验。预检也须有至少一种建档阶段，避免借查重探测全库占号。
        var stage = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM).productStage();
        if (!stage.allows(false) && !stage.allows(true)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        // 三项开关只控制本次预检，不跨请求缓存。
        boolean requireLeaf = automation.get(LEAF);
        // 未启用查重的旧档仍可保留相同设计款号。
        boolean checkDesign = automation.get(DESIGN);
        // 启用自动命名后允许空款名，不能在预检阶段发放流水。
        boolean autoName = automation.get(NAME);
        // 一个分类可能对应多行，越界与非末级统一报错。
        var categoriesByLine = new HashMap<Long, List<Integer>>();
        // 同一设计号的所有行都应允许修正，包括首行。
        var designsByLine = new HashMap<String, List<Integer>>();
        // 按原始导入顺序逐行检查已提交字段。
        for (int index = 0; index < inputs.size(); index++) {
            // 将模板原始行号与已授权的业务值配对。
            var input = inputs.get(index);
            int line = rowNumbers.get(index);
            // 仅在公司关闭自动命名时强制填写。
            if (!autoName && StringUtils.isBlank(input.getName())) {
                errors.add(line, "name", "请填写款名");
            }
            // 未选分类立即提示，有值时批量复核来源和层级。
            if (requireLeaf) {
                if (input.getCategoryId() == null) {
                    errors.add(line, "categoryId", "请选择可用的末级款号分类");
                } else {
                    categoriesByLine.computeIfAbsent(input.getCategoryId(), key -> new ArrayList<>()).add(line);
                }
            }
            // 空设计号可省略，非空的规范键进入公司级查重。
            if (checkDesign && input.getDesignNo() != null) {
                // 与保存阶段一致，规范化后全空不得视为有效编号。
                String key = designKey(input.getDesignNo());
                if (key.isEmpty()) {
                    errors.add(line, "designNo", "设计款号不能只含空格");
                } else {
                    designsByLine.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
                }
            }
        }
        // 分类只在当前人范围内查，不能从错误原因判断越权分类是否存在。
        if (!categoriesByLine.isEmpty()) {
            // 批量读取有权使用的末级分类并标记余下所有输入行。
            var visibleLeaves = new HashSet<>(items.importLeaves(categoriesByLine.keySet(),
                    resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY)));
            categoriesByLine.forEach((id, lines) -> {
                if (!visibleLeaves.contains(id)) {
                    lines.forEach(line -> errors.add(line, "categoryId", "请选择可用的末级款号分类"));
                }
            });
        }
        // 查重包含无权浏览的档案，错误仅定位用户自己上传的单元格。
        if (!designsByLine.isEmpty()) {
            // 历史设计号可能以分解形式保存，先规范化再比对。
            var occupied = items.occupiedDesignNumbers(designsByLine.keySet()).stream()
                    .map(ProductItemPolicyService::designKey).collect(Collectors.toSet());
            designsByLine.forEach((key, lines) -> {
                if (lines.size() > 1 || occupied.contains(key)) {
                    lines.forEach(line -> errors.add(line, "designNo", "批内重复或设计款号已占用"));
                }
            });
        }
    }

    /** 最终集合包含此次未提交的隐藏值，错误信息不透露其他客户、款号和创建人。 */
    public void validateCustomers(Long itemId, List<ProductItemCustomerEntity> submitted) {
        if (submitted.isEmpty() || !automation.get(CUSTOMER)) return;
        var numbers = new HashSet<String>();
        for (var row : submitted) {
            var number = StringUtils.stripToNull(row.getCustomerItemCode());
            if (number != null) check(numbers.add(number), "客户款号不能重复");
        }
        if (numbers.isEmpty()) return;
        lock();
        check(!items.customerConflict(itemId, numbers), "客户款号已存在");
    }

    /** 生成时只读取有权选择和查看的分类，不从前端接收展示名。 */
    private ProductCategoryEntity category(Long id) {
        StpAdminUtil.checkPermission("product:category:query");
        if (!fields.canView("productItem", "categoryId") || !fields.canView("productCategory", "name")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var source = id == null ? null : categories.lockTarget(id, resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY));
        check(source != null, "自动生成款名需要可用的款号分类");
        return source;
    }

    /** 性别取启用字典显示名，未选择时保留原衣智的空段。 */
    private String gender(Long id) {
        if (id == null) return "";
        if (!fields.canView("productItem", "genderId")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        return items.optionRows(List.of(ProductItemDictionaries.DICTIONARIES.get("genderId"))).stream()
                .filter(v -> id.equals(v.getId()) && Boolean.FALSE.equals(v.getDisabledFlag()) && Boolean.FALSE.equals(v.getDictDisabledFlag()))
                .findFirst().orElseThrow(() -> new BusinessException(UserErrorCode.PARAM_ERROR, "性别选项已失效")).getDataLabel();
    }

    /** 按完整字符截取尾部或补零，流水超过位数时继续增长。 */
    static String fit(String value, int width, boolean truncate) {
        int count = value.codePointCount(0, value.length());
        if (width == 0) return value;
        if (count < width) return "0".repeat(width - count) + value;
        return truncate ? value.substring(value.offsetByCodePoints(0, count - width)) : value;
    }

    /** 先按三段配置组装前缀，再按公司和前缀领取流水，跳过手工录入的同名档案。 */
    private String generateName(ProductItemEntity item) {
        var parts = PARTS.stream().map(automation::get).toList();
        var source = parts.contains("1") || parts.contains("3") ? category(item.getCategoryId()) : null;
        String parent = parts.contains("3") && source.getParentId() != null && source.getParentId() > 0
                ? category(source.getParentId()).getName() : "";
        String sex = parts.contains("2") ? gender(item.getGenderId()) : "";
        var name = new StringBuilder();
        for (int index = 0; index < parts.size(); index++) {
            String part = switch (parts.get(index)) {
                case "1" -> source.getName();
                case "2" -> sex;
                case "3" -> parent;
                default -> null;
            };
            if (part != null) name.append(fit(part, automation.get(WIDTHS.get(index)).intValueExact(), true));
        }
        int width = automation.get(SERIAL).intValueExact();
        String prefix = name.toString();
        check(prefix.length() + width <= 160, "自动款名超过 160 个字符，请调整配置");
        if (width == 0) return prefix;
        var sequence = sequences.selectOne(Wrappers.lambdaQuery(ProductItemSequenceEntity.class)
                .eq(ProductItemSequenceEntity::getPrefix, prefix));
        if (sequence == null) {
            sequence = new ProductItemSequenceEntity();
            sequence.setPrefix(prefix);
            sequence.setLastNumber(0L);
        }
        String result;
        do {
            sequence.setLastNumber(Math.incrementExact(sequence.getLastNumber()));
            result = prefix + fit(sequence.getLastNumber().toString(), width, false);
            check(result.length() <= 160, "自动款名超过 160 个字符，请调整配置");
        } while (items.exists(Wrappers.lambdaQuery(ProductItemEntity.class).eq(ProductItemEntity::getName, result)));
        int writes = sequence.getId() == null ? sequences.insert(sequence) : sequences.updateById(sequence);
        check(writes == 1, "款名流水保存失败");
        return result;
    }

    /**
     * 选择窗口和最终保存使用同一份规则。转生产后依据目标单据重新判断。
     *
     * 执行流程：步骤一 -> 检查主开关 -> 步骤二 -> 按目标单据核对独立例外。
     *
     * @param target 本次选择或保存的目标单据
     * @return 是否必须是已允许下单的款号
     */
    public boolean requiresOrderAllowance(BizOrderTypeEnum target) {
        // 仅当公司启用了主开关，才读取对应例外。未识别的目标不得沿用来源例外。
        if (!automation.get(ITEM_ORDERS)) return false;
        if (target == BizOrderTypeEnum.SAMPLE_ORDER) return !automation.get(APS_ORDERS);
        if (target == BizOrderTypeEnum.SALES_ORDER) return !automation.get(IMS_ORDERS);
        return true;
    }

    /**
     * 仅在订单保存事务已经锁定来源后复核新增或替换的款号，不接收客户端提交的许可值。
     * 执行流程：无新款或公司未启用时返回 -> 仅样品、销售目标可按各自开关豁免 ->
     * 其余情况在原共享锁内按款号写入范围统计已许可主款，任一缺失则整单退回。
     * @param target 实际落库的目标单据类型，转产始终传生产订单
     * @param itemIds 由已校验的订单行、销售规格或样品单头取得的去重款号主键
     * @throws BusinessException 存在未许可、已停用或超出范围的主款
     */
    public void requireOrderable(BizOrderTypeEnum target, Set<Long> itemIds) {
        // 关闭主开关时保留原有下单条件，不额外查询档案或读取例外配置。
        if (itemIds.isEmpty() || !requiresOrderAllowance(target)) return;
        // 三个保存入口均已按来源取得共享锁，批量复核不升级排他锁。旧值为空不能视为允许。
        var allowed = Wrappers.lambdaQuery(ProductItemEntity.class)
                .in(ProductItemEntity::getId, itemIds).isNull(ProductItemEntity::getOwnerSetId)
                .eq(ProductItemEntity::getDisabledFlag, false).eq(ProductItemEntity::getOrderAllowedFlag, true);
        // 只核对总数，不读取款号详情，也不在错误中区分越权、缺失或未许可的具体记录。
        check(items.selectCount(scopes.query(allowed, DataScopeTypeEnum.PRODUCT_ITEM,
                ProductItemEntity::getDepartmentId)) == itemIds.size(), "所选款号未允许下单或已不可用，请核对后重试");
    }

    /** 限制所有实际改动，包括删除、调整顺序、同步物料快照和明细扩展列。 */
    public void checkMutable(Long itemId) {
        if (automation.get(FROZEN)) check(!items.usedInProduction(itemId), "此款已有生产订单或制单，不能修改用料或配色分码");
    }

    /** 面料、辅料的上限按同一百分数单位比较，0 不限制。 */
    void checkLoss(boolean accessory, BigDecimal rate) {
        if (rate == null || rate.signum() == 0) return;
        var limit = automation.get(accessory ? ACCESSORY : FABRIC);
        check(limit.signum() == 0 || rate.compareTo(limit) <= 0, accessory ? "辅料损耗率超过公司上限" : "面料损耗率超过公司上限");
    }

    /** 保存新增用料时才触发分码，重复提交不追补历史行。 */
    boolean defaultSizes() {
        return automation.get(SIZES);
    }

    /** 确认与订单备料沿用同一依赖规则，只在新增用料时触发。 */
    boolean confirmNewMaterials() {
        return automation.get(CONFIRM) && automation.get(
                com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies.CONFIRM);
    }
}
