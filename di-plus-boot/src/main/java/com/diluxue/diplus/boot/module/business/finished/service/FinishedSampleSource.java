package com.diluxue.diplus.boot.module.business.finished.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection;
import com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspectionLine;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechVersionDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechVersionEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.order;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.PRODUCT_ITEM;

/** 样单检验与样衣作废使用相同的订单锁。款号分码尺寸仅使用有权读取的已审版本。 */
@Service
@RequiredArgsConstructor
class FinishedSampleSource {
    private final SampleDocumentDao documents;
    private final SampleLineDao lines;
    private final SampleService samples;
    private final ProductItemDao styles;
    private final ProductItemTechService tech;
    private final ProductItemTechVersionDao versions;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;

    /** 样品单号、配码和款号都必须可见，避免使用制单权限访问样品。 */
    boolean allowed() {
        return granted(order.permission + "query") && List.of("number", "status", "lines", "quantity", "styleId")
                .stream().allMatch(key -> samples.authorized(order, key));
    }

    /** 单据上的款号、颜色、尺码各自受来源权限控制。 */
    boolean allows(String key) {
        return switch (key) {
            case "itemCode", "itemName", "lineQuantity", "availableQty" -> allowed();
            case "color" -> allowed() && samples.authorized(order, "color");
            case "sizeName" -> allowed() && samples.authorized(order, "size");
            default -> false;
        };
    }

    /** 仅允许独立款或套装母款，与样品档案选择器口径一致。 */
    private LambdaQueryWrapper<ProductItemEntity> styleScope() {
        return scopes.query(Wrappers.lambdaQuery(ProductItemEntity.class).isNull(ProductItemEntity::getOwnerSetId),
                PRODUCT_ITEM, ProductItemEntity::getDepartmentId);
    }

    /** 普通查看可使用关联范围。写入、外发、导出只用原始范围。 */
    private LambdaQueryWrapper<SampleDocument> scope(boolean read) {
        var where = Wrappers.lambdaQuery(SampleDocument.class).eq(SampleDocument::getKind, order.name());
        return read ? scopes.read(where, order.scope, SampleDocument::getDepartmentId, SampleDocument::getCreateBy)
                : scopes.query(where, order.scope, SampleDocument::getDepartmentId, SampleDocument::getCreateBy);
    }

    /** 在成品检验列表分页前按样单和款号取交集，历史作废记录仍能查询。 */
    List<Long> visible(boolean read) {
        var candidates = documents.selectList(scope(read).select(SampleDocument::getId, SampleDocument::getStyleId));
        if (candidates.isEmpty()) return List.of();
        var ids = candidates.stream().map(SampleDocument::getStyleId).distinct().toList();
        var permitted = new HashSet<Long>();
        styles.selectList(styleScope().select(ProductItemEntity::getId).in(ProductItemEntity::getId, ids))
                .forEach(style -> permitted.add(style.getId()));
        return candidates.stream().filter(doc -> permitted.contains(doc.styleId)).map(SampleDocument::getId).toList();
    }

    /** 执行流程：锁定样单并核对行 -> 写入时按范围锁定真实款号 -> 仅首次记录样品快照。 */
    SampleDocument verify(FinishedInspection doc, boolean lock, boolean active, boolean read) {
        permit(allowed());
        if (lock) permit(documents.lock(doc.sampleId) != null);
        var source = documents.selectOne(scope(read).eq(SampleDocument::getId, doc.sampleId));
        permit(source != null);
        check(!active || "APPROVED".equals(source.status), "请选择已审核的样品订单");
        var line = lines.selectOne(Wrappers.lambdaQuery(SampleLine.class)
                .eq(SampleLine::getDocumentId, source.id).eq(SampleLine::getId, doc.sampleLineId));
        check(line != null && line.quantity != null && line.quantity.signum() > 0 &&
                (doc.lineQuantity == null || doc.lineQuantity.compareTo(line.quantity) == 0), "请核对样品配码和数量");
        // 写入和预览都在款号范围内读取；实际办理时同一查询加锁，避免转款后仍使用旧的成功校验。
        var style = styles.selectOne(styleScope().eq(ProductItemEntity::getId, source.styleId)
                .last(lock && active, "FOR SHARE"));
        permit(style != null);
        if (doc.id == null) {
            permit(samples.authorized(order, "customerId") && samples.authorized(order, "size"));
            doc.sampleVersion = source.version;
            doc.sampleNo = source.number;
            doc.itemCode = style.getCode();
            doc.itemName = style.getName();
            doc.lineQuantity = line.quantity;
            doc.color = line.color;
            doc.sizeName = line.size;
        }
        return source;
    }

