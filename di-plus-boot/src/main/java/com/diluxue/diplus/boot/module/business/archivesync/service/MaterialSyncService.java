package com.diluxue.diplus.boot.module.business.archivesync.service;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSpecDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSpecEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.fasterxml.jackson.databind.JsonNode;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService.check;
import static com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService.rejected;

/**
 * 将同一物料及其规格、颜色交给现有物料服务。仅由档案接收事务调用，面辅料各用自己的操作与字段权限。
 * @author lzl
 */
@Service
@RequiredArgsConstructor
public class MaterialSyncService {
    private static final String ITEM = "material_item";
    private static final String SPEC = "material_item_spec";
    private static final String COLOR = "material_item_color";
    private static final String TYPE = "accessory_flag";
    private static final String OWNER = "item_id";
    private static final Set<String> COLUMNS = Set.of("code", "name", "composition", "gram_weight",
            "fabric_width", "shrink_warp", "shrink_weft", "loss_rate", "supplier_name", "supplier_code",
            "cost_price", "purchase_price", "net_price", "min_order", "lead_days", "safety_stock", "remark",
            "disabled_flag");
    private static final Map<String, String> REFERENCES = Map.of(
            "category_id", "material_category", "purchase_unit_id", "product_unit", "process_unit_id", "product_unit",
            "supplier_id", "partner_archive", "voucher_subject_id", "finance_subject",
            "bind_item_id", "product_item", "clothing_category_id", "product_category");
    private static final Set<String> SPEC_COLUMNS = Set.of("name", "code", "remark", "sort_order",
            "default_spec", "spec_price", "spec_weight", "spec_length", "spec_width", "spec_height",
            "spec_diameter", "spec_thickness", "inner_diameter", "hole_diameter", "webbing_hole", "spec_name_ja");

    private final MaterialItemService items;
    private final MaterialItemSpecDao specs;
    private final ArchiveSyncDao sync;
    private final SnowflakeIdGenerator ids;
    private final FieldAccess fields;
    private final Validator validator;
    private final DataScopeResolver resolver;

    /** 只处理物料与规格；任何单据变化都不属于这里。 */
    static boolean supports(String kind) {
        return ITEM.equals(kind) || SPEC.equals(kind) || COLOR.equals(kind);
    }

    /**
     * 执行流程：按物料归组 -> 核对面辅料权限 -> 在原业务范围内完成整组保存。
     * @param changes 一笔事务的全部变化
     * @param start 待接收的第一行
     * @return 下一组的起始下标
     */
    int apply(List<Change> changes, int start) {
        Change first = changes.get(start);
        boolean main = ITEM.equals(first.getKind());
        String source = main ? first.getSourceKey() : owner(first);
        check(key(source), source, "物料来源键无效");
        int end = start + 1;
        while (end < changes.size() && (SPEC.equals(changes.get(end).getKind()) || COLOR.equals(changes.get(end).getKind()))
                && source.equals(owner(changes.get(end)))) {
            end++;
        }
        var rows = changes.subList(main ? start + 1 : start, end);
        String type = type(first);
        var archive = MaterialArchive.of("1".equals(type));
        var rights = RequestUtil.getUserPermission();
        check(rights != null && rights.getPermissionList() != null
                && rights.getPermissionList().contains(archive.permission + "query"), source, "物料查询未授权");
        for (Change row : rows) {
            check(type.equals(type(row)), row.getSourceKey(), "物料明细与主档类型不一致");
        }
        // 与订单快速建档共用已校验的类型上下文，结束或抛错均恢复原值。
        archive.withImportTarget(() -> {
            save(source, main ? first : null, rows, archive);
            return null;
        });
        return end;
    }

    /** 主键只能取来源的正整数，不能让目标主键绕过对照。 */
    private static boolean key(String value) {
        return value != null && value.matches("[1-9][0-9]{0,18}");
    }

    /** 获取指定行的必填身份列，未传、空值或数字类型均拒绝。 */
    private String identity(Change change, String name) {
        var before = change.getBefore();
        var after = change.getAfter();
        var image = "DELETE".equals(change.getOperation()) ? before : after;
        JsonNode value = image == null ? null : image.get(name);
        check(value != null && value.isTextual() && (!"UPDATE".equals(change.getOperation())
                || before != null && value.equals(before.get(name))), change.getSourceKey(), "物料归属缺失或变化：" + name);
        return value.textValue();
    }

