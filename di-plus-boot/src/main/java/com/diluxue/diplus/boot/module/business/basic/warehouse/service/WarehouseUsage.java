package com.diluxue.diplus.boot.module.business.basic.warehouse.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import static com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum.*;

/**
 * 收货、外协及库存单据共用同一用途清单。按仓库“类型”区分货物，不混用仓库质量属性。
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Slf4j
@RequiredArgsConstructor
public enum WarehouseUsage implements BaseEnum {
    /** 采购收货以采购行实际物料判定。 */
    receipt("采购收货", null),
    /** 外协发面料。 */
    fabricpick("外协领面料", "fabric"),
    /** 外协发辅料。 */
    accessorypick("外协领辅料", "accessory"),
    /** 加工发面料。 */
    fabricissue("加工领面料", "fabric"),
    /** 加工发辅料。 */
    accessoryissue("加工领辅料", "accessory"),
    /** 外购成品。 */
    buyin("外购入库", "finished"),
    /** 委托加工成品。 */
    processin("外协入库", "finished"),
    /** 加工面料。 */
    fabricin("加工面料入库", "fabric"),
    /** 加工辅料。 */
    accessoryin("加工辅料入库", "accessory"),
    /** 取调拨来源。 */
    transfer("库存调出", null),
    /** 取调拨目标。 */
    transferin("库存调入", null),
    /** 按实盘批次判断。 */
    count("库存盘点", null),
    /** 按被调整批次判断。 */
    adjust("库存调整", null),
    /** 其他收货。 */
    otherin("其他入库", null),
    /** 其他发货。 */
    otherout("其他出库", null),
    /** 退回成品原加工厂。 */
    factoryreject("成品次品退厂", "finished"),
    /** 成品配货预留。 */
    allocate("配货", "finished"),
    /** 已售成品回原仓。 */
    salereturn("客户退货", "finished"),
    /** 销售成品。 */
    sale("成品销售出库", "finished"),
    /** 生产报工完工入库。 */
    selfin("成品入库", "finished"),
    /** 面料拆卷。 */
    roll("面料卷匹登记", "fabric"),
    /** 安全上下限。 */
    safety("安全库存设置", null);

    /** 业务名称。 */
    private final String desc;
    /** 明确限定的货物，空值表示由来源决定。 */
    private final String goods;

    /** 面料专仓与共用仓。 */
    private static final Set<Integer> FABRICS = codes(FABRIC, FABRIC_REMNANT, FINISHED_FABRIC, GREIGE, YARN,
            SAMPLE_FABRIC, FABRIC_LINE, MATERIAL, SAMPLE_MATERIAL, GENERAL);
    /** 辅料专仓与共用仓。 */
    private static final Set<Integer> ACCESSORIES = codes(ACCESSORY, ACCESSORY_REMNANT, PACKING, SAMPLE_ACCESSORY,
            ACCESSORY_LINE, MATERIAL, SAMPLE_MATERIAL, GENERAL);
    /** 可收发成品的仓。 */
    private static final Set<Integer> PRODUCTS = codes(FINISHED, GENERAL);
    /** 物料不明时只展示物料仓的并集。 */
    private static final Set<Integer> RAW = union(FABRICS, ACCESSORIES);
    /** 选择商品之前，库存单据可以选用任一有效的实物仓。 */
    private static final Set<Integer> ALL = union(RAW, PRODUCTS);

    /** 可从来源单或商品明细确定物料分类的业务。 */
    public boolean acceptsCategory() {
        // 先选仓后选批次的业务，单头不能预知将要领出的物料。
        return switch (this) {
            case receipt, fabricpick, accessorypick, fabricissue, accessoryissue, fabricin, accessoryin,
                    transferin, otherin, safety -> true;
            default -> false;
        };
    }

    /** 使用统一业务名作为规则编码，与后端单据类别一致。 */
    @Override
    public String getValue() {
        // 用于公共枚举目录及选项。
        return name();
    }

    /** 复用档案类型编码，避免库位和仓库类型数字混用。 */
    private static Set<Integer> codes(WarehouseTypeEnum... entries) {
        // 不可修改的白名单供 SQL 及事务内校验复用。
        return Arrays.stream(entries).map(WarehouseTypeEnum::getValue).collect(Collectors.toUnmodifiableSet());
    }

    /** 合并两组预选仓库类型。 */
    private static Set<Integer> union(Set<Integer> left, Set<Integer> right) {
        // 仓库候选在未知货物时允许更宽，保存按实际货物逐行收窄。
        return java.util.stream.Stream.concat(left.stream(), right.stream()).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 核对业务编码 -> 工作簿允许当前名称及旧模板的成品入库名称 -> 其余值交调用方按行提示。
     * @param business 规则中的业务类型
     * @param allowLabel 仅工作簿导入可使用中文名称
     * @return 是否对应当前业务
     */
    boolean matches(String business, boolean allowLabel) {
        // 旧模板曾使用“自制成品入库”，仅在导入时识别，保存和业务接口仍使用 selfin。
        return name().equals(business) || allowLabel && (desc.equals(business)
                || this == selfin && "自制成品入库".equals(business));
    }

    /** 遍历已登记用途 -> 返回匹配项 -> 未知业务按原契约拒绝。 */
    public static WarehouseUsage of(String business, boolean allowLabel) {
        // 只从固定业务目录匹配，不能将外部字符串直接用作权限前缀。
        for (var usage : values()) {
            // 与导入逐行校验共享同一匹配规则。
            if (usage.matches(business, allowLabel)) return usage;
        }
        log.error("默认仓库规则 - 未识别业务类型, allowLabel: {}", allowLabel);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, "请检查仓库业务类型");
    }

    /**
     * 将候选与写入校验统一到同一个类型集合。
     * @param business 单据类别，采购入库沿用收货仓
     * @param goods 实际货物，尚未选择时为空
     * @return 可接受的档案类型。业务与货物不匹配时拒绝全部
     */
    public static Set<Integer> types(String business, String goods) {
        // 历史入库后的退货沿用原仓，不允许通过退货规则重新选仓。
        var usage = switch (business) {
            case "buyreturn" -> buyin;
            case "processreturn" -> processin;
            case "inbound" -> receipt;
            default -> of(business, false);
        };
        // 不得通过请求参数覆盖固定类别的业务约束。
        if (goods != null && !goods.isBlank() && usage.goods != null && !usage.goods.equals(goods)) return Set.of();
        String resolved = goods == null || goods.isBlank() ? usage.goods : goods;
        if (resolved == null) return usage == receipt ? RAW : ALL;
        return switch (resolved) {
            case "fabric" -> FABRICS;
            case "accessory" -> ACCESSORIES;
            case "finished" -> usage == receipt ? Set.of() : PRODUCTS;
            default -> Set.of();
        };
    }

    /** 保存时校验实际业务与逐行货物；用途冲突时拒绝整单，不返回仓库身份。 */
    public static void check(Integer type, String business, String goods) {
        // 只校验用途，启停、可操作范围和来源由业务单在同一事务内复核。
        if (type == null || !types(business, goods).contains(type)) {
            log.error("库存 - 仓库用途不匹配, business: {}", business);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "仓库类型与当前业务或货物不匹配，请重新选择仓库");
        }
    }
}
