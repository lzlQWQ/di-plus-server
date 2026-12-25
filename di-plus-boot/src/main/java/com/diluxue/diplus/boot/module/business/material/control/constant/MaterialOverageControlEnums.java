package com.diluxue.diplus.boot.module.business.material.control.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 物料超数控制模块共享常量与业务枚举。
 *
 * <p>集中维护 {@code materialControl} 字段权限资源标识、9 项操作权限码、维度零值约定、
 * 批量与导入导出边界及全部业务枚举（均实现 {@link BaseEnum}），包含 12 种单据类别的
 * 面/辅料品类一致性与按供应商主体限制判定能力。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public final class MaterialOverageControlEnums {

    /** 字段权限资源标识：物料超数控制。 */
    public static final String RESOURCE_MATERIAL_CONTROL = "materialControl";

    /** 维度缺省零值：表示不按供应商、全物料兜底或按物料不指定分类。 */
    public static final long NONE_ID = 0L;

    /** 单次批量删除或审核/撤审允许的最大记录数上限。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 同步整批 Excel 导入允许的最大有效数据行数上限。 */
    public static final int MAX_IMPORT_ROWS = 1_000;

    /** 跨页全量 Excel 导出允许的最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10_000;

    /** 数量区间、超数值及超数上限的小数保留位数。 */
    public static final int SCALE_QTY = 4;

    /** 超数率（%）的小数保留位数。 */
    public static final int SCALE_RATE = 4;

    /** 面料档案在 material_item 表中的辅料标志值（0=面料）。 */
    public static final int ACCESSORY_FLAG_FABRIC = 0;

    /** 辅料档案在 material_item 表中的辅料标志值（1=辅料）。 */
    public static final int ACCESSORY_FLAG_ACCESSORY = 1;

    /** 权限码：物料超数控制查询。 */
    public static final String PERM_QUERY = "material:control:query";

    /** 权限码：物料超数控制新建。 */
    public static final String PERM_CREATE = "material:control:create";

    /** 权限码：物料超数控制编辑。 */
    public static final String PERM_UPDATE = "material:control:update";

    /** 权限码：物料超数控制删除。 */
    public static final String PERM_DELETE = "material:control:delete";

    /** 权限码：物料超数控制审核。 */
    public static final String PERM_AUDIT = "material:control:audit";

    /** 权限码：物料超数控制撤消审核。 */
    public static final String PERM_UNAUDIT = "material:control:unaudit";

    /** 权限码：物料超数控制导入。 */
    public static final String PERM_IMPORT = "material:control:import";

    /** 权限码：物料超数控制导出。 */
    public static final String PERM_EXPORT = "material:control:export";

    /** 权限码：物料超数控制变更记录查询。 */
    public static final String PERM_LOG_QUERY = "material:control:logQuery";

    /**
     * 禁止实例化常量容器类。
     *
     * <p>执行流程：步骤一 -> 抛出 UnsupportedOperationException 防止外部误构造实例。</p>
     */
    private MaterialOverageControlEnums() {
        // 阻止通过反射或包内调用实例化静态常量容器
        throw new UnsupportedOperationException("常量类不允许实例化");
    }

    /**
     * 物料超数控制主体枚举（1 供应商、2 物料）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum BillType implements BaseEnum {

        /** 按供应商维度控制（须指定有效供应商，且仅允许采购与入库类单据）。 */
        SUPPLIER(1, "供应商"),

        /** 按物料/全企业兜底维度控制（provider_id 固定为 0，支持全部 12 种单据类别）。 */
        MATERIAL(2, "物料");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 控制主体中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找控制主体枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 控制主体编码
         * @return 匹配的控制主体枚举，未匹配返回 {@code null}
         */
        public static BillType fromValue(Integer value) {
            // 逐项比对控制主体持久化编码
            for (BillType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找控制主体枚举，供 Excel 导入解析使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 控制主体中文名称
         * @return 匹配的控制主体枚举，未匹配返回 {@code null}
         */
        public static BillType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入文本首尾空白并精确匹配中文名称
            String normalized = desc.trim();
            for (BillType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将控制主体编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 控制主体编码
         * @return 控制主体中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            BillType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 物料超数控制物料维度枚举（1 按物料、2 按物料分类）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum MateType implements BaseEnum {

        /** 按物料维度（material_id 为具体物料或 0 全物料兜底，category_id 固定为 0，超数类型固定为 1）。 */
        BY_MATERIAL(1, "按物料"),

        /** 按物料分类维度（须指定具体 category_id，material_id 固定为 0，开放全部超数类型）。 */
        BY_CATEGORY(2, "按物料分类");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 物料维度中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找物料维度枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 物料维度编码
         * @return 匹配的物料维度枚举，未匹配返回 {@code null}
         */
        public static MateType fromValue(Integer value) {
            // 逐项比对物料维度持久化编码
            for (MateType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找物料维度枚举，供 Excel 导入解析使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 物料维度中文名称
         * @return 匹配的物料维度枚举，未匹配返回 {@code null}
         */
        public static MateType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入文本首尾空白并精确匹配中文名称
            String normalized = desc.trim();
            for (MateType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将物料维度编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 物料维度编码
         * @return 物料维度中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            MateType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 物料超数控制 12 种单据类别枚举（含面料/辅料品类归属与按供应商限制规则）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum DataType implements BaseEnum {

        /** 面料采购（面料类，允许供应商主体）。 */
        FABRIC_PURCHASE(1, "面料采购", false, true),

        /** 辅料采购（辅料类，允许供应商主体）。 */
        ACCESSORY_PURCHASE(2, "辅料采购", true, true),

        /** 面料入库（面料类，允许供应商主体）。 */
        FABRIC_IN(3, "面料入库", false, true),

        /** 辅料入库（辅料类，允许供应商主体）。 */
        ACCESSORY_IN(4, "辅料入库", true, true),

        /** 面料出库（面料类，禁止供应商主体）。 */
        FABRIC_OUT(5, "面料出库", false, false),

        /** 辅料出库（辅料类，禁止供应商主体）。 */
        ACCESSORY_OUT(6, "辅料出库", true, false),

        /** 外协领面料单（面料类，禁止供应商主体）。 */
        OUTSOURCE_FABRIC_PICK(7, "外协领面料单", false, false),

        /** 外协领辅料单（辅料类，禁止供应商主体）。 */
        OUTSOURCE_ACCESSORY_PICK(8, "外协领辅料单", true, false),

        /** 加工领面料（面料类，禁止供应商主体）。 */
        PROCESS_FABRIC_PICK(9, "加工领面料", false, false),

        /** 加工领辅料（辅料类，禁止供应商主体）。 */
        PROCESS_ACCESSORY_PICK(10, "加工领辅料", true, false),

        /** 加工面料入库单（面料类，允许供应商主体）。 */
        PROCESS_FABRIC_IN(11, "加工面料入库单", false, true),

        /** 加工辅料入库单（辅料类，允许供应商主体）。 */
        PROCESS_ACCESSORY_IN(12, "加工辅料入库单", true, true);

        /** 数据库持久化单据类别编码（1–12）。 */
        private final Integer value;

        /** 单据类别中文名称。 */
        private final String desc;

        /** 是否为辅料类单据（{@code true} 对应辅料，{@code false} 对应面料）。 */
        private final boolean accessory;

        /** 控制主体为供应商（{@link BillType#SUPPLIER}）时是否允许选择该单据类别。 */
        private final boolean supplierAllowed;

        /**
         * 判断当前单据类别是否为面料类单据。
         *
         * <p>执行流程：步骤一 -> 返回 accessory 标志取反结果。</p>
         *
         * @return 面料类单据返回 {@code true}
         */
        public boolean isFabric() {
            return !accessory;
        }

        /**
         * 校验指定控制主体是否允许使用当前单据类别。
         *
         * <p>执行流程：步骤一 -> 若主体为供应商则返回 supplierAllowed ->
         * 步骤二 -> 若主体为物料则返回 true，其余非法主体返回 false。</p>
         *
         * @param billType 控制主体编码
         * @return 允许使用返回 {@code true}
         */
        public boolean supportsBillType(Integer billType) {
            // 供应商主体禁用出库与领料类单据（5–10），物料主体支持全部 12 类单据
            if (BillType.SUPPLIER.equalsValue(billType)) {
                return supplierAllowed;
            }
            return BillType.MATERIAL.equalsValue(billType);
        }

        /**
         * 校验目标面辅料档案的辅料标志是否与当前单据类别品类一致。
         *
         * <p>执行流程：步骤一 -> 辅料类单据要求 accessoryFlag=1，面料类单据要求 accessoryFlag=0。</p>
         *
         * @param accessoryFlag 面辅料表 {@code accessory_flag} 字段值（0 面料 / 1 辅料）
         * @return 品类一致返回 {@code true}
         */
        public boolean matchesAccessoryFlag(Integer accessoryFlag) {
            // 精确比对目标面辅料品类标志，防止面料单据绑定辅料或反向错绑
            int expectedFlag = accessory ? ACCESSORY_FLAG_ACCESSORY : ACCESSORY_FLAG_FABRIC;
            return Objects.equals(expectedFlag, accessoryFlag);
        }

        /**
         * 按持久化编码查找单据类别枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 单据类别编码
         * @return 匹配的单据类别枚举，未匹配返回 {@code null}
         */
        public static DataType fromValue(Integer value) {
            // 仅接受 1–12 合法单据类别编码
            for (DataType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找单据类别枚举，供 Excel 导入文本转换使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 单据类别中文名称
         * @return 匹配的单据类别枚举，未匹配返回 {@code null}
         */
        public static DataType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入单元格首尾空白并精确匹配中文名称
            String normalized = desc.trim();
            for (DataType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将单据类别编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 单据类别编码
         * @return 单据类别中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            DataType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 物料超数类型枚举（1 按明细数量、2 按分类合计、3 按明细汇总）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum SuperNumberType implements BaseEnum {

        /** 按明细数量（按物料维度固定取值）。 */
        BY_DETAIL_QTY(1, "按明细数量"),

        /** 按分类合计（仅按物料分类维度可用）。 */
        BY_CATEGORY_TOTAL(2, "按分类合计"),

        /** 按明细汇总（仅按物料分类维度可用）。 */
        BY_DETAIL_SUMMARY(3, "按明细汇总");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 超数类型中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找超数类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 超数类型编码
         * @return 匹配的超数类型枚举，未匹配返回 {@code null}
         */
        public static SuperNumberType fromValue(Integer value) {
            // 逐项比对超数类型持久化编码
            for (SuperNumberType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找超数类型枚举，供 Excel 导入解析使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 超数类型中文名称
         * @return 匹配的超数类型枚举，未匹配返回 {@code null}
         */
        public static SuperNumberType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入文本首尾空白并精确匹配中文名称
            String normalized = desc.trim();
            for (SuperNumberType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将超数类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 超数类型编码
         * @return 超数类型中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            SuperNumberType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 物料超数控制方式枚举（1 物料数量、2 比例、3 订单数量）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum ControlType implements BaseEnum {

        /** 按物料数量控制（仅填超数值 overQty，清空超数率 overRate）。 */
        MATERIAL_QTY(1, "物料数量"),

        /** 按比例控制（仅填超数率 overRate，清空超数值 overQty）。 */
        RATIO(2, "比例"),

        /** 按订单数量比例控制（仅填超数率 overRate，清空超数值 overQty）。 */
        ORDER_QTY(3, "订单数量");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 控制方式中文名称。 */
        private final String desc;

        /**
         * 判断当前控制方式是否使用固定超数值（{@code overQty}）。
         *
         * <p>执行流程：步骤一 -> 仅当控制方式为 MATERIAL_QTY 时返回 true。</p>
         *
         * @return 使用超数值返回 {@code true}
         */
        public boolean usesOverQty() {
            return this == MATERIAL_QTY;
        }

        /**
         * 判断当前控制方式是否使用百分比超数率（{@code overRate}）。
         *
         * <p>执行流程：步骤一 -> 控制方式为 RATIO 或 ORDER_QTY 时返回 true。</p>
         *
         * @return 使用超数率返回 {@code true}
         */
        public boolean usesOverRate() {
            return this == RATIO || this == ORDER_QTY;
        }

        /**
         * 按持久化编码查找控制方式枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 控制方式编码
         * @return 匹配的控制方式枚举，未匹配返回 {@code null}
         */
        public static ControlType fromValue(Integer value) {
            // 逐项比对控制方式持久化编码
            for (ControlType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找控制方式枚举，供 Excel 导入解析使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 控制方式中文名称
         * @return 匹配的控制方式枚举，未匹配返回 {@code null}
         */
        public static ControlType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入文本首尾空白并精确匹配中文名称
            String normalized = desc.trim();
            for (ControlType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将控制方式编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 控制方式编码
         * @return 控制方式中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            ControlType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 物料超数控制单级审核状态枚举（0 待审核、1 已审核）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum CheckState implements BaseEnum {

        /** 待审核状态（允许编辑与删除，下游单据不生效）。 */
        PENDING(0, "待审核"),

        /** 已审核状态（锁定禁止编辑与删除，下游单据匹配校验生效）。 */
        APPROVED(1, "已审核");

        /** 数据库持久化审核编码。 */
        private final Integer value;

        /** 审核状态中文展示名称。 */
        private final String desc;

        /**
         * 按持久化编码查找审核状态枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 审核状态编码
         * @return 匹配的审核状态枚举，未匹配返回 {@code null}
         */
        public static CheckState fromValue(Integer value) {
            // 逐项比对审核状态持久化编码
            for (CheckState item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将审核状态编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 审核状态编码
         * @return 审核状态中文描述
         */
        public static String describe(Integer value) {
            // 解析枚举输出同源中文名称
            CheckState item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }
}