    /** 明细只能归到同一来源物料。 */
    private String owner(Change row) {
        String source = identity(row, OWNER);
        check(key(source) && key(row.getSourceKey()), row.getSourceKey(), "物料或明细来源键无效");
        return source;
    }

    /** 分类决定档案类型，物料服务另按本地分类和已锁定主档校验。 */
    private String type(Change change) {
        String type = identity(change, TYPE);
        check(type.equals("0") || type.equals("1"), change.getSourceKey(), "物料类型必须为面料或辅料");
        boolean before = change.getBefore() != null && !change.getBefore().isEmpty();
        boolean after = change.getAfter() != null && !change.getAfter().isEmpty();
        check(switch (change.getOperation()) {
            case "INSERT" -> !before && after;
            case "DELETE" -> before && !after;
            case "UPDATE" -> before && after && change.getBefore().keySet().equals(change.getAfter().keySet());
            default -> false;
        }, change.getSourceKey(), "物料操作或前后值不匹配");
        return type;
    }

    /**
     * 执行流程：核对授权和归属 -> 比较原值 -> 调用原新增、修改或启停服务 -> 逐列核对结果。
     * @param source 衣智物料键
     * @param main 主档变化，仅明细变更时为空
     * @param rows 同一物料的规格与颜色变化
     * @param archive 面料或辅料
     */
    private void save(String source, Change main, List<Change> rows, MaterialArchive archive) {
        boolean create = main != null && "INSERT".equals(main.getOperation());
        boolean delete = main != null && "DELETE".equals(main.getOperation());
        String route = "/openapi/material/" + (archive.accessory() ? "accessory" : "item");
        if (delete) {
            RequestUtil.requireOpenRoute("DELETE " + route);
            check(rows.isEmpty() && main.getBefore().containsKey("code"), source, "物料删除须提供原编码并单独核对明细");
        }
        Map<String, Object> expected = main == null || delete ? new HashMap<>() : values(main, main.getAfter(), create);
        Map<String, Object> input = new HashMap<>(expected);
        if (!create) input.remove("code");
        if (expected.containsKey("disabledFlag")) {
            RequestUtil.requireOpenRoute("PUT " + route + "/disabled");
            check(input.remove("disabledFlag") != null, source, "物料启停状态不能为空");
        }
        if (create || !input.isEmpty() || !rows.isEmpty()) {
            RequestUtil.requireOpenRoute((create ? "POST " : "PUT ") + route);
        }
        String mapped = sync.findLocalKey(ITEM, source);
        check(create == (mapped == null), source, create ? "物料已存在对照" : "缺少物料来源对照");
        Long id = create ? null : Long.valueOf(mapped);
        MaterialItemEntity row = create ? null : items.lockSource(id);
        if (!create && main != null) {
            same(row, values(main, main.getBefore(), false), source);
            if (delete) {
                var request = new MaterialItemUpdateDTO();
                request.setId(id);
                request.setVersion(row.getVersion());
                items.delete(request);
                return;
            }
            check(!expected.containsKey("code") || Objects.equals(row.getCode(), expected.get("code")),
                    source, "当前物料不支持改码");
        }
        // 先按来源行合并，原物料服务统一校验规格唯一、条码、选商与单位换算。
        List<MaterialItemParts.Spec> pending = new ArrayList<>();
        var specRows = rows.stream().filter(c -> SPEC.equals(c.getKind())).toList();
        if (!specRows.isEmpty()) {
            fields.requireEdit(archive.resource, "specifications");
            input.put("specs", merge(id, specRows, pending));
        }
        var colorRows = rows.stream().filter(c -> COLOR.equals(c.getKind())).toList();
        Map<String, String> links = new java.util.LinkedHashMap<>();
        if (!colorRows.isEmpty()) {
            fields.requireEdit(archive.resource, "colors");
            input.put("colors", mergeColors(row, colorRows, links));
        }
        if (create) {
            check(input.get("code") instanceof String code && !code.isBlank() && code.strip().equals(code),
                    source, "物料编码缺失或含首尾空格");
            var request = new MaterialItemAddDTO();
            fill(request, input);
            check(validator.validate(request).isEmpty(), source, "物料缺少必填字段、长度或精度不符合要求");
            id = Long.valueOf(items.create(request));
            sync.insertLink(ids.nextLongId(), ITEM, source, id.toString());
        } else if (!input.isEmpty()) {
            var request = new MaterialItemUpdateDTO();
            fill(request, input);
            request.setId(id);
            request.setVersion(row.getVersion());
            items.update(request);
        } else {
            check(expected.containsKey("disabledFlag"), source, "没有可同步的物料变化");
        }
        var saved = items.lockSource(id);
        if (expected.get("disabledFlag") instanceof Boolean disabled && !disabled.equals(saved.getDisabledFlag())) {
            var request = new MaterialItemUpdateDTO.Status();
            request.setId(id);
            request.setVersion(saved.getVersion());
            request.setDisabledFlag(disabled);
            items.updateStatus(request);
            saved = items.lockSource(id);
        }
        same(saved, expected, source);
        if (!specRows.isEmpty()) verifySpecs(id, specRows, pending);
        if (!colorRows.isEmpty()) {
            check(Objects.equals(input.get("colors"), saved.getColors() == null ? List.of() : saved.getColors()),
                    source, "物料颜色保存结果与来源不一致");
            String owner = id + ":";
            links.forEach((key, target) -> sync.insertLink(ids.nextLongId(), COLOR, key, owner + target));
        }
    }

