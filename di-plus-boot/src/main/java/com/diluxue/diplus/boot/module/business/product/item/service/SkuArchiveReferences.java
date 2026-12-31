package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSkuDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import com.diluxue.diplus.boot.module.business.product.label.domain.vo.ProductLabelVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 只在已授权且已裁剪的业务结果上，按真实款内关系批量投影标准档案键。
 * 仅供页面读取标准档案显示值，禁止参与规格生成、保存、导出及应用响应。
 *
 * @author Codex
 * @since 2026/12/30
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SkuArchiveReferences {
    /** 每次查询仅有一个主键集合。打印单较长时分批，避免逐行读取。 */
    private static final int BATCH = 500;
    private final ProductSkuDao dao;
    private final DataScopeResolver scopes;
    private final FieldAccess fields;

    /** 从条码及未发号候选的款内行键 -> 分别匹配已授权的标准色、尺码、品牌。 */
    public void barcodes(List<ProductBarcodeVO> rows) {
        // 未发号的候选没有规格主键，不能使用行号或名称。
        fill(rows, "productBarcode", PageModule.productColor, ProductBarcodeVO::getItemColorId, ProductBarcodeVO::setColorId);
        fill(rows, "productBarcode", PageModule.productSize, ProductBarcodeVO::getItemSizeId, ProductBarcodeVO::setSizeId);
        fill(rows, "productBarcode", PageModule.productBrand, ProductBarcodeVO::getItemBrandId, ProductBarcodeVO::setBrandId);
    }

    /** 从规格定价候选或已有价格的款内行键 -> 查询标准档案，不使用价格记录主键。 */
    public void prices(List<ProductPriceVO> rows) {
        // 保留原来的规格与定价版本，各维度独立核权。
        fill(rows, "productPrice", PageModule.productColor, ProductPriceVO::getItemColorId, ProductPriceVO::setColorId);
        fill(rows, "productPrice", PageModule.productSize, ProductPriceVO::getItemSizeId, ProductPriceVO::setSizeId);
        fill(rows, "productPrice", PageModule.productBrand, ProductPriceVO::getItemBrandId, ProductPriceVO::setBrandId);
    }

    /** 从有权的客户价格及选择器 -> 根据规格键在当前款内解析实际来源。 */
    public void customerPrices(List<ProductCustomerPriceVO> rows) {
        // 客户或等级价主键会与规格主键不同，也可能同一规格被多个价格行引用。
        fill(rows, "productCustomerPrice", PageModule.productColor, ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::setColorId);
        fill(rows, "productCustomerPrice", PageModule.productSize, ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::setSizeId);
        fill(rows, "productCustomerPrice", PageModule.productBrand, ProductCustomerPriceVO::getSkuId, ProductCustomerPriceVO::setBrandId);
    }

    /** 从已核验条码来源的打印行取规格键 -> 仅补充打印页已有的颜色和尺码。 */
    public void labelLines(List<ProductLabelVO.Line> rows) {
        // 不带出未在打印明细显示的品牌及其他规格数据。
        fill(rows, "productLabelLine", PageModule.productColor, ProductLabelVO.Line::getSkuId, ProductLabelVO.Line::setColorId);
        fill(rows, "productLabelLine", PageModule.productSize, ProductLabelVO.Line::getSkuId, ProductLabelVO.Line::setSizeId);
    }

    /**
     * 核实来源的独立操作权和名称 -> 复核款号明细组、规格字段和目标字段 ->
     * 客户价及打印行还要求可查看规格关联，任何一侧无权均不提供来源键。
     */
    private boolean allowed(String target, PageModule source) {
        // 原档名称无权时不通过引用推断其关联，款号的规格组同样需要可见。
        if (!StpAdminUtil.hasPermission(source.queryPermission()) || !fields.canView(source.source, "name")
                || !fields.canView("productItem", "skus")) return false;
        // 三种来源的标准档案、款内关系与页面字段分别授权。
        return switch (source) {
            case productColor -> readable(target, "colors", "itemColorId", "colorName");
            case productSize -> readable(target, "sizes", "itemSizeId", "sizeName");
            case productBrand -> readable(target, "brands", "itemBrandId", "brandName");
            default -> false;
        };
    }

    /** 原款明细组 -> 原规格维度 -> 客户价或条码打印行的可见字段取交集。 */
    private boolean readable(String target, String section, String dimension, String name) {
        // 原目标记录的操作与范围已由各自查询确认，只进一步收窄字段。
        if (!fields.canView("productItem", section)) return false;
        return switch (target) {
            case "productBarcode", "productPrice" -> fields.canView(target, dimension);
            case "productCustomerPrice" -> fields.canView(target, "skuId") && fields.canView(target, name)
                    && fields.canView("productPrice", dimension);
            case "productLabelLine" -> fields.canView("productLabel", "lines") && fields.canView(target, "skuId")
                    && fields.canView(target, name) && fields.canView("productBarcode", dimension);
            default -> false;
        };
    }

    /**
     * 仅允许页面响应 -> 无权或无真实行键时不查库 -> 按源档案操作范围批量复核 ->
     * 按原键回填，缺失、失效或不匹配时留空。
     *
     * @param rows 已通过当前入口的记录范围检查和字段裁剪的行
     * @param target 固定页面资源
     * @param source 标准档案来源
     * @param key 已裁剪的款内行或规格主键
     * @param assign 仅写出只读响应字段
     */
    private <T> void fill(List<T> rows, String target, PageModule source, Function<T, Long> key, BiConsumer<T, Long> assign) {
        // 保留开放平台原契约，不因应用获得原页面查询权就额外透露标准档案关系。
        if (rows.isEmpty() || RequestUtil.getOpenAccount() != null || RequestUtil.getInterfaceEntry() == ApiEntryEnum.OPEN_API
                || !allowed(target, source)) return;
        // 手工记录或无权字段没有真实键，不按文本或表格下标反推。
        var ids = rows.stream().map(key).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return;
        // 各主档的独立范围不能沿用款号或打印单的范围。
        var scope = scopes.resolve(source.scope());
        // 规格来源按款号 h 复核阶段，颜色、尺码、品牌 p 仍按各自范围复核。
        var itemScope = scopes.read(DataScopeTypeEnum.PRODUCT_ITEM);
        // 客户价和条码打印明细持有规格键，条码、价格及其候选持有款内行键。
        boolean bySku = "productCustomerPrice".equals(target) || "productLabelLine".equals(target);
        // 一次请求内仅按所属标准档案索引键，避免多行重复查询同一来源。
        var index = new HashMap<Long, Long>();
        log.info("规格档案 - 批量核实引用, size: {}", ids.size());
        for (int start = 0; start < ids.size(); start += BATCH) {
            // 显式限定该批数目；同名、已删或已停用的档案均不能补位。
            var batch = ids.subList(start, Math.min(start + BATCH, ids.size()));
            for (var link : dao.archiveKeys(source, bySku, batch, scope, itemScope)) {
                index.put(link.rowId(), link.sourceId());
            }
        }
        // 只赋值到当前返回行，绝不写回款内关系或扩展字段。
        rows.forEach(row -> assign.accept(row, index.get(key.apply(row))));
    }
}
