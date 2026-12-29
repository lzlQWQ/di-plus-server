package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;

/**
 * 外协单据的来源、表单字段和操作目录。每类单据独立发号、独立授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public enum CooperationKind {
    /** 成品外购单。 */
    buy("成品外购单", "", "date supplierId dueDate employeeId contractId extraFee remark",
            "lineType styleId po color size quantity price lineRemark",
            "date supplierId dueDate lineType quantity styleId"),
    /** 外购入库单。 */
    buyin("外购入库单", "buy", "date sourceId warehouseId customerId receiptImage remark",
            "lineType sourceLineId styleId skuId po color size binId quantity rollCount price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity styleId"),
    /** 外购退货单。 */
    buyreturn("外购退货单", "buyin", "date sourceId warehouseId remark",
            "lineType sourceLineId styleId po color size quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity styleId"),
    /** 外协加工单。 */
    process("外协加工单", "", "date factoryId dueDate productionId mpsId processId employeeId contractId extraFee remark",
            "lineType productionLineId styleId po color size materialId spec quantity price lineRemark",
            "date factoryId dueDate lineType quantity"),
    /** 外协领面料单。 */
    fabricpick("外协领面料单", "process", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec stockId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId stockId"),
    /** 外协领辅料单。 */
    accessorypick("外协领辅料单", "process", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec stockId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId stockId"),
    /** 外协入库单。 */
    processin("外协入库单", "process", "date sourceId warehouseId customerId receiptImage remark",
            "lineType sourceLineId styleId skuId po color size binId quantity rollCount price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity styleId"),
    /** 外协退货单。 */
    processreturn("外协退货单", "processin", "date sourceId warehouseId remark",
            "lineType sourceLineId styleId po color size quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity styleId"),
    /** 外协结算单。 */
    settle("外协结算单", "processin", "date sourceId remark",
            "lineType sourceLineId styleId po color size quantity price lineRemark",
            "date sourceId lineType sourceLineId quantity styleId price"),
    /** 物料加工单。 */
    material("物料加工单", "", "date factoryId dueDate productionId processId employeeId contractId extraFee remark",
            "lineType sourceBomId materialId spec quantity price lineRemark",
            "date factoryId dueDate lineType quantity materialId"),
    /** 加工领面料单。 */
    fabricissue("加工领面料单", "material", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec stockId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId stockId"),
    /** 加工领辅料单。 */
    accessoryissue("加工领辅料单", "material", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec stockId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId stockId"),
    /** 加工面料入库单。 */
    fabricin("加工面料入库单", "material", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec binId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId"),
    /** 加工辅料入库单。 */
    accessoryin("加工辅料入库单", "material", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec binId quantity price lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId"),
    /** 退料退回对应领料行的原批次。 */
    refund("外协退料单", "fabricpick accessorypick fabricissue accessoryissue", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec quantity lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId"),
    /** 实耗和损耗共同扣减在外量，不重复扣减仓内实存。 */
    consume("外协用料核销单", "fabricpick accessorypick fabricissue accessoryissue", "date sourceId warehouseId remark",
            "lineType sourceLineId materialId spec quantity lossQuantity lineRemark",
            "date sourceId warehouseId lineType sourceLineId quantity materialId");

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
    /** 直接上游单据类别；空串表示可独立开单。 */
    public final String source;

    /**
     * 组装单据目录。执行流程：构建资源和权限前缀 -> 校验单号与范围登记 -> 拆分可写和必填字段。
     * 未登记的单据类别在初始化阶段直接报错。
     */
    CooperationKind(String title, String source, String headers, String columns, String required) {
        this.title = title;
        this.source = source;
        // 带上游来源的入库、领料、退货与结算单均需过账。
        posting = !source.isEmpty();
        resource = "cooperation" + Character.toUpperCase(name().charAt(0)) + name().substring(1);
        permission = "cooperation:" + name() + ":";
        // 权限与单号的枚举共用同一业务标识。
        String key = "COOP_" + name().toUpperCase(Locale.ROOT);
        // 查询两个固定枚举，确保新增类别同时具备范围和编号。
        scope = DataScopeTypeEnum.valueOf(key);
        number = BizOrderTypeEnum.valueOf(key);
        // 转换为只读白名单，供表单校验及权限目录核验使用。
        this.headers = List.of(headers.split(" "));
        this.columns = List.of(columns.split(" "));
        this.required = List.of(required.split(" "));
    }

    /** 解析本枚举的直接上游白名单 -> 独立开单无上游，退料和核销按实际领料单分别鉴权。 */
    public List<CooperationKind> sources() {
        // 枚举实例全部初始化后才解析名称，禁止绑定客户端提交的来源类型。
        return source.isEmpty() ? List.of() : List.of(source.split(" ")).stream().map(CooperationKind::valueOf).toList();
    }

    /** 校验所属业务 -> 在外消耗和退回均继承原领料仓与批次。 */
    public boolean outside() {
        return this == refund || this == consume;
    }

    /** 领料判定。执行流程：比对四类领料单 -> 命中时要求核对库存批次，其余返回否。 */
    public boolean pick() {
        return this == fabricpick || this == accessorypick || this == fabricissue || this == accessoryissue;
    }

    /** 耗料判定。执行流程：匹配两类加工单 -> 命中时允许另录耗用原料，其余返回否。 */
    public boolean bom() {
        return this == process || this == material;
    }

    /** 分类限定。执行流程：按单据类别分支 -> 领料及加工入库返回指定面辅料类型，其余返回空串。 */
    public String materialType() {
        return switch (this) {
            case fabricpick, fabricissue, fabricin -> "fabric";
            case accessorypick, accessoryissue, accessoryin -> "accessory";
            default -> "";
        };
    }

    /** 转单判定。执行流程：检查过账标识和外协加工类别 -> 命中时登记转单权限，其余返回否。 */
    public boolean requiresTransfer() {
        return posting || this == process;
    }

    /** 流程动作。执行流程：根据单据的过账标识 -> 在基础动作上追加或排除过账和冲销。 */
    public List<String> transitions() {
        // 复用相同动作清单，避免开放平台和业务入口的动作不一致。
        return posting ? List.of("approve", "unapprove", "void", "delete", "post", "reverse")
                : List.of("approve", "unapprove", "void", "delete");
    }
}
