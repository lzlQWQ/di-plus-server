package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import java.util.*;
import java.util.function.Predicate;
import java.math.BigDecimal;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;

/** 分组白名单、差异合并及快照约束。仅用固定字段名读写属性，禁止把请求键当作属性路径。 */
final class ProductItemTechRules {
    private ProductItemTechRules() {}

    enum Group {
        CONSUMPTION("Consumption", "schemeName", "materialLineId", "styleColor", "styleSize", "colorNumber", "specName", "quantity", "lossRate", "price", "remark"),
        PACK("Pack", "name", "picture", "remark"),
        /** 本款按包装分类与款色配置配发数量。 */
        STANDARD("Standard", "schemeName", "name", "styleColor", "packPartId", "issueQty", "price", "remark"),
        /** 报关品名及税号按目的地和款色维护。 */
        CUSTOMS("Customs", "country", "code", "name", "englishName", "customsUnit", "styleColor", "tagRate", "formula", "remark"),
        /** 纸样按款独立审核，附原始文件和预览图。 */
        PAPER("Paper", "schemeName", "code", "name", "paperDate", "picture", "paperFile", "remark"),
        /** 图样可关联本款已审核纸样。 */
        PATTERN("Pattern", "code", "name", "paperId", "picture", "processRemark", "price", "remark"),
        /** 同一国别、唛号下按行顺序保存图示和成分。 */
        WASH("Wash", "code", "name", "country", "picture", "remark", "washSymbol", "composition"),
        FEE("Fee", "name", "price", "remark"),
        GRADE("Grade", "name", "styleSize", "measureUnit", "measureValue", "positiveError", "negativeError", "washValue", "originalValue", "customerValue", "stepBefore", "stepAfter", "stepOverride", "remark"),
        FITTING("Fitting", "personName", "personCode", "departmentName", "name", "measureUnit", "measureValue", "remark"),
        /** 客户尺寸按内部裁剪号及部位逐格保留客户提供的原文。 */
        CUSTOMER("Customer", "personName", "personCode", "departmentName", "internalCutNo", "matchNo", "deptNo", "cutNo", "sex", "deploy", "name", "sizeText", "remark"),
        FILL("Fill", "name", "styleSize", "fillArea", "fillRate", "picture", "remark"),
        BOX("Box", "schemeName", "name", "styleSize", "pieces", "boxLength", "boxWidth", "boxHeight", "boxWeight", "netWeight", "remark");

        final String code;
        final String resource;
        final String section;
        final Set<String> keys;

        Group(String name, String... fields) {
            code = name.toLowerCase(Locale.ROOT);
            resource = "productItemTech" + name;
            section = "tech" + name;
            keys = Set.of(fields);
        }

        /** 每个可审核组有独立审核和撤审操作。 */
        boolean reviewable() {
            return this == CUSTOMER || this == PAPER || this == PACK || this == FEE || this == GRADE || this == FILL || this == BOX;
        }