    /** 在已锁主档内核对原行。停用后保留对照，重新启用时恢复同一个本地行号。 */
    private List<MaterialItemParts.Color> mergeColors(MaterialItemEntity item, List<Change> rows, Map<String, String> links) {
        var result = new ArrayList<MaterialItemParts.Color>();
        if (item != null && item.getColors() != null) result.addAll(item.getColors());
        Map<String, String> sources = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (Change row : rows) {
            String key = row.getSourceKey();
            check(seen.add(key), key, "同笔颜色来源行重复");
            String binding = sync.findLocalKey(COLOR, key);
            String owner = item == null ? null : item.getId() + ":";
            check(binding == null || owner != null && binding.startsWith(owner) && key(binding.substring(owner.length())),
                    key, "物料颜色对照不属于此物料");
            String mapped = binding == null ? null : binding.substring(owner.length());
            var old = result.stream().filter(c -> c.getId().equals(mapped)).findFirst().orElse(null);
            boolean insert = "INSERT".equals(row.getOperation());
            if (insert) {
                check(old == null, key, "物料颜色对照重复");
            } else {
                check(old != null, key, "物料颜色对照缺失或不属于此物料");
                check(old.equals(color(row.getBefore(), mapped, key)), key, "物料颜色原值或序号已变化");
                result.remove(old);
            }
            if ("DELETE".equals(row.getOperation())) continue;
            String id = mapped == null ? ids.nextLongId().toString() : mapped;
            if (mapped == null) links.put(key, id);
            sources.put(id, key);
            result.add(color(row.getAfter(), id, key));
        }
        // 仅序号相同时需反查原行键；没有来源的本地颜色保持相对顺序。
        result.sort(Comparator.comparing(MaterialItemParts.Color::getSortOrder).thenComparing(c -> {
            String key = sources.computeIfAbsent(c.getId(), id -> Objects.toString(
                    sync.findSourceKey(COLOR, item.getId() + ":" + id), "0"));
            return new java.math.BigInteger(key);
        }));
        return result;
    }

    /** 读取完整的颜色明细，不允许汇总列或不完整的原值替代。 */
    private MaterialItemParts.Color color(Map<String, JsonNode> image, String id, String key) {
        check(image.keySet().equals(Set.of(OWNER, TYPE, "code", "name", "sort_order"))
                        && image.values().stream().allMatch(v -> v != null && v.isTextual()),
                key, "物料颜色须提供完整的字符串明细");
        var value = new MaterialItemParts.Color();
        value.setId(id);
        value.setFromSource(true);
        value.setCode(image.get("code").textValue());
        value.setName(image.get("name").textValue());
        try {
            value.setSortOrder(Integer.valueOf(image.get("sort_order").textValue()));
        } catch (NumberFormatException malformed) {
            throw rejected(null, key, "物料颜色序号无效");
        }
        check(value.getSortOrder() >= 0, key, "物料颜色序号不能为负数");
        return value;
    }

