package com.diluxue.diplus.boot.module.business.archivesync.service;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.archivesync.dao.ArchiveSyncDao;
import com.diluxue.diplus.boot.module.business.archivesync.domain.dto.ArchiveSyncAddDTO.Change;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemFlowEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternService;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternDTO;
import com.diluxue.diplus.boot.module.business.product.brand.service.ProductBrandService;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.style.service.ProductStyleService;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.color.service.ProductColorService;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.colorcategory.service.ProductColorCategoryService;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.sizegroup.service.ProductSizeGroupService;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.size.service.ProductSizeService;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.service.ProductSizeTranslateService;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.standard.service.ProductStandardService;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.suitpart.service.ProductSuitPartService;
import com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftCategoryService;
import com.diluxue.diplus.boot.module.business.product.craft.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.craft.service.ProductCraftService;
import com.diluxue.diplus.boot.module.business.product.sizepart.service.ProductSizePartCategoryService;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

import static com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService.check;
import static com.diluxue.diplus.boot.module.business.archivesync.service.ArchiveSyncService.rejected;

/**
 * 衣智产品档案接收。沿用产品服务的归属、字段、审核及乐观锁校验，
 * 所有写入和编号对照随档案回执一起提交。
 * @author lzl
 */
@Service
@RequiredArgsConstructor
public class ProductSyncService {
    private static final String ITEM = "product_item";
    private static final String SKU = "product_sku";
    private static final String COLOR = "product_item_color";
    private static final String SIZE = "product_item_size";
    private static final String BRAND = "product_item_brand";
    private static final String PART = "product_set_part";
    private static final String BANK = "product_pattern";
    private static final Set<String> PRICES = Set.of("tag_price", "out_price", "cost_price");
    private static final Set<String> STATES = Set.of("approved_flag", "design_flag", "disabled_flag",
            "images_approved_flag", "attachments_approved_flag", "parts_approved_flag");
    private static final Set<String> ITEM_COLUMNS = Set.of(("code name name_en name_tw name_vi name_ja set_flag "
            + "split_brand_flag category_id style_id design_no designer unit_id product_year season_id wave_id "
            + "gender_id theme sample_stage_id size_group_id production_type technologist_id marker_maker_id "
            + "pattern_maker_id draftsman_id production_minutes fabric_series_id composition_1 composition_2 "
            + "composition_3 washing execution_standard safety_category description reference_url remark "
            + "tag_price out_price cost_price series_id processing_price").split(" "));
    private final ArchiveSyncDao sync;
    private final ProductItemService items;
    private final ProductItemDao dao;
    private final ProductSkuService skus;
    private final ProductPatternService patterns;
    private final DataScopeResolver resolver;
    private final SnowflakeIdGenerator ids;
    private final FieldAccess fields;
    private final Validator validator;
    private final ProductBrandService brand;
    private final ProductStyleService style;
    private final ProductColorService color;
    private final ProductColorCategoryService colorCategory;
    private final ProductSizeGroupService sizeGroup;
    private final ProductSizeService size;
    private final ProductSizeTranslateService sizeTranslate;
    private final ProductStandardService standard;
    private final ProductSuitPartService suitPart;
    private final ProductCraftCategoryService craftCategory;
    private final ProductCraftService craft;
    private final ProductSizePartCategoryService sizePartCategory;
    private final ProductSizePartService sizeParts;
    private final ProductItemTechService tech;
    private final ProductMaterialService materials;
    private final MaterialItemDao sources;

    private static final Set<String> TECH_ROWS = Set.of("ba_item_part_size", "ba_item_part_size_list",
            "ba_item_part_size_skip_list", "ba_item_part_size_original_list", "ba_item_part_size_wash_list",
            "ba_item_part_size_customer_list", "ba_item_box", "ba_item_box_list", "ba_item_part_fill",
            "ba_item_part_fill_list", "ba_item_customer_size", "ba_item_customer_size_list", "ba_item_pack",
            "ba_item_other_cost", "ba_item_mate_color", "ba_item_mate_size", "ba_item_customs",
            "ba_item_std_pack", "ba_item_wash_mark", "ba_item_wash_mark_list", "ba_item_size_unit");
    private static final Set<String> SUIT_ROWS = Set.of("ba_item_suit_color", "ba_item_suit_size");

    /** 只接收来源键和明确的列；未给出前值的更新不能绕过冲突检测。 */
    int apply(List<Change> changes, int start, List<Change> pendingStates, boolean snapshot) {
        Change row = changes.get(start);
        validate(row);
        if (SUIT_ROWS.contains(row.getKind())) {
            String source = owner(row);
            grant(row, "item:query", "GET /openapi/product/item/{id}");
            grant(row, "item:mapping", "PUT /openapi/product/item/sku/mapping");
            Long id = reference(row, ITEM, source);
            lock(row, id);
            var forms = new ArrayList<Change>();
            int end = start;
            while (end < changes.size() && SUIT_ROWS.contains(changes.get(end).getKind())) {
                var original = changes.get(end);
                validate(original);
                if (!source.equals(owner(original))) break;
                var form = new Change();
                form.setKind(original.getKind());
                form.setOperation(snapshot && "INSERT".equals(original.getOperation()) ? "SNAPSHOT" : original.getOperation());
                form.setSourceKey(original.getSourceKey());
                form.setBefore(suitValues(original, original.getBefore()));
                form.setAfter(suitValues(original, original.getAfter()));
                forms.add(form);
                end++;
            }
            items.syncSetMappings(id, forms);
            return end;
        }
        if (TECH_ROWS.contains(row.getKind())) {
            String source = owner(row);
            int end = start + 1;
            while (end < changes.size() && TECH_ROWS.contains(changes.get(end).getKind())) {
                validate(changes.get(end));
                if (!source.equals(owner(changes.get(end)))) break;
                end++;
            }
            grant(row, "item:query", "GET /openapi/product/item/{id}");
            grant(row, "item:techQuery", "GET /openapi/product/item/{itemId}/tech/{group}");
            grant(row, "item:update", "PUT /openapi/product/item");
            grant(row, "item:techSave", "PUT /openapi/product/item/{itemId}/tech/{group}");
            Long id = reference(row, ITEM, source);
            lock(row, id);
            tech.syncArchiveRows(id, changes.subList(start, end), snapshot);
            return end;
        }
        switch (row.getKind()) {
            case ITEM -> {
                // 同笔再次修改同一主档时先完成前一条，保持原值比较的时序。
                for (var iterator = pendingStates.iterator(); iterator.hasNext();) {
                    Change pending = iterator.next();
                    if (row.getSourceKey().equals(pending.getSourceKey())) {
                        finishItem(pending);
                        iterator.remove();
                        break;
                    }
                }
                item(row, pendingStates, snapshot);
            }
            case SKU -> sku(row, snapshot);
            case BANK -> bank(row, snapshot);
            case "ba_item_craft" -> craftLine(row, snapshot);
            case "product_item_tech_version" -> {
                grant(row, "item:query", "GET /openapi/product/item/{id}");
                grant(row, "item:techQuery", "GET /openapi/product/item/{itemId}/tech/{group}");
                Long itemId = reference(row, ITEM, owner(row));
                lock(row, itemId);
                tech.syncArchiveReview(itemId, row, snapshot);
            }
            case "product_item_material" -> material(row, snapshot);
            case "product_size_part", "product_size_part_value", "ba_size_part_skip_list" -> dimension(row, snapshot);
            case COLOR, SIZE, BRAND, PART -> {
                String owner = owner(row);
                if (brandCodeChange(row)) {
                    updateBrandCode(row, reference(row, ITEM, owner));
                    return start + 1;
                }
                int end = start + 1;
                while (end < changes.size() && row.getKind().equals(changes.get(end).getKind())) {
                    validate(changes.get(end));
                    if (!owner.equals(owner(changes.get(end))) || brandCodeChange(changes.get(end))) break;
                    end++;
                }
                details(owner, changes.subList(start, end), snapshot);
                return end;
            }
            default -> archive(row, snapshot);
        }
        return start + 1;
    }

    private Map<String, JsonNode> suitValues(Change row, Map<String, JsonNode> image) {
        if (image == null || image.isEmpty()) return Map.of();
        Set<String> allowed = "ba_item_suit_color".equals(row.getKind())
                ? Set.of("item_id", "suit_id", "item_color_id", "color_code", "color_name")
                : Set.of("item_id", "suit_id", "item_size_id", "size_code", "size_name");
        check(allowed.containsAll(image.keySet()), row.getSourceKey(), "套装规格关联存在未登记列");
        var result = new LinkedHashMap<>(image);
        var refs = Map.of("item_id", ITEM, "suit_id", PART, "item_color_id", COLOR, "item_size_id", SIZE);
        refs.forEach((column, kind) -> {
            if (image.containsKey(column)) {
                Long id = reference(row, kind, text(row, image.get(column)));
                result.put(column, com.fasterxml.jackson.databind.node.TextNode.valueOf(id.toString()));
            }
        });
        return result;
    }