        static Group of(String group) {
            for (var value : values()) if (value.code.equals(group)) return value;
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "款号技术资料分组无效");
        }
    }

    /** 方案、用料行、颜色及尺码共同标识配色方案的一格。 */
    record Cell(String scheme, Long material, String color, String size) {}

    private static final List<String> KEYS = Arrays.stream(Group.values()).flatMap(g -> g.keys.stream()).distinct().toList();

    static void check(boolean condition, String message) {
        if (!condition) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    static void permit(boolean granted) {
        if (!granted) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }

    /** 保留未传及无权字段。显式清空与写值执行同一权限校验，不能借清空修改隐藏字段。 */
    static ProductItemTechLineEntity merge(Group group, ProductItemTechUpdateDTO.Row input,
            ProductItemTechLineEntity old, Predicate<String> editable) {
        check(input.getId() == null ? old == null : old != null && input.getId().equals(old.getId()),
                "技术资料行重复或不属于当前款号与分组");
        var clear = input.getClearFields() == null ? List.<String>of() : input.getClearFields();
        check(new HashSet<>(clear).size() == clear.size() && group.keys.containsAll(clear), "清空字段重复或不属于当前分组");
        var entity = new ProductItemTechLineEntity();
        if (old != null) BeanUtils.copyProperties(old, entity);
        var from = new BeanWrapperImpl(input);
        var target = new BeanWrapperImpl(entity);
        for (String key : KEYS) {
            Object value = from.getPropertyValue(key);
            if (value == null && !clear.contains(key)) continue;
            check(group.keys.contains(key), "提交了不属于当前分组的字段");
            check(value == null || !clear.contains(key), "同一字段不能同时填写和清空");
            permit(editable.test(key));
            if (value instanceof String text) {
                value = StringUtils.stripToNull(text);
                check(value != null, "不能提交空白文本，请使用清空字段");
            }
            target.setPropertyValue(key, value);
        }
        if (group == Group.CONSUMPTION) {
            check(entity.getMaterialLineId() != null, "请选择已保存的款号用料");
            check(entity.getStyleColor() != null || entity.getStyleSize() != null, "请至少指定款色或款码");
        } else {
            check(entity.getName() != null, "请填写名称");
            if (group == Group.FEE) check(entity.getPrice() != null, "请填写费用金额");
        }
        if (group == Group.BOX) {
            check(entity.getSchemeName() != null, "请填写包装模板名称");
            check(entity.getPieces() != null, "请填写每箱件数");
            check(entity.getBoxLength() != null && entity.getBoxWidth() != null && entity.getBoxHeight() != null,
                    "请完整填写箱长、箱宽和箱高");
        }
        // 同款中的新增分组使用同一行补丁模型，合并旧值后才检查必填与单位。
        if (group == Group.STANDARD) {
            check(entity.getSchemeName() != null && entity.getStyleColor() != null, "请选择标准包装分类和本款颜色");
            // 跨组成重挂会转移已记录的配发数、价格和动态列，须移除后重新建立。
            check(old == null || Objects.equals(old.getPackPartId(), entity.getPackPartId()), "已保存的包装不能更换子款，请移除后重新添加");
        } else if (group == Group.CUSTOMS) {
            check(entity.getCountry() != null && entity.getCode() != null && entity.getCustomsUnit() != null,
                    "请填写报关国家地区、税号和报关单位");
        } else if (group == Group.PAPER) {
            check(entity.getCode() != null && entity.getSchemeName() != null, "请填写纸样分类和编号");
        } else if (group == Group.PATTERN) {
            check(entity.getCode() != null, "请填写图样编号");
        }
        // 客户尺寸不是推码数值，空档与客户给出的零、范围、分数等文本必须区分。
        if (group == Group.CUSTOMER) {
            // 人员身份及部位共同标识客户提供的一个尺寸。
            check(entity.getPersonName() != null && entity.getInternalCutNo() != null, "客户尺寸须填写姓名和内部裁剪号");
            check(entity.getSizeText() != null, "请填写客户尺寸原文");
        }
        validateMeasurement(group, old, entity, editable);
        return entity;
    }

    /**
     * 校验客户尺寸整组。按本款已保存部位复核来源 -> 核对人员资料 -> 拒绝同一人同一部位重复。
     * @param rows 合并后的全组记录，空组允许清空
     * @param positions 本款尺寸表仍存在的部位名称
     */
    static void checkCustomerRows(List<ProductItemTechLineEntity> rows, Set<String> positions) {
        // 旧系统按内部裁剪号区分同名人员，多个部位共享同一份人员信息。
        var people = new HashMap<String, List<String>>();
        // 各人的已录部位，使用独立键避免分隔符冲突。
        var cells = new HashMap<String, Set<String>>();
        for (var row : rows) {
            // 仅允许本款当前已保存的部位，不能用其他款号的尺码表。
            check(positions.contains(row.getName()), "客户尺寸引用了本款尺寸表中不存在的部位，请刷新后重新选择");
            // 可选列保留空值，备注和尺寸按部位填写。
            var person = Arrays.asList(row.getPersonName(), row.getPersonCode(), row.getDepartmentName(), row.getMatchNo(),
                    row.getDeptNo(), row.getCutNo(), row.getSex(), row.getDeploy());
            // 旧系统的单人多部位不可因拆行录入而产生两份冲突的身份。
            check(people.computeIfAbsent(row.getInternalCutNo(), ignored -> person).equals(person),
                    "同一内部裁剪号的人员信息不一致，请核对姓名、工号、部门、编号、性别及配置");
            // 同一客户的尺寸必须归属不同部位。
            check(cells.computeIfAbsent(row.getInternalCutNo(), ignored -> new HashSet<>()).add(row.getName()),
                    "同一内部裁剪号与部位只能填写一次客户尺寸");
        }
    }

    /** 旧尺寸没有可信单位，不能推定。变更单位也不得重新解释自己无法修改的数字。 */
    private static void validateMeasurement(Group group, ProductItemTechLineEntity old,
            ProductItemTechLineEntity row, Predicate<String> editable) {
        if (group == Group.GRADE || group == Group.FILL) check(row.getStyleSize() != null, "请选择款码");
        if (group == Group.FILL) {
            check(row.getFillArea() != null && row.getFillRate() != null
                    && row.getFillArea().signum() >= 0 && row.getFillRate().signum() >= 0, "请填写非负的面积和充绒系数");
        }
        if (group != Group.GRADE && group != Group.FITTING) return;
        if (group == Group.FITTING) check(row.getPersonName() != null, "请填写量体姓名");
        check("cm".equals(row.getMeasureUnit()) || "in".equals(row.getMeasureUnit()), "请选择厘米或英寸");
        check(row.getMeasureValue() != null && row.getMeasureValue().signum() > 0, "实测尺寸必须大于零");
        if (old != null && !Objects.equals(old.getMeasureUnit(), row.getMeasureUnit())) {
            var before = new BeanWrapperImpl(old);
            var after = new BeanWrapperImpl(row);
            for (String key : group.keys) {
                if (!(before.getPropertyValue(key) instanceof BigDecimal number)) continue;
                permit(editable.test(key));
                var next = (BigDecimal) after.getPropertyValue(key);
                check(number.signum() == 0 || next == null || number.compareTo(next) != 0,
                        "更换单位须同时换算已有尺寸、公差和档差，不能保留原数值");
            }
        }
    }

    /** 按模板和箱型建立尺码集合 -> 拒绝重复格 -> 阻止全码与指定码混填造成双份装箱量。 */
    static void checkBoxes(List<ProductItemTechLineEntity> rows) {
        // 复合键用两个独立的文本值，名称中的分隔符不应改变唯一性。
        var variants = new HashMap<List<String>, Set<String>>();
        for (var row : rows) {
            // null 是通用箱规的业务值，仅能单独存在。
            var sizes = variants.computeIfAbsent(List.of(row.getSchemeName(), row.getName()), ignored -> new HashSet<>());
            check(sizes.add(row.getStyleSize()), "同一模板和箱型下不能重复填写同一码");
            check(sizes.size() == 1 || !sizes.contains(null), "同一模板和箱型不能同时使用全码与指定尺码");
        }
    }

    /**
     * 检查当前款号内的业务键。按组取得自然键 -> 加入本组集合 -> 重复时报错，未涉及的组保持原规则。
     * @param group 已识别分组
     * @param rows 本次合并后的全部行
     */
    static void checkTechnicalKeys(Group group, List<ProductItemTechLineEntity> rows) {
        // 洗涤图示有顺序且允许同唛多行，只对具有唯一业务身份的分组去重。
        if (group != Group.STANDARD && group != Group.CUSTOMS && group != Group.PAPER && group != Group.PATTERN) return;
        // 主包装按分类和款色唯一，每个主包装下同一子款最多出现一次。
        var seen = new HashSet<List<?>>();
        for (var row : rows) {
            // 不拼接字符串，避免名称里含分隔符时误判冲突。
            var key = switch (group) {
                case STANDARD -> Arrays.asList(row.getSchemeName(), row.getStyleColor(), row.getPackPartId());
                case CUSTOMS -> Arrays.asList(row.getCountry(), row.getCode(), row.getStyleColor());
                default -> List.of(row.getCode());
            };
            // 不在错误中回显隐藏字段。
            check(seen.add(key), "本组存在重复的分类款色、报关组合或图档编号");
        }
        // 在全组建立索引后复核子行，允许先录子行再补主行，但不允许删主留子。
        if (group == Group.STANDARD) {
            for (var row : rows) {
                // 空组成键只能对应主行，子行不能重复嵌套。
                check(row.getPackPartId() == null || seen.contains(Arrays.asList(row.getSchemeName(), row.getStyleColor(), null)),
                        "子包装须保留相同包装分类和款色的主包装");
            }
        }
    }

    /** 比较业务值与排序，数字末尾零不构成实际变更。 */
    static boolean changed(Group group, ProductItemTechLineEntity old, ProductItemTechLineEntity next) {
        if (old == null || !Objects.equals(old.getSortOrder(), next.getSortOrder())) return true;
        var before = new BeanWrapperImpl(old);
        var after = new BeanWrapperImpl(next);
        for (var key : group.keys) {
            var a = before.getPropertyValue(key);
            var b = after.getPropertyValue(key);
            if (a instanceof BigDecimal first && b instanceof BigDecimal second && first.compareTo(second) == 0) continue;
            if (!Objects.equals(a,b)) return true;
        }
        return false;
    }

    /** 审核配色用料与副本的关联，不得拿当前档案替换历史快照。 */
    static void checkSnapshot(ProductItemTechLineEntity row, ProductMaterialVO.Snapshot snapshot) {
        check(snapshot != null, "配色分码引用的款号用料不存在，请先调整对应关系");
        check(row.getColorNumber() == null || snapshot.getColors() != null && snapshot.getColors().contains(row.getColorNumber()),
                "配色分码引用的物料色号无效，请先调整配色分码");
        check(row.getSpecName() == null || snapshot.getSpecs() != null
                        && snapshot.getSpecs().stream().anyMatch(spec -> row.getSpecName().equals(spec.getName())),
                "配色分码引用的物料规格无效，请先调整配色分码");
    }

    /** 款号修改和分组修改均核对与现有款色、款码的关系。 */
    static void checkVariant(ProductItemTechLineEntity row, Collection<String> colors, Collection<String> sizes) {
        check(row.getStyleColor() == null || colors.contains(row.getStyleColor()), "配色分码引用的款色无效，请先调整配色分码");
        check(row.getStyleSize() == null || sizes.contains(row.getStyleSize()), "配色分码引用的款码无效，请先调整配色分码");
    }
}