    /** 有意区分缺省字段与显式清空，沿用原字段合并逻辑。 */
    private static void fill(Object input, Map<String, Object> values) {
        new BeanWrapperImpl(input).setPropertyValues(values);
        RequestUtil.recordSubmittedProperties(input, values.keySet());
    }

    /**
     * 执行流程：锁定主档后读取原规格 -> 核对行键和原值 -> 保留未提交行、合并变化并按原始序号排列。
     * @param id 本地物料键，新建时为空
     * @param rows 来源规格
     * @param pending 每条来源变化对应的目标规格，删除时记空值
     * @return 原业务服务所需的完整规格集合
     */
    private List<MaterialItemParts.Spec> merge(Long id, List<Change> rows, List<MaterialItemParts.Spec> pending) {
        List<MaterialItemParts.Spec> result = new ArrayList<>();
        Map<Long, MaterialItemParts.Spec> original = new HashMap<>();
        Set<String> seen = new HashSet<>();
        if (id != null) {
            for (var existing : readSpecs(id)) {
                var spec = new MaterialItemParts.Spec();
                BeanUtils.copyProperties(existing, spec);
                original.put(spec.getId(), spec);
                result.add(spec);
            }
        }
        for (var row : rows) {
            String key = row.getSourceKey();
            check(seen.add(key), key, "同笔规格来源行重复");
            String mapped = sync.findLocalKey(SPEC, key);
            boolean create = "INSERT".equals(row.getOperation());
            check(create == (mapped == null), key, "规格对照缺失或重复");
            MaterialItemParts.Spec target;
            if (create) {
                target = new MaterialItemParts.Spec();
                result.add(target);
            } else {
                target = original.get(Long.valueOf(mapped));
                check(target != null, key, "规格不属于当前物料");
                same(target, values(row, row.getBefore(), false), key);
            }
            if ("DELETE".equals(row.getOperation())) {
                check(row.getBefore().containsKey("name"), key, "规格删除缺少原名称");
                result.remove(target);
                pending.add(null);
            } else {
                var changed = values(row, row.getAfter(), create);
                check(!changed.isEmpty(), key, "没有可同步的规格变化");
                new BeanWrapperImpl(target).setPropertyValues(changed);
                check(target.getSortOrder() != null && target.getSortOrder() >= 0 && target.getName() != null
                        && !target.getName().isBlank(), key, "规格缺少原序号或名称");
                if (create) {
                    // 普通编辑兼容按名称找旧行；同步严禁用同名旧规格冒充新增。
                    check(original.values().stream().noneMatch(old -> target.getName().strip().equals(old.getName())),
                            key, "新增规格已存在同名本地行");
                }
                pending.add(target);
            }
        }
        result.sort(Comparator.comparing(MaterialItemParts.Spec::getSortOrder));
        return result;
    }

    /** 只有已锁定并通过类型及范围校验的物料才允许读取明细。 */
    private List<MaterialItemSpecEntity> readSpecs(Long id) {
        return specs.selectList(Wrappers.lambdaQuery(MaterialItemSpecEntity.class)
                .eq(MaterialItemSpecEntity::getItemId, id)
                .orderByAsc(MaterialItemSpecEntity::getSortOrder)
                .orderByAsc(MaterialItemSpecEntity::getId));
    }

    /** 核对更新与删除仍指向原始行，新增以原服务实际分配的主键登记来源。 */
    private void verifySpecs(Long id, List<Change> rows, List<MaterialItemParts.Spec> pending) {
        var saved = readSpecs(id);
        for (int i = 0; i < rows.size(); i++) {
            var change = rows.get(i);
            String key = change.getSourceKey();
            var target = pending.get(i);
            String mapped = sync.findLocalKey(SPEC, key);
            if (target == null) {
                check(saved.stream().noneMatch(row -> row.getId().toString().equals(mapped)), key, "规格删除未生效");
                continue;
            }
            var actual = saved.stream().filter(row -> row.getId().equals(target.getId())).findFirst().orElse(null);
            check(actual != null && (mapped == null || mapped.equals(actual.getId().toString())), key, "规格原行未保存");
            same(actual, values(change, change.getAfter(), mapped == null), key);
            if (mapped == null) {
                sync.insertLink(ids.nextLongId(), SPEC, key, actual.getId().toString());
            }
        }
    }