    /** 样品分码表的标签、公差和洗后标准都需要来源字段，未授权时不展示已有行。 */
    boolean gradeAllowed() {
        return granted("product:item:query") && granted("product:item:techQuery") && fields.canView("productItem", "sizes")
                && List.of("name", "styleSize", "measureUnit", "measureValue", "positiveError", "negativeError",
                "washValue", "approvedFlag").stream().allMatch(key -> fields.canView("productItemTechGrade", key));
    }

    /** 执行流程：核对来源款号 -> 仅读取已审尺寸版本 -> 填入样品标准或补充同款同码的洗后标准，保留生产快照。 */
    void captureGrade(FinishedInspection doc, Long styleId, Set<String> sizes, boolean lock) {
        boolean sample = doc.sampleId != null;
        if (sample) doc.lines = new ArrayList<>();
        if (styleId == null || sizes.isEmpty()) return;
        // 样单已在 verify 中取锁；制单不依赖样单，单独对本次引用的真实款号做范围内当前读。
        if (!sample) {
            // 成品检验可引用制单子款，沿用其真实主键与操作范围，不按款名重绑。
            var item = Wrappers.lambdaQuery(ProductItemEntity.class)
                    .select(ProductItemEntity::getId).eq(ProductItemEntity::getId, styleId);
            // 限定执行人和款类后才允许读取已审分码信息。
            permit(styles.selectOne(scopes.query(item, PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                    .last(lock, "FOR SHARE")) != null);
        }
        var version = versions.selectOne(Wrappers.lambdaQuery(ProductItemTechVersionEntity.class)
                .eq(ProductItemTechVersionEntity::getItemId, styleId)
                .eq(ProductItemTechVersionEntity::getGroupCode, "grade"));
        if (version == null || !Boolean.TRUE.equals(version.getApprovedFlag())) return;
        // 不允许因权限不足而跳过已审尺寸。预览期间版本变化时提示重试。
        permit(gradeAllowed());
        var grade = tech.queryDetail(styleId, "grade");
        check(Boolean.TRUE.equals(grade.getApprovedFlag()) && Objects.equals(version.getVersion(), grade.getVersion()),
                "分码尺寸已变化，请重新预览");
        doc.gradeVersion = grade.getVersion();
        for (var row : grade.getRows()) {
            if (!sizes.contains(row.getStyleSize()) || row.getMeasureValue() == null) continue;
            if (sample) {
                var line = item(doc.lines, Kind.SIZE, row.getName() + " · " + row.getStyleSize() + " · " + row.getMeasureUnit(),
                        row.getMeasureValue().stripTrailingZeros().toPlainString());
                line.sourceKey = "GRADE-" + line.seq;
                line.tolerance = Objects.requireNonNullElse(row.getPositiveError(), BigDecimal.ZERO).abs();
                line.negativeTolerance = Objects.requireNonNullElse(row.getNegativeError(), BigDecimal.ZERO).abs();
                line.washStandard = row.getWashValue();
            } else if (row.getWashValue() != null) {
                for (FinishedInspectionLine line : doc.lines) {
                    if ("SIZE".equals(line.kind) && line.label.startsWith(row.getName() + " · ")
                            && row.getMeasureValue().compareTo(new BigDecimal(line.standard)) == 0) {
                        check(line.washStandard == null || line.washStandard.compareTo(row.getWashValue()) == 0,
                                "同一部位匹配多个洗后尺寸，请核对款号分码表");
                        line.washStandard = row.getWashValue();
                    }
                }
            }
        }
        check(doc.lines.size() <= 2000, "检验项目过多，请核对款号分码表");
    }
}
