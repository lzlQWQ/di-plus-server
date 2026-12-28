package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSequenceDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSequenceEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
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
    private final AutomationService automation;
    private final ProductItemDao items;
    private final ProductItemSequenceDao sequences;
    private final ProductCategoryDao categories;
    private final DataScopeResolver resolver;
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
            String number = StringUtils.deleteWhitespace(item.getDesignNo());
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

    /** 限制所有实际改动，包括删除、调整顺序、同步物料快照和明细扩展列。 */
    void checkMutable(Long itemId) {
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
}
