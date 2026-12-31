package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;

/**
 * 库存业务目录。单据可写字段、批次派生字段和所需操作均逐单独立定义。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public enum StockKind {
    /** 工具入库单，仅允许所属类型的物料。 */
    toolin("工具入库单", "date warehouseId reason remark",
            "materialId binId color spec batch quantity price lineRemark",
            "unit amount",
            "date warehouseId materialId quantity"),
    /** 工具出库单，仅允许所属类型的物料。 */
    toolout("工具出库单", "date warehouseId reason remark",
            "lotId quantity price lineRemark",
            "materialId binId color spec unit balance available amount",
            "date warehouseId lotId quantity"),
    /** 工具调拨单，仅允许所属类型的物料。 */
    tooltransfer("工具调拨单", "date warehouseId targetWarehouseId reason remark",
            "lotId targetBinId batch quantity lineRemark",
            "materialId binId color spec unit balance available",
            "date warehouseId targetWarehouseId lotId quantity"),
    /** 工具盘点单，仅允许所属类型的物料。 */
    toolcount("工具盘点单", "date warehouseId reason remark",
            "lotId quantity lineRemark",
            "materialId binId color spec unit balance available bookQuantity difference",
            "date warehouseId lotId quantity"),
    /** 易耗品入库单，仅允许所属类型的物料。 */
    consumein("易耗品入库单", "date warehouseId reason remark",
            "materialId binId color spec batch quantity price lineRemark",
            "unit amount",
            "date warehouseId materialId quantity"),
    /** 易耗品出库单，仅允许所属类型的物料。 */
    consumeout("易耗品出库单", "date warehouseId reason remark",
            "lotId quantity price lineRemark",
            "materialId binId color spec unit balance available amount",
            "date warehouseId lotId quantity"),
    /** 易耗品调拨单，仅允许所属类型的物料。 */
    consumetransfer("易耗品调拨单", "date warehouseId targetWarehouseId reason remark",
            "lotId targetBinId batch quantity lineRemark",
            "materialId binId color spec unit balance available",
            "date warehouseId targetWarehouseId lotId quantity"),
    /** 易耗品盘点单，仅允许所属类型的物料。 */
    consumecount("易耗品盘点单", "date warehouseId reason remark",
            "lotId quantity lineRemark",
            "materialId binId color spec unit balance available bookQuantity difference",
            "date warehouseId lotId quantity"),
    /** 库存调拨单。 */
    transfer("库存调拨单", "date warehouseId targetWarehouseId reason remark",
            "lotId targetBinId batch targetColor targetSpec colorSeries releaseTrack scanCode quantity lineRemark",
            "materialId styleId skuId binId mpsLineId po color size spec unit balance available",
            "date warehouseId targetWarehouseId lotId quantity"),
    /** 库存盘点单。 */
    count("库存盘点单", "date warehouseId reason remark",
            "lotId quantity lineRemark",
            "materialId styleId skuId binId mpsLineId po color size spec unit balance available bookQuantity difference",
            "date warehouseId lotId quantity"),
    /** 库存调整单。 */
    adjust("库存调整单", "date warehouseId reason remark",
            "lotId quantity lineRemark",
            "materialId styleId skuId binId mpsLineId po color size spec unit balance available",
            "date warehouseId reason lotId quantity"),
    /** 其他入库单。 */
    otherin("其他入库单", "date warehouseId reason remark",
            "materialId styleId skuId binId po color size spec batch barcode quantity price lineRemark",
            "mpsLineId unit amount",
            "date warehouseId quantity"),
    /** 其他出库单。 */
    otherout("其他出库单", "date warehouseId reason remark",
            "lotId quantity price lineRemark",
            "materialId styleId skuId binId mpsLineId po color size spec unit balance available amount",
            "date warehouseId lotId quantity"),
    /** 成品销售出库单，允许部分或全部行承接配货。 */
    sale("成品销售出库单", "date warehouseId customerId receiptImage reason remark",
            "sourceLineId lotId salesLineId quantity price lineRemark",
            "styleId skuId binId mpsLineId po color size unit balance available amount",
            "date warehouseId customerId lotId quantity"),
    /** 辅料唯一码初始化，可按同一库位整框绑定。 */
    frame("辅料唯一码与装框", "date warehouseId frameCode reason remark",
            "lotId barcode quantity lineRemark",
            "materialId binId color spec unit balance available",
            "date warehouseId lotId barcode quantity"),
    /** 面料卷匹登记。 */
    roll("面料卷匹登记", "date warehouseId reason remark",
            "lotId barcode quantity lineRemark",
            "materialId binId color spec unit balance available",
            "date warehouseId lotId barcode quantity"),
    /** 安全库存设置。 */
    safety("安全库存设置", "date warehouseId reason remark",
            "materialId styleId color spec quantity upperQuantity lineRemark",
            "unit materialBarcode",
            "date warehouseId quantity"),
    /** 成品入库单。商品和款色码从已审报工的生产行取得。 */
    selfin("成品入库单", "date warehouseId customerId receiptImage remark",
            "progressId dispatchId skuId binId batch quantity rollCount lineRemark",
            "styleId mpsLineId po color size unit available",
            "date warehouseId progressId quantity"),
    /** 仅能退回从原加工厂入库的成品批次。 */
    factoryreject("成品次品退厂单", "date warehouseId factoryId reason remark",
            "lotId quantity price lineRemark",
            "styleId skuId binId mpsLineId po color size unit balance available amount",
            "date warehouseId factoryId lotId quantity"),
    /** 配货过账只确认预占，实际发货沿用销售出库。 */
    allocate("配货单", "date warehouseId customerId reason remark",
            "lotId salesLineId quantity lineRemark",
            "styleId skuId binId mpsLineId po color size unit balance available",
            "date warehouseId customerId lotId quantity"),
    /** 客户退货回原销售批次，价格继承销售行。 */
    salereturn("客户退货单", "date warehouseId customerId reason remark",
            "sourceLineId quantity lineRemark",
            "lotId styleId skuId binId mpsLineId po color size unit balance available price amount",
            "date warehouseId customerId sourceLineId quantity");

    /** 界面和审计显示的单据名称。 */
    public final String title;
    /** 编辑与查看的字段资源，新增填写另用同名加 Create 的资源。 */
    public final String resource;
    /** 业务操作权限前缀，末尾包含分隔符。 */
    public final String permission;
    /** 本单据列表、详情及写入操作的数据范围。 */
    public final DataScopeTypeEnum scope;
    /** 交给通用单号工具使用的业务类型。 */
    public final BizOrderTypeEnum number;
    /** 可写单头字段，明细组 lines 单独校验。 */
    public final List<String> headers;
    /** 可写明细列，排除金额和可用数等计算字段。 */
    public final List<String> columns;
    /** 单据全局必填项，混合行的条件必填由业务层按行判断。 */
    public final List<String> required;
    /** 存在过账及冲销操作的单据才允许进入已过账状态。 */
    public final boolean posting;
    /** 依据来源批次回填的列、盘点差异及金额，仅在字段授权后展示。 */
    public final List<String> derived;

    /**
     * 执行流程：登记权限资源 -> 校验业务编号和数据范围 -> 固化单据字段清单。
     *
     * @param title 界面及审计用名称
     * @param headers 可写单头字段，不含独立的明细组权限
     * @param columns 可写明细列，不含主键及盘点版本
     * @param derived 仅可查看的明细、选项及计算列
     * @param required 提交时始终必填的字段，商品二选一等条件另由业务层判断
     * @throws IllegalArgumentException 业务编号或记录范围未登记时阻止初始化
     */
    StockKind(String title, String headers, String columns, String derived, String required) {
        this.title = title;
        // 业务路径使用全小写类别，字段注册采用首字母大写的资源后缀。
        resource = "stock" + Character.toUpperCase(name().charAt(0)) + name().substring(1);
        permission = "stock:" + name() + ":";
        // 任一登记缺失即在初始化阶段中止，防止错误复用其他单据的授权。
        String key = "STOCK_" + name().toUpperCase(Locale.ROOT);
        // 记录范围与业务编号共用枚举键，确保各类单据独立。
        scope = DataScopeTypeEnum.valueOf(key);
        number = BizOrderTypeEnum.valueOf(key);
        // 安全库存审核后直接生效，不改变实存及流水。
        posting = !name().equals("safety");
        // 不可变集合供写入白名单、行投影和表格导入导出共用。
        this.headers = List.of(headers.split(" "));
        this.columns = List.of(columns.split(" "));
        this.derived = List.of(derived.split(" "));
        this.required = List.of(required.split(" "));
    }

    /** 执行流程：检查来源批次列 -> 决定是否需要选择并复核源批次。 */
    public boolean lot() {
        // 仅需要关联来源的库存操作才允许提交批次。
        return columns.contains("lotId") || derived.contains("lotId");
    }

    /** 执行流程：识别成品流转业务 -> 限定来源为成品批次。 */
    public boolean finishedOnly() {
        return this == sale || this == allocate || this == salereturn || this == factoryreject;
    }

    /** 执行流程：检查手填及继承的价格 -> 启用对应明细金额、合计及权限校验。 */
    public boolean priced() {
        return columns.contains("price") || derived.contains("price");
    }

    /** 执行流程：按目标单据确定来源 -> 非转单场景返回空，禁止任意切换来源。 */
    public StockKind source() {
        return this == sale ? allocate : this == salereturn ? sale : null;
    }

    /** 执行流程：匹配入库单据 -> 直接建批入库，调拨和拆卷另走源批次核验。 */
    public boolean receipt() {
        return this == otherin || this == selfin || this == toolin || this == consumein;
    }

    /** 按单据类别定位专属库存台账 -> 普通库存沿用原物料与成品授权。 */
    public StockReportKind dedicatedLedger() {
        // 不允许客户端传入物料类型替代访问入口。
        return switch (this) {
            case toolin, toolout, tooltransfer, toolcount -> StockReportKind.tool;
            case consumein, consumeout, consumetransfer, consumecount -> StockReportKind.consume;
            default -> null;
        };
    }

    /** 检查是否属于双仓操作 -> 源批次扣减与目标新批次增加必须成对。 */
    public boolean warehouseTransfer() {
        return this == transfer || this == tooltransfer || this == consumetransfer;
    }

    /** 检查是否属于实盘录入 -> 实盘允许零，期间流水变化须重新盘点。 */
    public boolean stocktake() {
        return this == count || this == toolcount || this == consumecount;
    }

    /** 流程动作。执行流程：根据单据的过账标识 -> 在基础动作上追加或排除过账和冲销。 */
    public List<String> transitions() {
        if (this == count) return List.of("submit", "withdraw", "approve", "unapprove", "void", "delete", "post", "reverse");
        // 强审限手工物料调拨及非入库联动的销售出库，条码启停只处理已经入账的期初与卷匹。
        if (this == transfer || this == sale) return List.of("approve", "unapprove", "void", "delete", "post", "reverse", "forceapprove");
        if (this == otherin || this == roll) return List.of("approve", "unapprove", "void", "delete", "post", "reverse", "stopcode", "startcode");
        // 配货过账后可单独释放余量，关闭后只能恢复，不能直接改写历史销售。
        if (this == allocate) return List.of("approve", "unapprove", "void", "delete", "post", "reverse", "close", "reopen");
        // 复用相同动作清单，避免开放平台和业务入口的动作不一致。
        return posting ? List.of("approve", "unapprove", "void", "delete", "post", "reverse")
                : List.of("approve", "unapprove", "void", "delete");
    }
}