    private static void validate(Change row) {
        String key = row.getSourceKey();
        check(key.matches("[1-9][0-9]{0,18}"), key, "来源主键无效");
        if ("ba_item_size_unit".equals(row.getKind())) {
            check("UPDATE".equals(row.getOperation()) && key.equals(owner(row)), key, "尺寸单位必须为所属款号的变更");
        }
        var old = row.getBefore();
        var next = row.getAfter();
        boolean before = old != null && !old.isEmpty();
        boolean after = next != null && !next.isEmpty();
        check(switch (row.getOperation()) {
            case "INSERT" -> !before && after;
            case "UPDATE" -> before && after && old.keySet().equals(next.keySet());
            case "DELETE" -> before && !after;
            default -> false;
        }, key, "产品变更前后列不完整");
    }

    private static String text(Change row, JsonNode value) {
        if (value == null || value.isNull()) return null;
        check(value.isTextual(), row.getSourceKey(), "产品列必须为字符串或空值");
        return value.textValue();
    }

    private static boolean flag(Change row, String value) {
        check("1".equals(value) || "0".equals(value), row.getSourceKey(), "状态值必须为 0 或 1");
        return "1".equals(value);
    }

    private static void grant(Change row, String permission, String path) {
        var rights = RequestUtil.getUserPermission();
        check(rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains("product:" + permission),
                row.getSourceKey(), "产品档案操作未授权：" + permission);
        RequestUtil.requireOpenRoute(path);
    }

