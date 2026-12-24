package com.diluxue.diplus.boot.module.business.process.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 工序档案领域业务枚举与共享常量。
 *
 * <p>集中维护工序组、工序分类、工序档案、部位档案与外发工序 5 套字段权限资源标识、
 * 操作权限码、通用业务边界及全部业务枚举（均实现 {@link BaseEnum}，严格不含洗水枚举项），
 * 供服务层、控制器、导入导出器及单元测试统一引用。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public final class ProcessEnums {

    /** 字段权限资源标识：工序组档案。 */
    public static final String RESOURCE_PROCESS_GROUP = "processGroup";

    /** 字段权限资源标识：工序分类。 */
    public static final String RESOURCE_PROCESS_CATEGORY = "processCategory";

    /** 字段权限资源标识：工序档案。 */
    public static final String RESOURCE_PROCESS_OPERATION = "processOperation";

    /** 字段权限资源标识：部位档案。 */
    public static final String RESOURCE_PROCESS_PART = "processPart";

    /** 字段权限资源标识：外发工序。 */
    public static final String RESOURCE_PROCESS_OUTSOURCE = "processOutsource";

    /** 跨模块复用字典编码：加工厂分类（复用往来单位专管字典）。 */
    public static final String DICT_PARTNER_FACTORY_TYPE = "partner_factory_type";

    /** 通用二值开关标记：否。 */
    public static final int FLAG_NO = 0;

    /** 通用二值开关标记：是。 */
    public static final int FLAG_YES = 1;

    /** 无虚拟根多级树顶级节点的父节点持久化主键。 */
    public static final long ROOT_PARENT_ID = 0L;

    /** 列表或树同级调序方向：上移。 */
    public static final String DIRECTION_UP = "UP";

    /** 列表或树同级调序方向：下移。 */
    public static final String DIRECTION_DOWN = "DOWN";

    /** 工序档案导出范围：按当前选中分类及筛选导出。 */
    public static final String EXPORT_SCOPE_CURRENT = "CURRENT";

    /** 工序档案导出范围：忽略左侧分类筛选全量导出。 */
    public static final String EXPORT_SCOPE_ALL = "ALL";

    /** 单次批量操作（删除、启停、审核、移动、前置工序生成）最大记录数上限。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 同步整批 Excel 导入允许的最大有效数据行数上限。 */
    public static final int MAX_IMPORT_ROWS = 1_000;

    /** 跨页全量 Excel 导出允许的最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10_000;

    /** 工序单价计算及单价类字段的小数保留位数。 */
    public static final int SCALE_PRICE = 4;

    /** 打单价及止口字段的小数保留位数。 */
    public static final int SCALE_DOZEN_PRICE = 2;

    /** 工时字段的小数保留位数。 */
    public static final int SCALE_WORK_HOURS = 6;

    /** 权限码：工序组查询。 */
    public static final String PERM_GROUP_QUERY = "process:group:query";

    /** 权限码：工序组新建。 */
    public static final String PERM_GROUP_CREATE = "process:group:create";

    /** 权限码：工序组编辑。 */
    public static final String PERM_GROUP_UPDATE = "process:group:update";

    /** 权限码：工序组删除。 */
    public static final String PERM_GROUP_DELETE = "process:group:delete";

    /** 权限码：工序组排序。 */
    public static final String PERM_GROUP_SORT = "process:group:sort";

    /** 权限码：工序组导出。 */
    public static final String PERM_GROUP_EXPORT = "process:group:export";

    /** 权限码：工序组变更记录查询。 */
    public static final String PERM_GROUP_LOG_QUERY = "process:group:logQuery";

    /** 权限码：工序分类查询。 */
    public static final String PERM_CATEGORY_QUERY = "process:category:query";

    /** 权限码：工序分类新建。 */
    public static final String PERM_CATEGORY_CREATE = "process:category:create";

    /** 权限码：工序分类编辑。 */
    public static final String PERM_CATEGORY_UPDATE = "process:category:update";

    /** 权限码：工序分类删除。 */
    public static final String PERM_CATEGORY_DELETE = "process:category:delete";

    /** 权限码：工序分类排序。 */
    public static final String PERM_CATEGORY_SORT = "process:category:sort";

    /** 权限码：工序分类移动。 */
    public static final String PERM_CATEGORY_MOVE = "process:category:move";

    /** 权限码：工序档案查询。 */
    public static final String PERM_OPERATION_QUERY = "process:operation:query";

    /** 权限码：工序档案新建（兼管复制新建）。 */
    public static final String PERM_OPERATION_CREATE = "process:operation:create";

    /** 权限码：工序档案编辑。 */
    public static final String PERM_OPERATION_UPDATE = "process:operation:update";

    /** 权限码：工序档案删除。 */
    public static final String PERM_OPERATION_DELETE = "process:operation:delete";

    /** 权限码：工序档案启用。 */
    public static final String PERM_OPERATION_ENABLE = "process:operation:enable";

    /** 权限码：工序档案停用。 */
    public static final String PERM_OPERATION_DISABLE = "process:operation:disable";

    /** 权限码：工序档案审核。 */
    public static final String PERM_OPERATION_AUDIT = "process:operation:audit";

    /** 权限码：工序档案撤销审核。 */
    public static final String PERM_OPERATION_UNAUDIT = "process:operation:unaudit";

    /** 权限码：工序档案排序。 */
    public static final String PERM_OPERATION_SORT = "process:operation:sort";

    /** 权限码：工序档案移动分类。 */
    public static final String PERM_OPERATION_MOVE = "process:operation:move";

    /** 权限码：工序档案前置工序生成。 */
    public static final String PERM_OPERATION_GENERATE_PRE = "process:operation:generatePre";

    /** 权限码：工序档案导入。 */
    public static final String PERM_OPERATION_IMPORT = "process:operation:import";

    /** 权限码：工序档案导出。 */
    public static final String PERM_OPERATION_EXPORT = "process:operation:export";

    /** 权限码：工序档案变更记录查询。 */
    public static final String PERM_OPERATION_LOG_QUERY = "process:operation:logQuery";

    /** 权限码：外发工序查询。 */
    public static final String PERM_OUTSOURCE_QUERY = "process:outsource:query";

    /** 权限码：外发工序新建。 */
    public static final String PERM_OUTSOURCE_CREATE = "process:outsource:create";

    /** 权限码：外发工序编辑（兼管列表行内 4 项开关更新）。 */
    public static final String PERM_OUTSOURCE_UPDATE = "process:outsource:update";

    /** 权限码：外发工序删除。 */
    public static final String PERM_OUTSOURCE_DELETE = "process:outsource:delete";

    /** 权限码：外发工序导出。 */
    public static final String PERM_OUTSOURCE_EXPORT = "process:outsource:export";

    /** 权限码：外发工序变更记录查询。 */
    public static final String PERM_OUTSOURCE_LOG_QUERY = "process:outsource:logQuery";

    /** 权限码：部位档案查询。 */
    public static final String PERM_PART_QUERY = "process:part:query";

    /** 权限码：部位档案新建。 */
    public static final String PERM_PART_CREATE = "process:part:create";

    /** 权限码：部位档案编辑。 */
    public static final String PERM_PART_UPDATE = "process:part:update";

    /** 权限码：部位档案删除。 */
    public static final String PERM_PART_DELETE = "process:part:delete";

    /** 权限码：部位档案启用。 */
    public static final String PERM_PART_ENABLE = "process:part:enable";

    /** 权限码：部位档案停用。 */
    public static final String PERM_PART_DISABLE = "process:part:disable";

    /** 权限码：部位档案排序。 */
    public static final String PERM_PART_SORT = "process:part:sort";

    /** 权限码：部位档案移动。 */
    public static final String PERM_PART_MOVE = "process:part:move";

    /** 权限码：部位档案导入。 */
    public static final String PERM_PART_IMPORT = "process:part:import";

    /** 权限码：部位档案导出。 */
    public static final String PERM_PART_EXPORT = "process:part:export";

    /** 权限码：部位档案变更记录查询。 */
    public static final String PERM_PART_LOG_QUERY = "process:part:logQuery";

    /**
     * 禁止实例化常量容器类。
     *
     * <p>执行流程：步骤一 -> 抛出 UnsupportedOperationException 防止外部误构造实例。</p>
     */
    private ProcessEnums() {
        // 阻止通过反射或包内调用实例化静态常量容器
        throw new UnsupportedOperationException("常量类不允许实例化");
    }

    /**
     * 工序领域启停状态枚举（适用于工序档案、部位档案与外发工序；工序组不设启停状态）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum EnableStatus implements BaseEnum {

        /** 停用状态（仍占唯一约束，不可被新业务关联选择）。 */
        DISABLED(0, "停用"),

        /** 启用状态（新建档案默认状态）。 */
        ENABLED(1, "启用");

        /** 数据库持久化状态编码。 */
        private final Integer value;

        /** 状态中文展示名称。 */
        private final String desc;

        /**
         * 按持久化编码查找启停状态枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 状态编码
         * @return 匹配的启停状态枚举，未匹配返回 {@code null}
         */
        public static EnableStatus fromValue(Integer value) {
            // 逐项匹配持久化状态编码，避免越界状态码落库
            for (EnableStatus item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将启停状态编码转换为中文描述，供导出与审计差异展示使用。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 状态编码
         * @return 状态中文描述
         */
        public static String describe(Integer value) {
            // 解析对应启停枚举以保证文案与定义同源
            EnableStatus item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序档案单级审核状态枚举。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum CheckState implements BaseEnum {

        /** 未审核状态（允许编辑、删除、调序、移动分类与导入覆盖）。 */
        UNCHECKED(0, "未审核"),

        /** 已审核状态（强制锁定编辑、删除、调序、移动分类、前置工序生成及导入覆盖）。 */
        CHECKED(1, "已审核");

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
            // 逐项匹配审核状态编码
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
            // 解析对应审核状态枚举以输出标准文案
            CheckState item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序组类型枚举（1 裁剪、2 车缝、3 尾部；严格不含洗水）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum GroupType implements BaseEnum {

        /** 裁剪工序组。 */
        CUTTING(1, "裁剪"),

        /** 车缝工序组。 */
        SEWING(2, "车缝"),

        /** 尾部工序组。 */
        FINISHING(3, "尾部");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 工序组类型中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找工序组类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 工序组类型编码
         * @return 匹配的工序组类型枚举，未匹配返回 {@code null}
         */
        public static GroupType fromValue(Integer value) {
            // 仅接受 1/2/3 三项合法工序组类型，排除洗水等未启用取值
            for (GroupType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将工序组类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 工序组类型编码
         * @return 工序组类型中文描述
         */
        public static String describe(Integer value) {
            // 按持久化编码定位标准工序组类型文案
            GroupType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序组物流点枚举（0–5）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum LogisticsPoint implements BaseEnum {

        /** 模板物流点。 */
        TEMPLATE(0, "模板"),

        /** 零部件物流点。 */
        COMPONENT(1, "零部件"),

        /** 充绒物流点。 */
        DOWN_FILLING(2, "充绒"),

        /** 无线外物流点。 */
        OFFLINE_FREE(3, "无线外"),

        /** 压标物流点。 */
        HEAT_SEAL(4, "压标"),

        /** 组装物流点。 */
        ASSEMBLY(5, "组装");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 物流点中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找物流点枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 物流点编码
         * @return 匹配的物流点枚举，未匹配返回 {@code null}
         */
        public static LogisticsPoint fromValue(Integer value) {
            // 逐项匹配 0~5 合法物流点编码
            for (LogisticsPoint item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将物流点编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 物流点编码
         * @return 物流点中文描述
         */
        public static String describe(Integer value) {
            // 解析对应物流点枚举返回统一中文名称
            LogisticsPoint item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序档案工价录入方式枚举（默认 1 录入单价）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum InputPriceType implements BaseEnum {

        /** 按单价调整幅度录入。 */
        PRICE_ADJUST_AMOUNT(0, "单价调整幅度"),

        /** 直接录入单价（新建工序默认值）。 */
        INPUT_UNIT_PRICE(1, "录入单价"),

        /** 按单价调整比例录入。 */
        PRICE_ADJUST_RATIO(2, "单价调整比例"),

        /** 按倍率录入。 */
        MULTIPLIER(3, "倍率");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 工价录入方式中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找工价录入方式枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 工价录入方式编码
         * @return 匹配的工价录入方式枚举，未匹配返回 {@code null}
         */
        public static InputPriceType fromValue(Integer value) {
            // 逐项匹配 0~3 工价录入方式编码
            for (InputPriceType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将工价录入方式编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 工价录入方式编码
         * @return 工价录入方式中文描述
         */
        public static String describe(Integer value) {
            // 解析对应工价录入方式枚举返回统一中文名称
            InputPriceType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序档案交接点枚举（3 车缝、4 外发加工、5 尾部）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum OperationSendType implements BaseEnum {

        /** 车缝交接点。 */
        SEWING(3, "车缝"),

        /** 外发加工交接点。 */
        OUTSOURCE_PROCESSING(4, "外发加工"),

        /** 尾部交接点。 */
        FINISHING(5, "尾部");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 交接点中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找工序交接点枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 工序交接点编码
         * @return 匹配的工序交接点枚举，未匹配返回 {@code null}
         */
        public static OperationSendType fromValue(Integer value) {
            // 仅允许工序档案规定的 3/4/5 三项交接点
            for (OperationSendType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将工序交接点编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 工序交接点编码
         * @return 工序交接点中文描述
         */
        public static String describe(Integer value) {
            // 解析对应工序交接点枚举输出标准文案
            OperationSendType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序档案分组完工枚举（zj 专机、zt 整烫、wc 尾查、bz 包装）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum GroupCompletion implements BaseEnum {

        /** 专机分组完工。 */
        SPECIAL_MACHINE("zj", "专机"),

        /** 整烫分组完工。 */
        IRONING("zt", "整烫"),

        /** 尾查分组完工。 */
        FINAL_INSPECTION("wc", "尾查"),

        /** 包装分组完工。 */
        PACKAGING("bz", "包装");

        /** 数据库持久化编码。 */
        private final String value;

        /** 分组完工中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找分组完工枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 分组完工编码
         * @return 匹配的分组完工枚举，未匹配返回 {@code null}
         */
        public static GroupCompletion fromValue(String value) {
            // 精确匹配小写双字母分组完工编码
            for (GroupCompletion item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将分组完工编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 分组完工编码
         * @return 分组完工中文描述
         */
        public static String describe(String value) {
            // 解析对应分组完工枚举输出统一名称
            GroupCompletion item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 工序档案数量来源枚举（0 版单裤筒数量）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum QtySource implements BaseEnum {

        /** 版单裤筒数量。 */
        PATTERN_TROUSER_QTY(0, "版单裤筒数量");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 数量来源中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找数量来源枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 数量来源编码
         * @return 匹配的数量来源枚举，未匹配返回 {@code null}
         */
        public static QtySource fromValue(Integer value) {
            // 精确匹配已启用的数量来源编码
            for (QtySource item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将数量来源编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 数量来源编码
         * @return 数量来源中文描述
         */
        public static String describe(Integer value) {
            // 解析数量来源枚举输出标准中文名称
            QtySource item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 部位档案固定部位类型枚举（1 裁床部位、2 工序部位、3 来料部位、5 整件部位；不复刻 4 冲裁部位）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum PartType implements BaseEnum {

        /** 裁床部位。 */
        CUTTING_PART(1, "裁床部位"),

        /** 工序部位。 */
        OPERATION_PART(2, "工序部位"),

        /** 来料部位。 */
        INCOMING_PART(3, "来料部位"),

        /** 整件部位（旧系统生产亦称整合部位）。 */
        WHOLE_GARMENT_PART(5, "整件部位");

        /** 数据库持久化部位类型编码。 */
        private final Integer value;

        /** 部位类型中文展示名称。 */
        private final String desc;

        /**
         * 按持久化编码查找部位类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 部位类型编码
         * @return 匹配的部位类型枚举，未匹配返回 {@code null}
         */
        public static PartType fromValue(Integer value) {
            // 仅允许 1/2/3/5 四种持久化部位类型，拒绝虚拟页签编码 4
            for (PartType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文名称查找部位类型枚举（供 Excel 导入文本解析使用，兼容“整合部位”别名）。
         *
         * <p>执行流程：步骤一 -> 文本为空返回 null -> 步骤二 -> 去除首尾空白后优先匹配标准中文名 ->
         * 兼容旧系统“整合部位”别名映射至 WHOLE_GARMENT_PART -> 未命中返回 null。</p>
         *
         * @param desc 部位类型中文文本
         * @return 匹配的部位类型枚举，未匹配返回 {@code null}
         */
        public static PartType fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除首尾空白，避免导入表格前后空格导致匹配失败
            String normalized = desc.trim();
            for (PartType item : values()) {
                if (item.desc.equals(normalized)) {
                    return item;
                }
            }
            // 兼容旧系统生产界面“整合部位”叫法，统一落为整件部位
            if ("整合部位".equals(normalized)) {
                return WHOLE_GARMENT_PART;
            }
            return null;
        }

        /**
         * 将部位类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 部位类型编码
         * @return 部位类型中文描述
         */
        public static String describe(Integer value) {
            // 解析部位类型枚举返回统一中文名称
            PartType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 部位档案部位标识枚举（1 数码印、2 素片）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum PartIdentification implements BaseEnum {

        /** 数码印部位标识。 */
        DIGITAL_PRINT(1, "数码印"),

        /** 素片部位标识。 */
        PLAIN_FABRIC(2, "素片");

        /** 数据库持久化编码。 */
        private final Integer value;

        /** 部位标识中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找部位标识枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 部位标识编码
         * @return 匹配的部位标识枚举，未匹配返回 {@code null}
         */
        public static PartIdentification fromValue(Integer value) {
            // 精确匹配 1/2 合法部位标识编码
            for (PartIdentification item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将部位标识编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 部位标识编码
         * @return 部位标识中文描述
         */
        public static String describe(Integer value) {
            // 解析部位标识枚举返回统一中文名称
            PartIdentification item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 外发工序固定加工类型枚举（2 裁片加工、4 外发加工、6 面料加工）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum OutsourceType implements BaseEnum {

        /** 裁片加工（交接点默认 2）。 */
        CUT_PIECE(2, "裁片加工"),

        /** 外发加工（交接点必填，且开放“是否外厂裁剪”行内开关）。 */
        OUTSOURCE(4, "外发加工"),

        /** 面料加工（交接点固定 6 不可改）。 */
        FABRIC(6, "面料加工");

        /** 数据库持久化加工类型编码。 */
        private final Integer value;

        /** 加工类型中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找外发工序加工类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 加工类型编码
         * @return 匹配的加工类型枚举，未匹配返回 {@code null}
         */
        public static OutsourceType fromValue(Integer value) {
            // 仅允许 2/4/6 三种固定外发加工类型
            for (OutsourceType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将外发加工类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 加工类型编码
         * @return 加工类型中文描述
         */
        public static String describe(Integer value) {
            // 解析外发加工类型枚举返回统一名称
            OutsourceType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 外发工序交接点枚举（1 裁床、2 裁片加工、3 车缝、4 外发加工、5 尾部、6 面料加工；严格不含洗水）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum OutsourceSendType implements BaseEnum {

        /** 裁床。 */
        CUTTING(1, "裁床"),

        /** 裁片加工（裁片加工类型默认交接点）。 */
        CUT_PIECE(2, "裁片加工"),

        /** 车缝。 */
        SEWING(3, "车缝"),

        /** 外发加工。 */
        OUTSOURCE(4, "外发加工"),

        /** 尾部。 */
        FINISHING(5, "尾部"),

        /** 面料加工（面料加工类型固定交接点）。 */
        FABRIC(6, "面料加工");

        /** 数据库持久化交接点编码。 */
        private final Integer value;

        /** 交接点中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找外发工序交接点枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 交接点编码
         * @return 匹配的交接点枚举，未匹配返回 {@code null}
         */
        public static OutsourceSendType fromValue(Integer value) {
            // 仅允许 1~6 六项交接点，明确排除未启用的洗水枚举项
            for (OutsourceSendType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将外发工序交接点编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 交接点编码
         * @return 交接点中文描述
         */
        public static String describe(Integer value) {
            // 解析外发工序交接点枚举返回统一中文名称
            OutsourceSendType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 外发工序业务类型枚举（1–6）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum OutsourceBusinessType implements BaseEnum {

        /** 印花。 */
        PRINTING(1, "印花"),

        /** 绣花。 */
        EMBROIDERY(2, "绣花"),

        /** 水洗。 */
        WASHING(3, "水洗"),

        /** 特殊工艺（仅该类型允许选择特殊工艺类型）。 */
        SPECIAL_PROCESS(4, "特殊工艺"),

        /** 生成生产订单。 */
        GEN_PRODUCTION_ORDER(5, "生成生产订单"),

        /** 生成面料生产订单。 */
        GEN_FABRIC_PRODUCTION_ORDER(6, "生成面料生产订单");

        /** 数据库持久化业务类型编码。 */
        private final Integer value;

        /** 业务类型中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找外发工序业务类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 业务类型编码
         * @return 匹配的业务类型枚举，未匹配返回 {@code null}
         */
        public static OutsourceBusinessType fromValue(Integer value) {
            // 逐项匹配 1~6 合法外发业务类型
            for (OutsourceBusinessType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将外发工序业务类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 业务类型编码
         * @return 业务类型中文描述
         */
        public static String describe(Integer value) {
            // 解析业务类型枚举返回统一中文名称
            OutsourceBusinessType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 外发工序特殊工艺类型枚举（仅当业务类型为 4 特殊工艺时允许维护）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum SpecialProcessType implements BaseEnum {

        /** 印花档案。 */
        PRINTING_ARCHIVE(1, "印花档案"),

        /** 绣花档案。 */
        EMBROIDERY_ARCHIVE(2, "绣花档案"),

        /** 水洗档案。 */
        WASHING_ARCHIVE(3, "水洗档案"),

        /** 其他加工档案。 */
        OTHER_PROCESSING_ARCHIVE(4, "其他加工档案");

        /** 数据库持久化特殊工艺类型编码。 */
        private final Integer value;

        /** 特殊工艺类型中文名称。 */
        private final String desc;

        /**
         * 按持久化编码查找特殊工艺类型枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 特殊工艺类型编码
         * @return 匹配的特殊工艺类型枚举，未匹配返回 {@code null}
         */
        public static SpecialProcessType fromValue(Integer value) {
            // 逐项匹配 1~4 合法特殊工艺类型
            for (SpecialProcessType item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 将特殊工艺类型编码转换为中文描述。
         *
         * <p>执行流程：步骤一 -> 按编码解析枚举项 -> 步骤二 -> 命中返回中文名称，未命中返回空串。</p>
         *
         * @param value 特殊工艺类型编码
         * @return 特殊工艺类型中文描述
         */
        public static String describe(Integer value) {
            // 解析特殊工艺类型枚举返回统一中文名称
            SpecialProcessType item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 外发工序列表行内快捷开关白名单字段枚举。
     *
     * <p>用于 {@code PUT /admin/process/outsource/switch} 接口校验目标字段合法性、
     * 字段权限修改权及加工类型边界（{@code isOutsourceCut} 仅外发加工类型可用）。</p>
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum OutsourceSwitchField implements BaseEnum {

        /** 启停状态（全加工类型开放）。 */
        STATUS("status", "是否启用", false),

        /** 是否整件缝制（全加工类型开放）。 */
        IS_WHOLE_SEW("isWholeSew", "是否整件缝制", false),

        /** 是否扫码入库时过滤（全加工类型开放）。 */
        IS_SCAN_IN_FILTER("isScanInFilter", "是否扫码入库时过滤", false),

        /** 是否外厂裁剪（仅外发加工 outsourceType = 4 开放）。 */
        IS_OUTSOURCE_CUT("isOutsourceCut", "是否外厂裁剪", true);

        /** 接口入参与字段权限注册使用的 Java 字段名。 */
        private final String value;

        /** 行内开关中文名称。 */
        private final String desc;

        /** 是否仅限外发加工（outsourceType = 4）使用。 */
        private final boolean outsourceOnly;

        /**
         * 按白名单字段名查找行内开关枚举。
         *
         * <p>执行流程：步骤一 -> 遍历白名单枚举项逐项比对字段名 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param field 目标开关字段名
         * @return 匹配的白名单开关枚举，未匹配返回 {@code null}
         */
        public static OutsourceSwitchField fromValue(String field) {
            // 仅允许四项白名单字段参与行内快捷开关更新
            for (OutsourceSwitchField item : values()) {
                if (Objects.equals(item.value, field)) {
                    return item;
                }
            }
            return null;
        }
    }
}
