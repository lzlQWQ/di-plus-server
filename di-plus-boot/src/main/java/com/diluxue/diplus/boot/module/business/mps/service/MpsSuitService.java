package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity.SuitData;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity.SuitPair;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity.SuitPart;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemBrandDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.mps.service.MpsService.check;

/**
 * 生产下达专用的套装组成核对与配码换算。生产单已由调用方核权，款号另按档案范围检查。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
class MpsSuitService {
    /** 款号及内建款所属关系。 */
    private final ProductItemDao items;
    /** 组成及用量。 */
    private final ProductSetPartDao parts;
    /** 套装和子款的规格对照。 */
    private final ProductSetSkuDao mappings;
    /** 规格按所属款号读取。 */
    private final ProductSkuDao skus;
    /** 产品颜色。 */
    private final ProductItemColorDao colors;
    /** 产品尺码。 */
    private final ProductItemSizeDao sizes;
    /** 分品牌时复核生产订单的品牌。 */
    private final ProductItemBrandDao brands;
    /** 写入必须按照可操作范围校验。 */
    private final DataScopeOperations scopes;

    /** 同一套装组成只生成一张制单。 */
    record Part(ProductSetPartEntity relation, ProductItemEntity child, int position, List<OrderLineEntity> rows) {
        /** 累计来源套数 → 乘以每套件数，得到该子款总件数。 */
        BigDecimal quantity() {
            return rows.stream().map(OrderLineEntity::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add)
                    .multiply(BigDecimal.valueOf(relation.getQuantity()));
        }

        /** 按手动或公司指定的编号类型生成后缀，不接受自由文本。 */
        String suffix(int mode) {
            return switch (mode) {
                case 1 -> child.getCode();
                case 2 -> child.getName();
                case 3 -> Integer.toString(position);
                default -> throw new IllegalArgumentException("无效的子款制单编号方式");
            };
        }
    }

    /** 一次下达使用相同的规格、颜色、尺寸和映射快照。 */
    private record Variants(Map<Long, ProductSkuEntity> skus, Map<Long, ProductItemColorEntity> colors,
                            Map<Long, ProductItemSizeEntity> sizes, Map<Long, Long> brands,
                            Map<Long, Map<Long, Long>> mapping, Map<Long, List<ProductSkuEntity>> byItem) {}

    /**
     * 按主键排序 → 在款号可操作范围核对、锁定档案。
     * @param keys 来源或子款主键
     * @param lock 下达时持有共享锁，候选查询不加锁
     * @return 已核对的有效款号
     */
    private Map<Long, ProductItemEntity> styles(Collection<Long> keys, boolean lock) {
        // 通过档案范围过滤，绝不把其他部门的子款名称返回给操作人。
        var q = Wrappers.lambdaQuery(ProductItemEntity.class).in(ProductItemEntity::getId, keys)
                .eq(ProductItemEntity::getDisabledFlag, false).orderByAsc(ProductItemEntity::getId);
        scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId);
        if (lock) q.last("FOR SHARE");
        // 整批须完整可见，防止略过不可见的组成造成少下达。
        var result = items.selectList(q).stream().collect(Collectors.toMap(ProductItemEntity::getId, Function.identity()));
        check(result.keySet().containsAll(keys), "生产来源或套装子款已停用、不可见，请核对款号档案");
        return result;
    }

    /**
     * 执行流程：剔除本单冻结且未改变的组成 -> 新增关系按实际子款加锁核权 -> 复核内建归属。
     * @param existing 本单既有且仍使用的原始快照，含原套装用量及规格对照
     * @param retained 合并后拟写入的组成，新增子款或新增规格对照都需当前授权
     */
    void lockChangedParts(List<SuitPart> existing, List<SuitPart> retained) {
        // 按完整记录比较，未请求变动的旧快照不因当前款类或用量变化而重绑。
        var original = new HashSet<>(existing);
        var changed = retained.stream().filter(part -> !original.contains(part)).toList();
        if (changed.isEmpty()) return;
        // 沿用实际拆套校验，新增引用必须同时满足原始范围、当前阶段和启用状态。
        var children = styles(changed.stream().map(SuitPart::childItemId).distinct().toList(), true);
        for (var part : changed) {
            // 内建子款只允许引用本套装；外部普通款允许被多个已授权套装复用。
            var child = children.get(part.childItemId());
            check(Boolean.FALSE.equals(child.getSetFlag()) && (child.getOwnerSetId() == null
                    || child.getOwnerSetId().equals(part.setItemId())), "套装子款已失效，请核对款号档案");
        }
    }

    /**
     * 生产订单保存时冻结已核权款号的组成和规格主键，不复制名称、价格和条码。
     * @param parents 订单已校验的来源款号主键
     * @return 每套用量和规格对照，生产行的实物数量仍在下达时计算
     */
    SuitData freeze(Collection<Long> parents) {
        if (parents.isEmpty()) return new SuitData(List.of());
        // 单据入口已校验父款号范围；这里按款号复核，子款可见性需在展示和下达时分别检查。
        var sets = items.selectList(scopes.query(Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId).in(ProductItemEntity::getId, parents).eq(ProductItemEntity::getSetFlag, true)
                .orderByAsc(ProductItemEntity::getId), DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                .last("FOR SHARE")).stream().map(ProductItemEntity::getId).toList();
        if (sets.isEmpty()) return new SuitData(List.of());
        // 组成跟随款号锁，固定用量、主件和排序，避免下达时数量随档案改变。
        var relations = parts.selectList(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                .in(ProductSetPartEntity::getSetItemId, sets).orderByAsc(ProductSetPartEntity::getSetItemId,
                        ProductSetPartEntity::getSortOrder, ProductSetPartEntity::getId));
        if (relations.isEmpty()) return new SuitData(List.of());
        var byPart = mappings.selectList(Wrappers.lambdaQuery(ProductSetSkuEntity.class)
                .in(ProductSetSkuEntity::getPartId, relations.stream().map(ProductSetPartEntity::getId).toList())
                .orderByAsc(ProductSetSkuEntity::getId)).stream().collect(Collectors.groupingBy(ProductSetSkuEntity::getPartId,
                        Collectors.mapping(link -> new SuitPair(link.getSetSkuId(), link.getChildSkuId()), Collectors.toList())));
        return new SuitData(relations.stream().map(part -> new SuitPart(part.getId(), part.getSetItemId(),
                part.getChildItemId(), part.getQuantity(), part.getPrimaryFlag(), part.getSortOrder(),
                byPart.getOrDefault(part.getId(), List.of()))).toList());
    }

    /**
     * 按生产行分组 → 读取订单组成 → 校验子款所属、用量及排序。
     * @param source 本生产单全部配码
     * @param data 本单已冻结的组成，历史单预览允许临时从档案读取
     * @param lock 是否锁定引用档案
     * @return 已筛选的套装组成，普通款不参与拆单
     */
    List<Part> parts(List<OrderLineEntity> source, SuitData data, boolean lock) {
        // 生产行保存原始顺序，保证不同 PO 的同色同码不会错误合并。
        var grouped = source.stream().collect(Collectors.groupingBy(OrderLineEntity::getItemId,
                LinkedHashMap::new, Collectors.toList()));
        // 普通款不参与组装子单，自动下达时由原路径生成普通制单。
        var sets = styles(grouped.keySet(), lock).values().stream().filter(i -> Boolean.TRUE.equals(i.getSetFlag()))
                .map(ProductItemEntity::getId).toList();
        if (sets.isEmpty()) return List.of();
        // 所属款号已经核权和锁定，组成和配码继承父档案。
        var current = parts.selectList(Wrappers.lambdaQuery(ProductSetPartEntity.class)
                .in(ProductSetPartEntity::getSetItemId, sets).orderByAsc(ProductSetPartEntity::getSetItemId,
                        ProductSetPartEntity::getSortOrder, ProductSetPartEntity::getId));
        // 已撤销、改绑或失效的组成不得继续下达。有效组成按原订单用量和序号执行。
        var relations = data == null ? current : restore(data, current);
        check(relations.stream().map(ProductSetPartEntity::getSetItemId).distinct().count() == sets.size(),
                "套装缺少组成，请先维护完整的套装子款");
        for (var set : sets) {
            check(relations.stream().filter(r -> set.equals(r.getSetItemId()) && Boolean.TRUE.equals(r.getPrimaryFlag()))
                    .count() == 1, "请为每个套装指定唯一主件");
        }
        // 只有内建款或独立普通款可成为实际生产目标。
        var children = styles(relations.stream().map(ProductSetPartEntity::getChildItemId).distinct().toList(), lock);
        // 组成序号按所属套装分别计数，勾选部分子款也不重新编号。
        var positions = new LinkedHashMap<Long, Integer>();
        var result = new ArrayList<Part>();
        for (var relation : relations) {
            // 子款归属、套装层级与用量不可只信任前端选项。
            var child = children.get(relation.getChildItemId());
            check(Boolean.FALSE.equals(child.getSetFlag()) && (child.getOwnerSetId() == null
                    || child.getOwnerSetId().equals(relation.getSetItemId()))
                    && relation.getQuantity() != null && relation.getQuantity() > 0, "套装组成、子款归属或用量无效");
            result.add(new Part(relation, child, positions.merge(relation.getSetItemId(), 1, Integer::sum),
                    grouped.get(relation.getSetItemId())));
        }
        return result;
    }

    /**
     * 核验当前有效关系 → 使用原单数量、主件与排序，新增档案组成不回写订单。
     * @param data 订单已有组成
     * @param active 当前可用组成
     * @return 保留原顺序和用量的下达依据
     */
    static List<ProductSetPartEntity> restore(SuitData data, List<ProductSetPartEntity> active) {
        // 即使组成主键被复用，也要同时校验父子归属。
        var byId = active.stream().collect(Collectors.toMap(ProductSetPartEntity::getId, Function.identity()));
        return data.parts().stream().map(part -> {
            var current = byId.get(part.id());
            check(current != null && part.setItemId().equals(current.getSetItemId())
                    && part.childItemId().equals(current.getChildItemId()), "订单套装组成已失效，请核对后重新保存订单");
            var relation = new ProductSetPartEntity();
            relation.setId(part.id());
            relation.setSetItemId(part.setItemId());
            relation.setChildItemId(part.childItemId());
            relation.setQuantity(part.quantity());
            relation.setPrimaryFlag(part.primaryFlag());
            relation.setSortOrder(part.sortOrder());
            return relation;
        }).toList();
    }

    /**
     * 在款号锁内批量加载已选择组成涉及的档案 → 建立按套装规格和组成的唯一对照。
     * @param selected 已核对的组成
     * @return 只供本次下达使用的规格索引
     */
    private Variants variants(List<Part> selected) {
        // 查询只限已核权、已锁定的套装和子款。
        var ids = selected.stream().map(p -> p.child.getId()).collect(Collectors.toSet());
        selected.forEach(p -> ids.add(p.relation.getSetItemId()));
        // 规格停用时不得继续用于新制单。
        var specifications = skus.selectList(Wrappers.lambdaQuery(ProductSkuEntity.class)
                .in(ProductSkuEntity::getItemId, ids).eq(ProductSkuEntity::getDisabledFlag, false));
        // 颜色、尺寸也可能在建规格后单独停用。
        var shades = colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .in(ProductItemColorEntity::getItemId, ids).eq(ProductItemColorEntity::getDisabledFlag, false));
        var dimensions = sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                .in(ProductItemSizeEntity::getItemId, ids).eq(ProductItemSizeEntity::getDisabledFlag, false));
        // 规格持有款号品牌关系主键，生产单持有的是真实品牌主键。
        var labels = brands.selectList(Wrappers.lambdaQuery(ProductItemBrandEntity.class)
                .in(ProductItemBrandEntity::getItemId, ids));
        // 每个组成和套装规格至多映射一条子规格。
        var links = mappings.selectList(Wrappers.lambdaQuery(ProductSetSkuEntity.class)
                .in(ProductSetSkuEntity::getPartId, selected.stream().map(p -> p.relation.getId()).toList()));
        var byPart = new LinkedHashMap<Long, Map<Long, Long>>();
        for (var link : links) {
            check(byPart.computeIfAbsent(link.getPartId(), k -> new LinkedHashMap<>())
                    .put(link.getSetSkuId(), link.getChildSkuId()) == null, "套装规格对照重复，请核对后下达");
        }
        return new Variants(specifications.stream().collect(Collectors.toMap(ProductSkuEntity::getId, Function.identity())),
                shades.stream().collect(Collectors.toMap(ProductItemColorEntity::getId, Function.identity())),
                dimensions.stream().collect(Collectors.toMap(ProductItemSizeEntity::getId, Function.identity())),
                labels.stream().collect(Collectors.toMap(ProductItemBrandEntity::getId, ProductItemBrandEntity::getBrandId)),
                byPart, specifications.stream().collect(Collectors.groupingBy(ProductSkuEntity::getItemId)));
    }

    /** 按编码或名称严格匹配配码，不把空值当作通配符。 */
    private static boolean matches(String value, String code, String name) {
        return value != null && !value.isBlank() && (value.equals(code) || value.equals(name));
    }

    /**
     * 关联生产行 → 过滤品牌和色码 → 拒绝同色同码的多规格歧义。
     * @param source 订单配码行
     * @param brandId 订单品牌
     * @param index 受控规格索引
     * @return 唯一套装规格主键
     */
    private static Long setSku(OrderLineEntity source, Long brandId, Variants index) {
        // 有订单规格时只允许原套装规格。未记录的旧行仍沿用原有唯一匹配，仅供本次拆单，不反写原单。
        var candidates = index.byItem.getOrDefault(source.getItemId(), List.of()).stream().filter(sku -> {
            if (source.getSkuId() != null && !source.getSkuId().equals(sku.getId())) return false;
            // 逐条确认颜色和尺寸确实属于同一套装。
            var color = index.colors.get(sku.getItemColorId());
            var size = index.sizes.get(sku.getItemSizeId());
            return color != null && size != null && source.getItemId().equals(color.getItemId())
                    && source.getItemId().equals(size.getItemId())
                    && (sku.getItemBrandId() == null || brandId != null && brandId.equals(index.brands.get(sku.getItemBrandId())))
                    && (source.getColorCode() == null || source.getColorCode().isBlank()
                    ? matches(source.getColor(), color.getCode(), color.getName()) : source.getColorCode().equals(color.getCode()))
                    && matches(source.getSizeName(), size.getCode(), size.getName());
        }).limit(2).toList();
        check(candidates.size() == 1, "生产配码未能唯一匹配启用的套装规格，请核对品牌、款色、款码和同码子款");
        return candidates.getFirst().getId();
    }

    /**
     * 按已选组成 → 唯一匹配套装规格 → 读取指定子规格 → 折算件数并冻结映射。
     * @param selected 已授权组成
     * @param brandId 订单品牌
     * @return 按组成主键分组的制单明细
     */
    Map<Long, List<MpsLine>> expand(List<Part> selected, Long brandId) {
        // 每批只读一次映射，不在配码循环中逐行访问数据库。
        var index = variants(selected);
        var result = new LinkedHashMap<Long, List<MpsLine>>();
        // 同一个生产行匹配多件子款时必须使用相同的来源规格。
        var resolved = new LinkedHashMap<Long, Long>();
        for (var part : selected) {
            // 组成行只允许使用其自身的对照。
            var links = index.mapping.getOrDefault(part.relation.getId(), Map.of());
            var rows = new ArrayList<MpsLine>();
            for (var source : part.rows) {
                // 套装和子款配码可不同，禁止无对照时直接复制套装的色码。
                var setId = resolved.computeIfAbsent(source.getId(), key -> setSku(source, brandId, index));
                var sku = index.skus.get(links.get(setId));
                check(sku != null && part.child.getId().equals(sku.getItemId()), "套装缺少有效的子款规格对照，请先维护并启用规格");
                // 停用或跨款的颜色、尺码一律拒绝。
                var color = index.colors.get(sku.getItemColorId());
                var size = index.sizes.get(sku.getItemSizeId());
                check(color != null && size != null && sku.getItemId().equals(color.getItemId())
                        && sku.getItemId().equals(size.getItemId()), "子款规格颜色或尺码已停用或归属不符");
                // 保留订单行、客户 PO 和套装来源，实物使用子件款色码。
                var row = MpsService.from(source);
                row.setItemId = source.getItemId();
                row.setSkuId = setId;
                row.childSkuId = sku.getId();
                row.piecesPerSet = part.relation.getQuantity();
                row.itemId = part.child.getId();
                row.itemCode = part.child.getCode();
                row.itemName = part.child.getName();
                row.color = color.getName();
                row.sizeName = size.getName();
                row.seq = rows.size() + 1;
                row.quantity = source.getQuantity().multiply(BigDecimal.valueOf(row.piecesPerSet));
                rows.add(row);
            }
            result.put(part.relation.getId(), rows);
        }
        return result;
    }
}