    /** 本方原建仅接受带来源的引用；不得把衣智原号直接当作本地编号。 */
    private Long reference(Change row, String kind, String source) {
        check(source != null, row.getSourceKey(), "缺少关联：" + kind);
        boolean local = source.startsWith("DIPLUS:");
        String key = local ? source.substring(7) : source;
        check(key.matches("[1-9][0-9]{0,18}"), row.getSourceKey(), "关联编号错误：" + kind);
        String id = local ? key : sync.findLocalKey(kind, key);
        check(id != null && (!local || sync.findSourceKey(kind, key) == null), row.getSourceKey(), "缺少关联或归属冲突：" + kind);
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException invalid) {
            throw rejected(null, row.getSourceKey(), "关联编号无效：" + kind);
        }
    }

    private Long target(Change row, boolean snapshot) {
        String key = row.getSourceKey();
        if ("INSERT".equals(row.getOperation())) {
            String mapped = sync.findLocalKey(row.getKind(), key);
            if (mapped == null) return null;
            check(snapshot, key, "来源已对应，不能重复建档");
            return Long.valueOf(mapped);
        }
        return reference(row, row.getKind(), key);
    }

    private void link(Change row, Long id) {
        sync.insertLink(ids.nextLongId(), row.getKind(), row.getSourceKey(), id.toString());
    }

    private static String relation(String column) {
        return switch (column) {
            case "category_id" -> "product_category";
            case "style_id" -> "product_style";
            case "size_group_id", "group_id" -> "product_size_group";
            case "unit_id", "season_id", "series_id", "wave_id", "gender_id", "sample_stage_id", "fabric_series_id" -> "dict_data";
            case "technologist_id", "marker_maker_id", "pattern_maker_id", "draftsman_id" -> "employee";
            case "color_id" -> "product_color";
            case "size_id", "base_size_id" -> "product_size";
            case "brand_id" -> "product_brand";
            case "item_color_id" -> COLOR;
            case "item_size_id" -> SIZE;
            case "item_brand_id" -> BRAND;
            case "child_item_id" -> ITEM;
            case "material_id" -> "material_item";
            case "image_file_id", "garment_file_id", "front_image_file_id", "back_image_file_id", "measure_image_file_id" -> "file";
            case "customer_id", "quote_customer_id" -> "customer_archive";
            case "approved_by", "confirmed_by", "barcode_approver_id" -> "user";
            case "factory_id" -> "partner_archive";
            default -> null;
        };
    }

    /** 先核对允许的业务列，禁止传版本、数据库主键、动态属性路径或本地操作人。 */
    private Map<String, Object> values(Change row, Map<String, JsonNode> image, Class<?> type, Set<String> columns) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (image == null) return result;
        var model = new BeanWrapperImpl(type);
        image.forEach((column, node) -> {
            check(columns.contains(column), row.getSourceKey(), "产品档案包含未映射列");
            String name = StringUtils.underlineToCamel(column);
            String value = text(row, node);
            Class<?> field = model.getPropertyType(name);
            String kind = relation(column);
            if ("category_id".equals(column) && !ITEM.equals(row.getKind())) kind = row.getKind() + "_category";
            if ("parent_id".equals(column)) kind = row.getKind();
            try {
                Object converted;
                if (value == null) converted = null;
                else if (kind != null) converted = reference(row, kind, value);
                else if (field == Boolean.class) converted = flag(row, value);
                else if (field == java.time.LocalDateTime.class) converted = java.time.LocalDateTime.parse(value.replace(' ', 'T'));
                else if (field == BigDecimal.class) converted = new BigDecimal(value);
                else if (field == Integer.class) converted = Integer.valueOf(value);
                else if (field == String.class) converted = value;
                else throw rejected(null, row.getSourceKey(), "未支持的产品字段类型");
                result.put(name, converted);
            } catch (NumberFormatException | java.time.format.DateTimeParseException invalid) {
                throw rejected(null, row.getSourceKey(), "产品数值格式错误");
            }
        });
        return result;
    }

    private static void same(Change row, Object record, Map<String, Object> expected) {
        var bean = new BeanWrapperImpl(record);
        expected.forEach((name, value) -> {
            Object actual = bean.getPropertyValue(name);
            check(actual instanceof BigDecimal number && value instanceof BigDecimal amount
                            ? number.compareTo(amount) == 0 : Objects.equals(actual, value),
                    row.getSourceKey(), "产品原值冲突或接收后值不一致：" + name);
        });
    }

    private <T> T bind(Change row, T input, Map<String, Object> data) {
        new BeanWrapperImpl(input).setPropertyValues(data);
        RequestUtil.recordSubmittedProperties(input, data.keySet());
        check(validator.validate(input).isEmpty(), row.getSourceKey(), "产品档案值不符合业务约束");
        return input;
    }

    private ProductItemEntity lock(Change row, Long id) {
        var found = dao.lockItems(List.of(id), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
        check(found.size() == 1, row.getSourceKey(), "款号不存在或超出授权范围");
        return found.getFirst();
    }

    private static Map<String, JsonNode> without(Map<String, JsonNode> image, Collection<String> excluded) {
        Map<String, JsonNode> result = new LinkedHashMap<>();
        if (image != null) result.putAll(image);
        result.keySet().removeAll(excluded);
        return result;
    }

    private static ProductItemActionDTO action(ProductItemEntity item) {
        var input = new ProductItemActionDTO();
        input.setId(item.getId());
        input.setVersion(item.getVersion());
        input.setOwnerSetId(item.getOwnerSetId());
        return input;
    }

    private void update(Change row, ProductItemEntity item, Map<String, Object> data) {
        grant(row, "item:update", "PUT /openapi/product/item");
        data.keySet().forEach(name -> fields.requireEdit("productItem", name));
        var input = new ProductItemUpdateDTO();
        input.setId(item.getId());
        input.setVersion(item.getVersion());
        input.setOwnerSetId(item.getOwnerSetId());
        items.updateFromArchive(bind(row, input, data));
    }

    private static final Set<String> CONTACTS = Set.of("customer_id", "customer_ids", "customer_item", "customer_item_name",
            "factory_id", "factory_item_code");
    private static final Set<String> NON_FORM = union(union(STATES, CONTACTS), Set.of("quote_customer_id"));

    /** 主档与状态分开调用原服务；失败时最外层回滚这一来源事务。 */
    private void item(Change row, List<Change> pendingStates, boolean snapshot) {
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        Long id = target(row, snapshot);
        if (id != null && "INSERT".equals(row.getOperation())) {
            var matched = lock(row, id);
            same(row, matched, values(row, without(row.getAfter(), CONTACTS), ProductItemEntity.class,
                    union(union(ITEM_COLUMNS, STATES), Set.of("quote_customer_id"))));
            if (!Collections.disjoint(row.getAfter().keySet(), CONTACTS)) contacts(row, matched, true);
            return;
        }
        var old = values(row, without(row.getBefore(), CONTACTS), ProductItemEntity.class,
                union(union(ITEM_COLUMNS, STATES), Set.of("quote_customer_id")));
        var next = values(row, without(row.getAfter(), NON_FORM), ProductItemEntity.class, ITEM_COLUMNS);
        ProductItemEntity current = id == null ? null : lock(row, id);
        if (current != null) same(row, current, old);
        if ("DELETE".equals(row.getOperation())) {
            grant(row, "item:delete", "DELETE /openapi/product/item");
            items.delete(action(current));
            return;
        }
        if (current != null && row.getAfter().containsKey("quote_customer_id") && current.getQuoteCustomerId() != null) {
            quote(row, current, current.getQuoteCustomerId(), false);
            current = lock(row, id);
        }
        if (current == null) {
            grant(row, "item:add", "POST /openapi/product/item");
            check(next.get("code") instanceof String code && !code.isBlank() && next.get("name") != null,
                    row.getSourceKey(), "新增款号缺编码或名称");
            next.keySet().forEach(name -> fields.requireEdit("productItem", name));
            var input = bind(row, new ProductItemAddDTO(), next);
            // 按来源阶段建档，避免同笔规格落库后再转款；已有款仍走独立转款授权。
            if (row.getAfter().containsKey("design_flag")) {
                input.setInitialDesignFlag(flag(row, text(row, row.getAfter().get("design_flag"))));
            }
            id = Long.valueOf(items.createFromArchive(input));
            link(row, id);
        } else if (!next.isEmpty()) {
            update(row, current, next);
        }
        same(row, lock(row, id), next);
        if (!Collections.disjoint(row.getAfter().keySet(), CONTACTS)) contacts(row, lock(row, id), false);
        if (Collections.disjoint(row.getAfter().keySet(), STATES) && !row.getAfter().containsKey("quote_customer_id")) return;
        // 已审款不允许编辑、停用款不允许新增规格。新增时先写同笔明细，再走原状态入口。
        if ("INSERT".equals(row.getOperation())) pendingStates.add(row);
        else finishItem(row);
    }

    void finishItem(Change row) {
        Long id = reference(row, ITEM, row.getSourceKey());
        for (String state : List.of("design_flag", "images_approved_flag", "attachments_approved_flag",
                "parts_approved_flag", "approved_flag", "disabled_flag")) {
            if (!row.getAfter().containsKey(state)) continue;
            boolean value = flag(row, text(row, row.getAfter().get(state)));
            var current = lock(row, id);
            String property = StringUtils.underlineToCamel(state);
            check(fields.canView("productItem", property), row.getSourceKey(), "款号状态不可见");
            if (Objects.equals(new BeanWrapperImpl(current).getPropertyValue(property), value)) continue;
            if ("disabled_flag".equals(state)) {
                grant(row, "item:status", "PUT /openapi/product/item/status");
                var input = action(current);
                input.setDisabledFlag(value);
                items.updateStatus(input);
            } else if ("approved_flag".equals(state) || "design_flag".equals(state)) {
                boolean approval = "approved_flag".equals(state);
                String permission = approval ? (value ? "batchApprove" : "batchRevoke") : (value ? "design" : "formalize");
                String path = approval ? (value ? "approvals" : "revocations") : (value ? "designs" : "formalizations");
                grant(row, "item:" + permission, "PUT /openapi/product/item/" + path);
                var input = new ProductBatchDTO();
                var target = new ProductBatchDTO.Row();
                target.setId(id);
                target.setVersion(current.getVersion());
                input.setRows(List.of(target));
                items.applyFlow(input, approval ? (value ? ProductItemFlowEnum.APPROVE : ProductItemFlowEnum.REVOKE)
                        : (value ? ProductItemFlowEnum.DESIGN : ProductItemFlowEnum.FORMALIZE));
            } else {
                String group = state.substring(0, state.indexOf('_'));
                grant(row, "item:" + group + (value ? "Approve" : "Revoke"),
                        "PUT /openapi/product/item/" + group + (value ? "/approve" : "/revoke"));
                items.reviewGroup(action(current), group, value);
            }
        }
        String customer = text(row, row.getAfter().get("quote_customer_id"));
        if (customer != null) quote(row, lock(row, id), reference(row, "customer_archive", customer), true);
    }

    private void quote(Change row, ProductItemEntity current, Long customer, boolean submit) {
        grant(row, submit ? "item:quote" : "item:unquote",
                "PUT /openapi/product/item/" + (submit ? "quotations" : "quotation-withdrawals"));
        var input = new ProductBatchDTO();
        input.setCustomerId(customer);
        var target = new ProductBatchDTO.Row();
        target.setId(current.getId());
        target.setVersion(current.getVersion());
        input.setRows(List.of(target));
        items.syncQuote(input, submit);
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        Set<String> all = new HashSet<>(left);
        all.addAll(right);
        return all;
    }

    /** 只改属于来源款号的客户和工厂关系，不能覆盖本地独立补充的行。 */
    private void contacts(Change row, ProductItemEntity item, boolean verify) {
        var data = new LinkedHashMap<String, Object>();
        var after = row.getAfter();
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var before = verify ? after : row.getBefore() == null ? Map.<String, JsonNode>of() : row.getBefore();
        if (after.containsKey("factory_id") || after.containsKey("factory_item_code")) {
            var list = new ArrayList<>(BeanUtil.copyList(dao.factoryViews(List.of(item.getId()), scope), ProductItemFactoryUpdateDTO.class));
            check(after.containsKey("factory_id"), row.getSourceKey(), "缺少指定工厂归属");
            for (Long id : factoryIds(row, before)) {
                check(list.removeIf(f -> f.getFactoryId().equals(id) && (!before.containsKey("factory_item_code")
                        || Objects.equals(f.getFactoryItemCode(), text(row, before.get("factory_item_code"))))),
                        row.getSourceKey(), "指定工厂原值不符");
            }
            for (Long id : factoryIds(row, after)) {
                check(list.stream().noneMatch(f -> f.getFactoryId().equals(id)), row.getSourceKey(), "指定工厂已由本地关联");
                var factory = new ProductItemFactoryUpdateDTO();
                factory.setFactoryId(id);
                factory.setFactoryItemCode(text(row, after.get("factory_item_code")));
                list.add(factory);
            }
            data.put("factories", list);
        }
        if (after.keySet().stream().anyMatch(key -> key.startsWith("customer_"))) {
            check(after.containsKey("customer_id"), row.getSourceKey(), "客户关系缺主客户列");
            var customers = new LinkedHashMap<Long, ProductItemCustomerUpdateDTO>();
            var previous = customerIds(row, before);
            var incoming = customerIds(row, after);
            String prior = text(row, before.get("customer_id"));
            Long priorMain = prior == null ? null : reference(row, "customer_archive", prior);
            for (var old : dao.readCustomers(item.getId(), false, scope)) {
                var customer = BeanUtil.copy(old, ProductItemCustomerUpdateDTO.class);
                customer.getSubmittedFields().clear();
                if (previous.remove(old.getCustomerId())) {
                    boolean main = old.getCustomerId().equals(priorMain);
                    check(main == Boolean.TRUE.equals(old.getPrimaryFlag()), row.getSourceKey(), "主选客户原值不符");
                    if (main) {
                        check(Objects.equals(old.getCustomerItemCode(), text(row, before.get("customer_item")))
                                && Objects.equals(old.getCustomerItemName(), text(row, before.get("customer_item_name"))),
                                row.getSourceKey(), "客户款号或款名原值不符");
                    }
                    if (!incoming.contains(old.getCustomerId())) continue;
                } else {
                    check(!incoming.contains(old.getCustomerId()), row.getSourceKey(), "客户关系冲突");
                }
                customers.put(old.getCustomerId(), customer);
            }
            check(previous.isEmpty(), row.getSourceKey(), "客户关系原值不符");
            String main = text(row, after.get("customer_id"));
            Long primary = main == null ? null : reference(row, "customer_archive", main);
            for (Long id : incoming) {
                var customer = customers.computeIfAbsent(id, key -> {
                    fields.requireEdit("productItemCustomer", "customerId");
                    var created = new ProductItemCustomerUpdateDTO();
                    created.setCustomerId(key);
                    return created;
                });
                if (Boolean.TRUE.equals(customer.getPrimaryFlag()) != id.equals(primary)) {
                    fields.requireEdit("productItemCustomer", "primaryFlag");
                    customer.setPrimaryFlag(id.equals(primary));
                }
                if (id.equals(primary)) {
                    if (after.containsKey("customer_item") && !Objects.equals(customer.getCustomerItemCode(), text(row, after.get("customer_item")))) {
                        fields.requireEdit("productItemCustomer", "customerItemCode");
                        customer.setCustomerItemCode(text(row, after.get("customer_item")));
                    }
                    if (after.containsKey("customer_item_name") && !Objects.equals(customer.getCustomerItemName(), text(row, after.get("customer_item_name")))) {
                        fields.requireEdit("productItemCustomer", "customerItemName");
                        customer.setCustomerItemName(text(row, after.get("customer_item_name")));
                    }
                }
            }
            data.put("customers", new ArrayList<>(customers.values()));
        }
        if (!verify) update(row, item, data);
    }

    private Set<Long> factoryIds(Change row, Map<String, JsonNode> image) {
        String value = text(row, image.get("factory_id"));
        Set<Long> result = new LinkedHashSet<>();
        if (value != null && !value.isEmpty()) {
            for (String id : value.split(",", -1)) {
                check(result.add(reference(row, "partner_archive", id)), row.getSourceKey(), "工厂关系重复");
            }
        }
        check(!result.isEmpty() || text(row, image.get("factory_item_code")) == null, row.getSourceKey(), "工厂款号缺归属");
        return result;
    }

    private Set<Long> customerIds(Change row, Map<String, JsonNode> image) {
        Set<Long> result = new LinkedHashSet<>();
        String primary = text(row, image.get("customer_id"));
        if (primary != null) result.add(reference(row, "customer_archive", primary));
        String more = text(row, image.get("customer_ids"));
        if (more != null && !more.isBlank()) {
            for (String id : more.split(",", -1)) result.add(reference(row, "customer_archive", id));
        }
        return result;
    }

    private static String owner(Change row) {
        String column = PART.equals(row.getKind()) ? "set_item_id" : "item_id";
        String before = row.getBefore() == null ? null : text(row, row.getBefore().get(column));
        String after = row.getAfter() == null ? null : text(row, row.getAfter().get(column));
        check(!"UPDATE".equals(row.getOperation()) || Objects.equals(before, after), row.getSourceKey(), "明细归属变更");
        String source = "DELETE".equals(row.getOperation()) ? before : after;
        check(source != null && !source.startsWith("DIPLUS:"), row.getSourceKey(), "明细归属缺失或非来源原建");
        return source;
    }

    private void details(String source, List<Change> rows, boolean snapshot) {
        Change row = rows.getFirst();
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        Long id = reference(row, ITEM, source);
        var item = lock(row, id);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        switch (row.getKind()) {
            case COLOR -> merge(rows, snapshot, item, "colors", ProductItemColorUpdateDTO.class,
                    () -> dao.readColors(id, false, scope), "code",
                    "color_id code name name_en name_tw name_vi name_ja customer_color_code customer_color_name "
                    + "lining_color_code lining_color_name image_file_id garment_file_id sort_order disabled_flag "
                    + "embroidery_color_code embroidery_color_name");
            case SIZE -> merge(rows, snapshot, item, "sizes", ProductItemSizeUpdateDTO.class,
                    () -> dao.readSizes(id, false, scope), "code",
                    "size_id code name size_spec cup_model piece_weight carton_weight pieces_per_carton out_price "
                    + "sort_order disabled_flag customer_code customer_product_name piece_length piece_width piece_height piece_volume net_weight");
            case BRAND -> merge(rows, snapshot, item, "brands", ProductItemBrandUpdateDTO.class,
                    () -> dao.readBrands(id, false, scope), "brandId", "brand_id primary_flag");
            case PART -> merge(rows, snapshot, item, "parts", ProductSetPartUpdateDTO.class,
                    () -> dao.readParts(id, false, scope), "childItemId", "child_item_id quantity primary_flag sort_order child_code child_name");
            default -> throw rejected(null, source, "不支持的款号明细");
        }
    }

    /** 同组先按对照恢复完整表单，保留未改行；保存后仅在本款新增行内核实唯一身份。 */
    private <T> void merge(List<Change> rows, boolean snapshot, ProductItemEntity item, String group, Class<T> type,
                           java.util.function.Supplier<List<?>> read, String identity, String allowed) {
        var columns = Set.of(allowed.split(" "));
        Map<Long, T> existing = new LinkedHashMap<>();
        for (Object stored : read.get()) {
            T dto = BeanUtil.copy(stored, type);
            if (dto instanceof ProductItemColorUpdateDTO color) color.getSubmittedExtras().clear();
            if (dto instanceof ProductItemSizeUpdateDTO size) size.getSubmittedExtras().clear();
            existing.put((Long) new BeanWrapperImpl(dto).getPropertyValue("id"), dto);
        }
        Set<Long> original = Set.copyOf(existing.keySet());
        Map<Change, T> added = new LinkedHashMap<>();
        Map<Change, Map<String, Object>> expected = new LinkedHashMap<>();
        var parent = Set.of(PART.equals(rows.getFirst().getKind()) ? "set_item_id" : "item_id");
        for (Change row : rows) {
            Long id = target(row, snapshot);
            var old = values(row, without(row.getBefore(), parent), type, columns);
            var next = values(row, without(row.getAfter(), parent), type, columns);
            T dto;
            if (id == null) {
                dto = type.cast(new BeanWrapperImpl(type).getWrappedInstance());
                added.put(row, dto);
            } else {
                dto = existing.get(id);
                check(dto != null, row.getSourceKey(), "明细与款号归属不符");
                if ("INSERT".equals(row.getOperation())) {
                    if (dto instanceof ProductSetPartUpdateDTO part && next.containsKey("childCode")) {
                        var child = lock(row, part.getChildItemId());
                        check(item.getId().equals(child.getOwnerSetId()) && Objects.equals(child.getCode(), next.remove("childCode"))
                                && Objects.equals(child.getName(), next.remove("childName")), row.getSourceKey(), "内建子款原值不符");
                    }
                    same(row, dto, next);
                    continue;
                }
                same(row, dto, old);
                if ("DELETE".equals(row.getOperation())) {
                    existing.remove(id);
                    continue;
                }
            }
            new BeanWrapperImpl(dto).setPropertyValues(next);
            expected.put(row, next);
        }
        if (expected.isEmpty() && existing.size() == original.size()) return;
        var forms = new ArrayList<>(existing.values());
        forms.addAll(added.values());
        if (BRAND.equals(rows.getFirst().getKind()) && !forms.isEmpty()
                && forms.stream().noneMatch(v -> Boolean.TRUE.equals(((ProductItemBrandUpdateDTO) v).getPrimaryFlag()))) {
            check(forms.size() == 1, rows.getFirst().getSourceKey(), "多个品牌缺少主品牌");
            ((ProductItemBrandUpdateDTO) forms.getFirst()).setPrimaryFlag(true);
        }
        var patch = new LinkedHashMap<String, Object>();
        patch.put(group, forms);
        if ("parts".equals(group) && !item.getSetFlag() && !forms.isEmpty()) patch.put("setFlag", true);
        update(rows.getFirst(), item, patch);
        var saved = read.get();
        for (var entry : expected.entrySet()) {
            Change row = entry.getKey();
            boolean insert = added.containsKey(row);
            Object key = insert ? new BeanWrapperImpl(added.get(row)).getPropertyValue(identity)
                    : reference(row, row.getKind(), row.getSourceKey());
            boolean internal = insert && PART.equals(row.getKind()) && key == null;
            var actual = saved.stream().map(BeanWrapperImpl::new)
                    .filter(bean -> !insert || !original.contains(bean.getPropertyValue("id")))
                    .filter(bean -> {
                        if (!internal) return Objects.equals(bean.getPropertyValue(insert ? identity : "id"), key);
                        var child = lock(row, (Long) bean.getPropertyValue("childItemId"));
                        return item.getId().equals(child.getOwnerSetId()) && Objects.equals(child.getCode(), entry.getValue().get("childCode"))
                                && Objects.equals(child.getName(), entry.getValue().get("childName"));
                    }).toList();
            check(actual.size() == 1, row.getSourceKey(), "新增明细标识缺失或不唯一");
            if (internal) entry.getValue().keySet().removeAll(Set.of("childCode", "childName", "childItemId"));
            same(row, actual.getFirst().getWrappedInstance(), entry.getValue());
            if (insert) link(row, (Long) actual.getFirst().getPropertyValue("id"));
        }
    }

    private static boolean brandCodeChange(Change row) {
        return BRAND.equals(row.getKind()) && "UPDATE".equals(row.getOperation()) && row.getAfter().containsKey("brand_item_code");
    }

    /** 品牌款号只落在本次已经接收的规格上。之后才建的规格由其新增事件携带当时的品牌款号。 */
    private void updateBrandCode(Change row, Long itemId) {
        String key = row.getSourceKey();
        check(row.getAfter().keySet().equals(Set.of("item_id", "brand_item_code")), key, "品牌款号变更不能改配品牌");
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        grant(row, "barcode:query", "GET /openapi/product/barcode/{id}");
        check(fields.canView("productItem", "brands") && fields.canView("productBarcode", "itemBrandId")
                && fields.canView("productBarcode", "brandItemCode"), key, "品牌款号或规格品牌无查看权限");
        lock(row, itemId);
        Long brandId = reference(row, BRAND, key);
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        check(dao.readBrands(itemId, false, scope).stream().anyMatch(link -> brandId.equals(link.getId())),
                key, "品牌关系不属于当前款号");
        String previous = text(row, row.getBefore().get("brand_item_code"));
        var patch = values(row, without(row.getAfter(), Set.of("item_id")), ProductSkuEntity.class, Set.of("brand_item_code"));
        var targets = dao.lockSkus(List.of(itemId), scope).stream()
                .filter(sku -> itemId.equals(sku.getItemId()) && brandId.equals(sku.getItemBrandId()))
                .filter(sku -> sync.findSourceKey(SKU, sku.getId().toString()) != null).toList();
        for (var target : targets) {
            check(Objects.equals(previous, target.getBrandItemCode()), key, "品牌款号原值不符");
        }
        for (var target : targets) {
            updateBarcode(row, target, patch);
            same(row, lockedSku(row, itemId, target.getId()), patch);
        }
    }

    private void updateBarcode(Change row, ProductSkuEntity old, Map<String, Object> patch) {
        grant(row, "barcode:update", "PUT /openapi/product/barcode");
        patch.keySet().forEach(key -> fields.requireEdit("productBarcode", key));
        var input = new ProductBarcodeUpdateDTO();
        input.setId(old.getId());
        input.setItemId(old.getItemId());
        input.setVersion(old.getVersion());
        skus.updateBarcode(bind(row, input, patch));
    }

    private ProductSkuEntity lockedSku(Change row, Long item, Long id) {
        return dao.lockSkus(List.of(item), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).stream()
                .filter(sku -> sku.getId().equals(id) && sku.getItemId().equals(item)).findFirst()
                .orElseThrow(() -> rejected(null, row.getSourceKey(), "规格归属或范围不符"));
    }

    private static final Set<String> BARCODE = Set.of("item_color_id", "item_size_id", "item_brand_id", "barcode",
            "sub_item_code", "sub_item_name", "brand_item_code", "old_barcode", "external_barcode");
    private static final Set<String> SKU_META = union(PRICES, Set.of("item_id", "disabled_flag", "price_approved_flag",
            "barcode_approved_flag", "barcode_approver_id", "barcode_approve_time"));

    /** 先用条码服务创建真实组合，再提交本次现价及状态，所有步骤共用回执事务。 */
    private void sku(Change row, boolean snapshot) {
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        grant(row, "barcode:query", "GET /openapi/product/barcode/{id}");
        check(!"DELETE".equals(row.getOperation()), row.getSourceKey(), "规格删除缺少合法业务入口");
        Long itemId = reference(row, ITEM, owner(row));
        var item = lock(row, itemId);
        Long id = target(row, snapshot);
        var after = row.getAfter();
        var before = row.getBefore();
        var patch = values(row, without(after, SKU_META), ProductSkuEntity.class, BARCODE);
        if (id != null && "INSERT".equals(row.getOperation())) {
            var stored = lockedSku(row, itemId, id);
            check(Boolean.TRUE.equals(item.getSplitBrandFlag()) == (patch.get("itemBrandId") != null)
                    && Objects.equals(stored.getItemBrandId(), patch.get("itemBrandId")), row.getSourceKey(), "规格品牌归属不符");
            if (!Collections.disjoint(after.keySet(), PRICES)) grant(row, "price:query", "GET /openapi/product/price/{id}");
            same(row, stored, values(row, without(after, Set.of("item_id")), ProductSkuEntity.class, union(BARCODE, SKU_META)));
            return;
        }
        if (id == null) {
            grant(row, "barcode:add", "POST /openapi/product/barcode");
            patch.keySet().forEach(key -> fields.requireEdit("productBarcodeCreate", key));
        }
        if (id == null || patch.containsKey("itemBrandId")) {
            Long brandId = (Long) patch.get("itemBrandId");
            if (brandId == null) {
                check(!Boolean.TRUE.equals(item.getSplitBrandFlag()), row.getSourceKey(), "分品牌规格缺少款内品牌");
            } else {
                check(fields.canView("productItem", "brands") && fields.canView("productItem", "splitBrandFlag"),
                        row.getSourceKey(), "款号品牌或分品牌规则不可见");
                var links = dao.readBrands(itemId, false, resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
                check(links.stream().anyMatch(link -> brandId.equals(link.getId()))
                                && links.stream().filter(link -> Boolean.TRUE.equals(link.getPrimaryFlag())).count() == 1,
                        row.getSourceKey(), "关联品牌不属于本款或缺少唯一主品牌");
                if (!Boolean.TRUE.equals(item.getSplitBrandFlag())) {
                    // 仅首个带品牌规格可启用分品牌；原款号服务在锁内拒绝已有规格、已审或越权修改。
                    check(id == null, row.getSourceKey(), "已有规格不能变更分品牌规则");
                    update(row, item, Map.of("splitBrandFlag", true));
                    item = lock(row, itemId);
                    check(Boolean.TRUE.equals(item.getSplitBrandFlag()), row.getSourceKey(), "款号未启用分品牌");
                }
            }
        }
        if (id == null) {
            var input = new ProductBarcodeAddDTO();
            input.setItemId(itemId);
            input.setItemVersion(item.getVersion());
            id = Long.valueOf(skus.createBarcode(bind(row, input, patch)));
            link(row, id);
        } else {
            var old = lockedSku(row, itemId, id);
            same(row, old, values(row, without(before, Set.of("item_id", "barcode_approver_id", "barcode_approve_time")),
                    ProductSkuEntity.class, union(BARCODE, union(PRICES, Set.of("disabled_flag", "price_approved_flag", "barcode_approved_flag")))));
            if (!patch.isEmpty()) updateBarcode(row, old, patch);
        }
        same(row, lockedSku(row, itemId, id), patch);
        Map<String, String> oldPrice = new HashMap<>();
        Map<String, String> newPrice = new HashMap<>();
        for (String name : PRICES) {
            if (!after.containsKey(name)) continue;
            oldPrice.put(name, before == null ? null : text(row, before.get(name)));
            newPrice.put(name, text(row, after.get(name)));
        }
        if (!newPrice.isEmpty()) skus.applySourcePrice(itemId, id, oldPrice, newPrice);
        check(after.containsKey("barcode_approved_flag") || (!after.containsKey("barcode_approver_id")
                && !after.containsKey("barcode_approve_time")), row.getSourceKey(), "审核资料缺少条码审核动作");
        for (String status : List.of("barcode_approved_flag", "price_approved_flag", "disabled_flag")) {
            if (!after.containsKey(status)) continue;
            var current = lockedSku(row, itemId, id);
            boolean value = flag(row, text(row, after.get(status)));
            if ("disabled_flag".equals(status)) {
                if (current.getDisabledFlag() == value) continue;
                grant(row, "barcode:status", "PUT /openapi/product/barcode/status");
                var input = new ProductBarcodeUpdateDTO.Status();
                input.setId(id);
                input.setItemId(itemId);
                input.setVersion(current.getVersion());
                input.setDisabledFlag(value);
                skus.changeBarcodeStatus(input);
            } else if ("price_approved_flag".equals(status)) {
                if (current.getPriceApprovedFlag() == value) continue;
                grant(row, "price:query", "GET /openapi/product/price/{id}");
                grant(row, value ? "price:approve" : "price:revoke",
                        "PUT /openapi/product/price/" + (value ? "approval" : "revocation"));
                var input = new ProductPriceUpdateDTO.Approval();
                input.setId(id);
                input.setItemId(itemId);
                input.setVersion(current.getVersion());
                skus.reviewPrice(input, value);
            } else {
                if (current.getBarcodeApprovedFlag() == value) continue;
                grant(row, value ? "barcode:approve" : "barcode:revoke",
                        "PUT /openapi/product/barcode/" + (value ? "approval" : "revocation"));
                var input = new ProductBarcodeUpdateDTO.Review();
                input.setId(id);
                input.setItemId(itemId);
                input.setVersion(current.getVersion());
                if (value) {
                    Long reviewer = reference(row, "user", text(row, after.get("barcode_approver_id")));
                    String time = text(row, after.get("barcode_approve_time"));
                    check(time != null, row.getSourceKey(), "条码缺少审核时间");
                    try {
                        skus.reviewSourceBarcode(input, reviewer, java.time.LocalDateTime.parse(time.replace(' ', 'T')));
                    } catch (java.time.format.DateTimeParseException invalid) {
                        throw rejected(null, row.getSourceKey(), "条码审核时间格式不正确");
                    }
                } else skus.reviewBarcode(input, false);
            }
        }
    }

    private Map<String, Object> bankFields(Change row, Map<String, JsonNode> image) {
        var result = values(row, without(image, Set.of("category", "approved")), ProductPatternDTO.class, Set.of("name", "remark"));
        if (image != null && image.containsKey("category")) {
            String source = text(row, image.get("category"));
            check(source != null && source.matches("[1-9][0-9]{0,18}"), row.getSourceKey(), "工艺库分类编号错误");
            String category = sync.findLocalKey("product_pattern_category", source);
            check(category != null && !category.isBlank(), row.getSourceKey(), "工艺库分类需先人工核实对照");
            result.put("category", category);
        }
        return result;
    }

    /** 首次已审只接受已核实关联的真实草稿，禁止自动造动作或越过节点审核。 */
    private void bank(Change row, boolean snapshot) {
        grant(row, "craftBank:query", "GET /openapi/product/craft-bank/{id}");
        String key = row.getSourceKey();
        check(!"DELETE".equals(row.getOperation()), key, "工艺库不允许删除");
        var after = row.getAfter();
        var before = row.getBefore();
        boolean create = "INSERT".equals(row.getOperation());
        boolean approved = after.containsKey("approved") && flag(row, text(row, after.get("approved")));
        String mapped = sync.findLocalKey(BANK, key);
        check(mapped != null || create && !approved, key, "请先核实工艺库草稿对应并补齐真实动作");
        var next = bankFields(row, after);
        if (mapped == null) {
            grant(row, "craftBank:add", "POST /openapi/product/craft-bank");
            next.keySet().forEach(name -> fields.requireEdit("productCraftBank", name));
            link(row, patterns.createCraftBank(bind(row, new ProductPatternDTO(), next)));
            return;
        }
        Long id = Long.valueOf(mapped);
        var current = patterns.detailCraftBank(id);
        check(current != null, key, "已对应工艺库不可用");
        if (create && snapshot && Boolean.valueOf(approved).equals(current.getApproved())) {
            same(row, current, next);
            return;
        }
        if (create) {
            check(approved && Boolean.FALSE.equals(current.getApproved()), key, "对应记录必须是未审草稿");
            same(row, current, next);
        } else {
            same(row, current, bankFields(row, before));
            if (before.containsKey("approved")) {
                check(Objects.equals(current.getApproved(), flag(row, text(row, before.get("approved")))), key, "工艺库审核原值不符");
            }
            if (!next.isEmpty()) {
                grant(row, "craftBank:update", "PUT /openapi/product/craft-bank");
                next.keySet().forEach(name -> fields.requireEdit("productCraftBank", name));
                var input = new ProductPatternDTO();
                input.setId(id);
                input.setVersion(current.getVersion());
                patterns.updateCraftBank(bind(row, input, next));
                current = patterns.detailCraftBank(id);
                same(row, current, next);
            }
        }
        if (after.containsKey("approved") && !Objects.equals(current.getApproved(), approved)) {
            String op = approved ? "approve" : "unapprove";
            grant(row, "craftBank:" + op, "PUT /openapi/product/craft-bank/" + op);
            var action = new ProductPatternDTO.Action(id, current.getVersion());
            if (approved) {
                check(current.getActions() != null && !current.getActions().isEmpty(), key, "请先补齐真实工艺动作");
                patterns.approveCraftBank(action);
            } else patterns.unapproveCraftBank(action);
        }
    }




    /** 款号工艺说明与独立 BANK 分开；保留未修改行原有动态列及稳定主键。 */
    private void craftLine(Change row, boolean snapshot) {
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        Long id = reference(row, ITEM, owner(row));
        var item = lock(row, id);
        check(fields.canView("productItem", "crafts"), row.getSourceKey(), "款号工艺不可见");
        var current = items.queryDetail(id, item.getOwnerSetId()).getCrafts();
        var rows = current == null ? new ArrayList<ProductTechDTO.Craft>() : new ArrayList<>(current);
        Long mapped = target(row, snapshot);
        var line = mapped == null ? new ProductTechDTO.Craft() : rows.stream().filter(v -> mapped.equals(v.getId()))
                .findFirst().orElseThrow(() -> rejected(null, row.getSourceKey(), "款号工艺归属不符"));
        if (mapped != null) {
            if ("INSERT".equals(row.getOperation())) {
                var image = row.getAfter();
                check(Objects.equals(line.getPosition(), text(row, image.get("name")))
                        && Objects.equals(line.getInstruction(), text(row, image.get("remarks")))
                        && (!image.containsKey("idx") || rows.indexOf(line) == sequence(row, image.get("idx"))),
                        row.getSourceKey(), "款号工艺存量不符");
                return;
            }
            if (row.getBefore().containsKey("name")) check(Objects.equals(line.getPosition(), text(row, row.getBefore().get("name"))),
                    row.getSourceKey(), "工艺部位原值冲突");
            if (row.getBefore().containsKey("remarks")) check(Objects.equals(line.getInstruction(), text(row, row.getBefore().get("remarks"))),
                    row.getSourceKey(), "工艺说明原值冲突");
            rows.remove(line);
        }
        if (!"DELETE".equals(row.getOperation())) {
            var next = row.getAfter();
            if (next.containsKey("name")) line.setPosition(text(row, next.get("name")));
            if (next.containsKey("remarks")) line.setInstruction(text(row, next.get("remarks")));
            check(mapped == null || next.containsKey("name") || next.containsKey("remarks") || next.containsKey("idx"),
                    row.getSourceKey(), "工艺明细缺少可同步变更");
            int index = next.containsKey("idx") ? sequence(row, next.get("idx")) : mapped == null ? rows.size() : current.indexOf(line);
            rows.add(Math.min(index, rows.size()), line);
        }
        update(row, item, Map.of("crafts", rows));
        if (mapped == null) {
            var saved = items.queryDetail(id, item.getOwnerSetId()).getCrafts();
            var added = saved.stream().filter(v -> current == null || current.stream().noneMatch(old -> old.getId().equals(v.getId()))).toList();
            check(added.size() == 1, row.getSourceKey(), "款号工艺行保存结果不明确");
            link(row, added.getFirst().getId());
        }
    }

    private static int sequence(Change row, JsonNode node) {
        String value = text(row, node);
        check(value != null && value.matches("[0-9]{1,9}"), row.getSourceKey(), "明细顺序无效");
        return Integer.parseInt(value);
    }

    private static final Set<String> APPROVAL = Set.of("approved_by", "approved_by_name", "approved_at");
    private static final Map<String, String> HISTORY = Map.of("weight", "gramWeight", "element", "composition");

    private static Map<String, String> history(Change row, Map<String, JsonNode> image) {
        Map<String, String> data = new LinkedHashMap<>();
        if (image != null) HISTORY.forEach((column, field) -> {
            if (image.containsKey(column)) data.put(field, text(row, image.get(column)));
        });
        return data;
    }
    private static final Set<String> CONFIRMATION = Set.of("confirmed_by", "confirmed_by_name", "confirmed_at");

    /** 确认和审核分别核对来源人员、名称、时间，撤回时三列必须一起清空。 */
    private ProductItemMaterialEntity stamp(Change row, Map<String, JsonNode> image, Set<String> group) {
        var result = new ProductItemMaterialEntity();
        if (image == null || image.isEmpty()) return result;
        var subset = new LinkedHashMap<>(image);
        subset.keySet().retainAll(group);
        if (subset.isEmpty()) return result;
        var data = values(row, subset, ProductItemMaterialEntity.class, group);
        check(data.size() == group.size() && (data.values().stream().allMatch(Objects::nonNull)
                || data.values().stream().allMatch(Objects::isNull)), row.getSourceKey(), "用料审核或确认资料缺失");
        new BeanWrapperImpl(result).setPropertyValues(data);
        return result;
    }

    private void materialState(Change row, Long id, Long line, boolean review) {
        var keys = review ? APPROVAL : CONFIRMATION;
        if (Collections.disjoint(row.getAfter().keySet(), keys)) return;
        var before = stamp(row, row.getBefore(), keys);
        var after = stamp(row, row.getAfter(), keys);
        boolean positive = review ? after.getApprovedAt() != null : after.getConfirmedAt() != null;
        String operation = review ? (positive ? "approve" : "revoke") : (positive ? "confirm" : "unconfirm");
        String permission = review ? (positive ? "materialApprove" : "materialRevoke") : operation + "Material";
        grant(row, "item:" + permission, "PUT /openapi/product/item/material/" + operation);
        var item = lock(row, id);
        var input = new ProductMaterialActionDTO();
        input.setId(id);
        input.setOwnerSetId(item.getOwnerSetId());
        input.setVersion(item.getVersion());
        input.setLineIds(List.of(line));
        items.syncMaterialState(input, review, before, after);
    }

    /** 用料按归属核对原值，新增用原物料服务核实当前快照和权限。 */
    private void material(Change row, boolean snapshot) {
        grant(row, "item:query", "GET /openapi/product/item/{id}");
        Long id = reference(row, ITEM, owner(row));
        var item = lock(row, id);
        String key = row.getSourceKey();
        check(fields.canView("productItem", "materials"), key, "款号用料不可见");
        var current = materials.read(id);
        check(current.stream().allMatch(v -> v.getSnapshot() != null), key, "用料不在可见范围内");
        var rows = new ArrayList<>(BeanUtil.copyList(current, ProductMaterialDTO.class));
        Long mapped = target(row, snapshot);
        var form = mapped == null ? new ProductMaterialDTO() : rows.stream().filter(v -> mapped.equals(v.getId())).findFirst()
                .orElseThrow(() -> rejected(null, key, "款号用料归属不符"));
        var omit = union(Set.of("item_id", "sort_order", "weight", "element"), union(APPROVAL, CONFIRMATION));
        var allowed = Set.of("material_id", "primary_flag", "usage_name", "quantity", "remark",
                "spec_name", "color_number", "loss_rate", "alternate_color", "style_color", "style_size");
        int prior = mapped == null ? rows.size() : rows.indexOf(form);
        var historical = history(row, row.getAfter());
        if (mapped != null) {
            boolean verify = "INSERT".equals(row.getOperation());
            var image = verify ? row.getAfter() : row.getBefore();
            same(row, form, values(row, without(image, omit), ProductMaterialDTO.class, allowed));
            var copy = current.get(prior).getSnapshot();
            var resource = MaterialArchive.of(copy.getAccessory()).resource;
            var previous = history(row, image);
            previous.forEach((field, value) -> check(fields.canView(resource, field)
                            && Objects.equals(value, "gramWeight".equals(field) ? copy.getGramWeight() : copy.getComposition()),
                    key, "用料历史值不可见或已变化"));
            if (verify) {
                check(!image.containsKey("sort_order") || prior == sequence(row, image.get("sort_order")), key, "用料顺序不符");
                materials.verifyArchiveState(id, mapped, stamp(row, image, CONFIRMATION), stamp(row, image, APPROVAL));
                return;
            }
        }
        if (!historical.isEmpty()) form.setArchiveValues(historical);
        if (mapped != null) rows.remove(prior);
        var data = values(row, without(row.getAfter(), omit), ProductMaterialDTO.class, allowed);
        if (!"DELETE".equals(row.getOperation())) {
            new BeanWrapperImpl(form).setPropertyValues(data);
            if (mapped == null) {
                check(form.getMaterialId() != null, key, "用料缺少物料档案");
                var archive = MaterialArchive.of(sources.accessory(form.getMaterialId()));
                RequestUtil.requireOpenRoute("GET /openapi/material/" + (archive.accessory() ? "accessory" : "item") + "/{id}");
                var version = sources.lockVersion(form.getMaterialId(), resolver.resolve(archive.scope));
                check(version != null, key, "缺少物料或无访问权");
                form.setSourceVersion(version);
            }
            int index = row.getAfter().containsKey("sort_order") ? sequence(row, row.getAfter().get("sort_order")) : prior;
            rows.add(Math.min(index, rows.size()), form);
        }
        if (mapped == null || !data.isEmpty() || !historical.isEmpty() || "DELETE".equals(row.getOperation()) || row.getAfter().containsKey("sort_order")) {
            update(row, item, Map.of("materials", rows));
        }
        if (!"DELETE".equals(row.getOperation())) {
            var saved = materials.read(id).stream().filter(v -> mapped != null ? mapped.equals(v.getId())
                    : current.stream().noneMatch(old -> old.getId().equals(v.getId()))).toList();
            check(saved.size() == 1, key, "用料写入结果不唯一");
            same(row, saved.getFirst(), data);
            if (!historical.isEmpty()) same(row, saved.getFirst().getSnapshot(), new LinkedHashMap<>(historical));
            if (mapped == null) link(row, saved.getFirst().getId());
            Long line = saved.getFirst().getId();
            boolean revoke = row.getAfter().containsKey("approved_at") && text(row, row.getAfter().get("approved_at")) == null;
            if (revoke) materialState(row, id, line, true);
            materialState(row, id, line, false);
            if (!revoke) materialState(row, id, line, true);
        }
    }

    /** 原矩阵服务负责校验启用尺码、动态列、跳码规则和分类版本。 */
    private void dimension(Change row, boolean snapshot) {
        grant(row, "sizePart:query", "GET /openapi/product/size-part/matrix");
        boolean cell = !"product_size_part".equals(row.getKind());
        boolean remove = "DELETE".equals(row.getOperation());
        Map<String, JsonNode> image = remove ? row.getBefore() : row.getAfter();
        Long id = cell ? reference(row, "product_size_part", text(row, image.get("size_part_id"))) : target(row, snapshot);
        var old = id == null ? null : sizeParts.queryDetail(id);
        Long category = old == null ? reference(row, "product_size_part_category", text(row, image.get("category_id")))
                : old.getCategoryId();
        grant(row, "sizePartCategory:query", "GET /openapi/product/size-part-category/{id}");
        var batch = new ProductSizePartBatchSaveDTO();
        batch.setCategoryId(category);
        batch.setCategoryVersion(sizePartCategory.queryDetail(category).getVersion());
        var line = new ProductSizePartBatchRowDTO();
        if (old != null) {
            line.setId(id);
            line.setVersion(old.getVersion());
        }
        String key = row.getSourceKey();
        if (cell) {
            fields.requireEdit("productSizePart", "sizeValues");
            check(old.getSizeValues() != null, key, "尺寸值不可见");
            Long sizeId = reference(row, "product_size", text(row, image.get("size_id")));
            boolean skip = "ba_size_part_skip_list".equals(row.getKind());
            String column = skip ? "skip_value" : "size_value";
            check(image.keySet().equals(Set.of("size_part_id", "size_id", column)), key, "尺寸值列不完整");
            String local = id + ":" + sizeId;
            boolean insert = "INSERT".equals(row.getOperation());
            String bound = sync.findLocalKey(row.getKind(), key);
            boolean verify = snapshot && insert && bound != null;
            check(insert && !verify ? bound == null : local.equals(bound), key, "尺寸值归属不符");
            if (!insert) check(Objects.equals(row.getBefore().get("size_id"), image.get("size_id"))
                    && Objects.equals(row.getBefore().get("size_part_id"), image.get("size_part_id")), key, "尺寸值归属变化");
            var cells = new ArrayList<>(BeanUtil.copyList(old.getSizeValues(), ProductSizePartBatchRowDTO.SizeValueInput.class));
            var value = cells.stream().filter(v -> sizeId.equals(v.getSizeId())).findFirst().orElse(null);
            if (verify) {
                check(value != null, key, "已对应尺寸值不存在");
                same(row, value, values(row, without(image, Set.of("size_part_id", "size_id")),
                        ProductSizePartBatchRowDTO.SizeValueInput.class, Set.of(column)));
                return;
            }
            if (value == null) {
                value = new ProductSizePartBatchRowDTO.SizeValueInput();
                value.setSizeId(sizeId);
                cells.add(value);
            }
            var type = ProductSizePartBatchRowDTO.SizeValueInput.class;
            var keys = Set.of("size_part_id", "size_id");
            String property = skip ? "skipValue" : "sizeValue";
            if (insert) check((skip ? value.getSkipValue() : value.getSizeValue()) == null, key, "尺寸值已被占用");
            else same(row, value, values(row, without(row.getBefore(), keys), type, Set.of(column)));
            new BeanWrapperImpl(value).setPropertyValue(property, remove ? null :
                    values(row, without(image, keys), type, Set.of(column)).get(property));
            cells.removeIf(v -> v.getSizeValue() == null && v.getSkipValue() == null);
            line.setSizeValues(cells);
            if (insert) sync.insertLink(ids.nextLongId(), row.getKind(), key, local);
        } else {
            var columns = Set.of("code", "name", "unit", "measure_method", "positive_error", "negative_error", "error_text",
                    "permissible_tolerance", "pre_skip_rule", "next_skip_rule", "location_remark", "measure_image_file_id", "status", "sort_order");
            if (old != null) {
                same(row, old, values(row, without(row.getBefore(), Set.of("category_id")), ProductSizePartBatchRowDTO.class, columns));
                if (image.containsKey("category_id")) check(category.equals(reference(row, "product_size_part_category",
                        text(row, image.get("category_id")))), key, "尺寸部位跨分类移动须先核实尺码组");
                if ("INSERT".equals(row.getOperation())) {
                    same(row, old, values(row, without(image, Set.of("category_id")), ProductSizePartBatchRowDTO.class, columns));
                    return;
                }
            }
            if (!remove) {
                var data = values(row, without(image, Set.of("category_id")), ProductSizePartBatchRowDTO.class, columns);
                data.keySet().forEach(name -> fields.requireEdit("productSizePart", name));
                new BeanWrapperImpl(line).setPropertyValues(data);
            }
        }
        if (remove && !cell) {
            var deleted = new ProductSizePartActionDTO.Item();
            deleted.setId(id);
            deleted.setVersion(old.getVersion());
            batch.setDeleteItems(List.of(deleted));
        } else batch.setRows(List.of(line));
        RequestUtil.requireOpenRoute("PUT /openapi/product/size-part/batch");
        check(validator.validate(batch).isEmpty(), key, "尺寸部位矩阵值无效");
        sizeParts.saveBatch(batch);
        if (!cell && id == null) link(row, line.getId());
    }

    /** 单表基础资料使用各自的可授权操作，接收端不直接写业务表。 */
    private void archive(Change row, boolean snapshot) {
        switch (row.getKind()) {
            case "product_brand" -> save(row, snapshot, "brand", "code name name_en name_tw name_vi name_ja tianxin_code gross_margin_rate remark sort_order",
                    ProductBrandAddDTO.class, ProductBrandUpdateDTO.class, brand::queryDetail,
                    brand::create, brand::update, brand::delete);
            case "product_style" -> save(row, snapshot, "style", "name work_minutes remark",
                    ProductStyleAddDTO.class, ProductStyleUpdateDTO.class, style::queryDetail,
                    style::create, style::update, style::delete);
            case "product_color" -> save(row, snapshot, "color", "category_id code name name_en name_tw name_vi name_ja customer_color_code customer_color_name image_file_id common_flag sort_order",
                    ProductColorAddDTO.class, ProductColorUpdateDTO.class, color::queryDetail,
                    color::create, color::update, color::delete);
            case "product_color_category" -> save(row, snapshot, "color", "parent_id code name name_en name_tw name_vi name_ja thread_flag category_type",
                    ProductColorCategoryAddDTO.class, ProductColorCategoryUpdateDTO.class, colorCategory::queryDetail,
                    colorCategory::create, colorCategory::update, colorCategory::delete);
            case "product_size_group" -> save(row, snapshot, "sizeGroup", "code name group_type",
                    ProductSizeGroupAddDTO.class, ProductSizeGroupUpdateDTO.class, sizeGroup::queryDetail,
                    sizeGroup::create, sizeGroup::update, sizeGroup::delete);
            case "product_size" -> save(row, snapshot, "sizeGroup", "group_id code name alias_name size_spec cup_model model_1 model_2 model_3 model_4 sort_order customer_code customer_product_name",
                    ProductSizeAddDTO.class, ProductSizeUpdateDTO.class, size::queryDetail,
                    size::create, size::update, size::delete);
            case "product_size_translate" -> save(row, snapshot, "sizeTranslate", "size_code translation add_number add_clothing_notes",
                    ProductSizeTranslateAddDTO.class, ProductSizeTranslateUpdateDTO.class, sizeTranslate::queryDetail,
                    sizeTranslate::create, sizeTranslate::update, input -> {
                        var args = new ProductSizeTranslateUpdateDTO.Action();
                        args.setId(input.getId());
                        args.setVersion(input.getVersion());
                        sizeTranslate.delete(args);
                    });
            case "product_standard" -> save(row, snapshot, "standard", "name standard safe",
                    ProductStandardAddDTO.class, ProductStandardUpdateDTO.class, standard::queryDetail,
                    standard::create, standard::update, standard::delete);
            case "product_suit_part" -> save(row, snapshot, "suitPart", "code name name_en name_tw name_vi name_ja remark",
                    ProductSuitPartAddDTO.class, ProductSuitPartUpdateDTO.class, suitPart::queryDetail,
                    suitPart::create, suitPart::update, input -> {
                        var args = new ProductSuitPartBatchVersionDTO();
                        var target = new ProductSuitPartBatchVersionDTO.Item();
                        target.setId(input.getId());
                        target.setVersion(input.getVersion());
                        args.setItems(List.of(target));
                        suitPart.delete(args);
                    });
            case "product_craft_category" -> save(row, snapshot, "craftCategory", "parent_id code name",
                    ProductCraftCategoryAddDTO.class, ProductCraftCategoryUpdateDTO.class, craftCategory::queryDetail,
                    craftCategory::create, craftCategory::update, input -> {
                        var args = new ProductCraftCategoryActionDTO();
                        args.setId(input.getId());
                        args.setVersion(input.getVersion());
                        craftCategory.delete(args);
                    });
            case "product_craft" -> save(row, snapshot, "craft", "category_id code name description remark",
                    ProductCraftAddDTO.class, ProductCraftUpdateDTO.class, craft::queryDetail,
                    craft::create, craft::update, input -> {
                        var args = new ProductCraftBatchVersionDTO();
                        var target = new ProductCraftBatchVersionDTO.Item();
                        target.setId(input.getId());
                        target.setVersion(input.getVersion());
                        args.setItems(List.of(target));
                        craft.delete(args);
                    });
            case "product_size_part_category" -> save(row, snapshot, "sizePartCategory", "parent_id code name size_group_id base_size_id detail_skip_flag front_image_file_id back_image_file_id remark",
                    ProductSizePartCategoryAddDTO.class, ProductSizePartCategoryUpdateDTO.class, sizePartCategory::queryDetail,
                    sizePartCategory::create, sizePartCategory::update, input -> {
                        var args = new ProductSizePartCategoryActionDTO();
                        args.setId(input.getId());
                        args.setVersion(input.getVersion());
                        sizePartCategory.delete(args);
                    });
            default -> throw rejected(null, row.getSourceKey(), "未映射的产品档案");
        }
    }

    private <A,U> void save(Change row, boolean snapshot, String permission, String columns, Class<A> add, Class<U> edit,
                            Function<Long, ?> read, Function<A, ?> create, java.util.function.Consumer<U> modify,
                            java.util.function.Consumer<U> delete) {
        String route = "/openapi/product/" + row.getKind().substring(8).replace('_', '-');
        grant(row, permission + ":query", "GET " + route + "/{id}");
        Long id = target(row, snapshot);
        String key = row.getSourceKey();
        Set<String> allowed = Set.of(columns.split(" "));
        Set<String> state = switch (row.getKind()) {
            case "product_brand", "product_size", "product_size_group" -> Set.of("disabled_flag");
            case "product_color" -> Set.of("disabled_flag", "approved_flag", "approved_by", "approved_time");
            default -> Set.of();
        };
        if (id != null) {
            Object old = read.apply(id);
            check(old != null, key, "产品档案不存在或无权访问");
            if ("INSERT".equals(row.getOperation())) {
                same(row, old, values(row, row.getAfter(), old.getClass(), union(allowed, state)));
                return;
            }
            same(row, old, values(row, row.getBefore(), old.getClass(), union(allowed, state)));
            U input = edit.cast(new BeanWrapperImpl(edit).getWrappedInstance());
            var target = new BeanWrapperImpl(input);
            target.setPropertyValue("id", id);
            target.setPropertyValue("version", new BeanWrapperImpl(old).getPropertyValue("version"));
            if ("DELETE".equals(row.getOperation())) {
                grant(row, permission + ":delete", "DELETE " + route);
                delete.accept(input);
                return;
            }
            var data = values(row, without(row.getAfter(), state), edit, allowed);
            if (!data.isEmpty()) {
                grant(row, permission + ":update", "PUT " + route);
                String resource = edit.getAnnotation(com.diluxue.diplus.base.common.permission.FieldResource.class).value();
                data.keySet().forEach(name -> fields.requireEdit(resource, name));
                modify.accept(bind(row, input, data));
            }
        } else {
            String operation = switch (permission) {
                case "suitPart", "craftCategory", "craft", "sizePartCategory" -> ":create";
                default -> ":add";
            };
            grant(row, permission + operation, "POST " + route);
            var data = values(row, without(row.getAfter(), state), add, allowed);
            String resource = add.getAnnotation(com.diluxue.diplus.base.common.permission.FieldResource.class).value();
            data.keySet().forEach(name -> fields.requireEdit(resource, name));
            A input = add.cast(new BeanWrapperImpl(add).getWrappedInstance());
            id = Long.valueOf(create.apply(bind(row, input, data)).toString());
            link(row, id);
        }
        if (row.getAfter().containsKey("disabled_flag")) {
            boolean value = flag(row, text(row, row.getAfter().get("disabled_flag")));
            var current = new BeanWrapperImpl(read.apply(id));
            if (!Objects.equals(current.getPropertyValue("disabledFlag"), value)) {
                grant(row, permission + ":disabled", "PUT " + route + "/disabled");
                var data = Map.<String, Object>of("id", id, "version", current.getPropertyValue("version"), "disabledFlag", value);
                switch (row.getKind()) {
                    case "product_brand" -> brand.updateStatus(bind(row, new ProductBrandUpdateDTO.Status(), data));
                    case "product_color" -> color.updateStatus(bind(row, new ProductColorUpdateDTO.Status(), data));
                    case "product_size_group" -> sizeGroup.updateStatus(bind(row, new ProductSizeGroupUpdateDTO.Status(), data));
                    case "product_size" -> size.updateStatus(bind(row, new ProductSizeUpdateDTO.Status(), data));
                    case "product_standard" -> standard.updateStatus(bind(row, new ProductStandardUpdateDTO.Status(), data));
                    default -> throw rejected(null, key, "不支持此启停动作");
                }
            }
        }
        if ("product_color".equals(row.getKind()) && row.getAfter().containsKey("approved_flag")) {
            boolean value = flag(row, text(row, row.getAfter().get("approved_flag")));
            var current = color.queryDetail(id);
            if (current.getApprovedFlag() != value) {
                grant(row, "color:approve", "PUT /openapi/product/color/approval");
                var input = new ProductColorUpdateDTO.Approval();
                input.setId(id);
                input.setVersion(current.getVersion());
                input.setApprovedFlag(value);
                var approval = values(row, without(row.getAfter(), allowed), current.getClass(), state);
                check(!value || approval.get("approvedBy") != null && approval.get("approvedTime") != null,
                        key, "颜色审核缺审核人或时间");
                color.updateSourceApproval(input, (Long) approval.get("approvedBy"), (java.time.LocalDateTime) approval.get("approvedTime"));
            }
        }
        Object saved = read.apply(id);
        same(row, saved, values(row, row.getAfter(), saved.getClass(), union(allowed, state)));
    }
}