    /**
     * 执行流程：限制列名 -> 检查字段权限 -> 保持原始精度，关联字段只采用已确认对照。
     * @param change 来源行
     * @param image 前值或后值
     * @param create 新建时区分单独授权的关联资料
     * @return 已转换为业务属性名的提交值
     */
    private Map<String, Object> values(Change change, Map<String, JsonNode> image, boolean create) {
        String source = change.getSourceKey();
        boolean spec = SPEC.equals(change.getKind());
        String resource = MaterialArchive.current().resource;
        var schema = new BeanWrapperImpl(spec ? MaterialItemSpecEntity.class : MaterialItemEntity.class);
        Map<String, Object> result = new HashMap<>();
        image.forEach((column, node) -> {
            if (TYPE.equals(column) || spec && OWNER.equals(column)) return;
            check(spec ? SPEC_COLUMNS.contains(column) : COLUMNS.contains(column) || REFERENCES.containsKey(column),
                    source, "物料或规格包含未支持的字段");
            String property = StringUtils.underlineToCamel(column);
            if (spec) {
                // 名称、编码、备注与排序沿用规格组授权，其余规格字段各自授权。
                if (!Set.of("name", "code", "remark", "sort_order").contains(column)) {
                    fields.requireEdit(resource, property);
                }
            } else {
                boolean dedicated = create && Set.of("voucher_subject_id", "bind_item_id", "clothing_category_id").contains(column);
                fields.requireEdit(dedicated ? resource + "Create" : resource, "supplier_id".equals(column) ? "supplierName" : property);
            }
            if (node == null || node.isNull()) {
                result.put(property, null);
                return;
            }
            check(node.isTextual(), source, "物料列值必须为字符串或 null");
            String value = node.textValue();
            Class<?> type = schema.getPropertyType(property);
            try {
                if (!spec && REFERENCES.containsKey(column)) {
                    check(key(value), source, "物料关联键格式无效：" + column);
                    if ("bind_item_id".equals(column)) {
                        // 前值与后值同样复核，仅接收具备原来源字段权限的独立款号和套装。
                        check(StpAdminUtil.hasPermission("product:item:query") && fields.canView("productItem", "code")
                                && fields.canView("productItem", "name") && fields.canView("productItem", "disabledFlag"),
                                source, "物料关联款号不存在或无权访问");
                        Long itemId = sync.findProductKey(value, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
                        check(itemId != null && itemId > 0, source, "物料关联款号不存在或无权访问");
                        result.put(property, itemId);
                    } else {
                        String local = sync.findLocalKey(REFERENCES.get(column), value);
                        check(local != null, source, "缺少物料关联对照：" + column);
                        result.put(property, Long.valueOf(local));
                    }
                } else if (type == BigDecimal.class) {
                    result.put(property, new BigDecimal(value));
                } else if (type == Integer.class) {
                    result.put(property, Integer.valueOf(value));
                } else if (type == Boolean.class) {
                    check("0".equals(value) || "1".equals(value), source, "物料标记应为 0 或 1：" + column);
                    result.put(property, "1".equals(value));
                } else {
                    result.put(property, value);
                }
            } catch (NumberFormatException invalid) {
                throw rejected(null, source, "物料数值格式错误：" + column);
            }
        });
        return result;
    }

    /** 核对原值和真实落库值，拒绝原值冲突、隐式截断和小数精度损失。 */
    private void same(Object row, Map<String, Object> expected, String key) {
        var wrapper = new BeanWrapperImpl(row);
        expected.forEach((property, value) -> {
            Object actual = wrapper.getPropertyValue(property);
            check(actual instanceof BigDecimal left && value instanceof BigDecimal right
                    ? left.compareTo(right) == 0 : Objects.equals(actual, value), key, "物料字段不一致：" + property);
        });
    }
}
