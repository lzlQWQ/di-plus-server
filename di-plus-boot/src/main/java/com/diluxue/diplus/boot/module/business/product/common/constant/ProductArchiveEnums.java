package com.diluxue.diplus.boot.module.business.product.common.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 产品技术档案与款工艺路线共享常量及业务枚举。
 *
 * <p>集中维护套装部位档案、工艺说明分类、工艺说明、尺寸部位分类、尺寸部位档案与款工艺路线
 * 6 套字段权限资源标识、42 项操作权限码、通用业务边界及状态枚举（均实现 {@link BaseEnum}），
 * 供服务层、控制器、导入导出器及测试统一引用。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
public final class ProductArchiveEnums {

    /** 字段权限资源标识：套装部位档案。 */
    public static final String RESOURCE_SUIT_PART = "productSuitPart";

    /** 字段权限资源标识：工艺说明分类。 */
    public static final String RESOURCE_CRAFT_CATEGORY = "productCraftCategory";

    /** 字段权限资源标识：工艺说明。 */
    public static final String RESOURCE_CRAFT = "productCraft";

    /** 字段权限资源标识：尺寸部位分类。 */
    public static final String RESOURCE_SIZE_PART_CATEGORY = "productSizePartCategory";

    /** 字段权限资源标识：尺寸部位档案。 */
    public static final String RESOURCE_SIZE_PART = "productSizePart";

    /** 字段权限资源标识：款工艺路线。 */
    public static final String RESOURCE_ITEM_ROUTE = "productItemRoute";

    /** 通用二值开关标记：否。 */
    public static final int FLAG_NO = 0;

    /** 通用二值开关标记：是。 */
    public static final int FLAG_YES = 1;

    /** 无虚拟根多级分类树顶级节点的父主键。 */
    public static final long ROOT_PARENT_ID = 0L;

    /** 同级调序方向：上移。 */
    public static final String DIRECTION_UP = "UP";

    /** 同级调序方向：下移。 */
    public static final String DIRECTION_DOWN = "DOWN";

    /** 尺寸部位档案新建默认计量单位。 */
    public static final String DEFAULT_SIZE_PART_UNIT = "cm";

    /** 单次批量操作（删除、启停、移动）允许的最大记录数上限。 */
    public static final int MAX_BATCH_SIZE = 200;

    /** 同步整批 Excel 导入允许的最大有效数据行数上限。 */
    public static final int MAX_IMPORT_ROWS = 1_000;

    /** 跨页全量 Excel 导出允许的最大行数上限。 */
    public static final int MAX_EXPORT_ROWS = 10_000;

    /** 尺寸值、误差与跳码值的小数保留位数。 */
    public static final int SCALE_SIZE = 4;

    /** 款工艺路线原币单价、工价与其他费用的小数保留位数。 */
    public static final int SCALE_PRICE = 4;

    /** 款工艺路线汇率字段的小数保留位数（对齐 decimal(24,10)）。 */
    public static final int SCALE_EXCHANGE_RATE = 10;

    /** 权限码：套装部位查询。 */
    public static final String PERM_SUIT_PART_QUERY = "product:suitPart:query";

    /** 权限码：套装部位新建。 */
    public static final String PERM_SUIT_PART_CREATE = "product:suitPart:create";

    /** 权限码：套装部位编辑。 */
    public static final String PERM_SUIT_PART_UPDATE = "product:suitPart:update";

    /** 权限码：套装部位删除。 */
    public static final String PERM_SUIT_PART_DELETE = "product:suitPart:delete";

    /** 权限码：套装部位导出。 */
    public static final String PERM_SUIT_PART_EXPORT = "product:suitPart:export";

    /** 权限码：套装部位变更记录查询。 */
    public static final String PERM_SUIT_PART_LOG_QUERY = "product:suitPart:logQuery";

    /** 权限码：工艺说明分类查询。 */
    public static final String PERM_CRAFT_CATEGORY_QUERY = "product:craftCategory:query";

    /** 权限码：工艺说明分类新建。 */
    public static final String PERM_CRAFT_CATEGORY_CREATE = "product:craftCategory:create";

    /** 权限码：工艺说明分类编辑。 */
    public static final String PERM_CRAFT_CATEGORY_UPDATE = "product:craftCategory:update";

    /** 权限码：工艺说明分类删除。 */
    public static final String PERM_CRAFT_CATEGORY_DELETE = "product:craftCategory:delete";

    /** 权限码：工艺说明分类排序。 */
    public static final String PERM_CRAFT_CATEGORY_SORT = "product:craftCategory:sort";

    /** 权限码：工艺说明分类移动。 */
    public static final String PERM_CRAFT_CATEGORY_MOVE = "product:craftCategory:move";

    /** 权限码：工艺说明查询。 */
    public static final String PERM_CRAFT_QUERY = "product:craft:query";

    /** 权限码：工艺说明新建。 */
    public static final String PERM_CRAFT_CREATE = "product:craft:create";

    /** 权限码：工艺说明编辑。 */
    public static final String PERM_CRAFT_UPDATE = "product:craft:update";

    /** 权限码：工艺说明删除。 */
    public static final String PERM_CRAFT_DELETE = "product:craft:delete";

    /** 权限码：工艺说明导出。 */
    public static final String PERM_CRAFT_EXPORT = "product:craft:export";

    /** 权限码：工艺说明变更记录查询。 */
    public static final String PERM_CRAFT_LOG_QUERY = "product:craft:logQuery";

    /** 权限码：尺寸部位分类查询。 */
    public static final String PERM_SIZE_PART_CATEGORY_QUERY = "product:sizePartCategory:query";

    /** 权限码：尺寸部位分类新建。 */
    public static final String PERM_SIZE_PART_CATEGORY_CREATE = "product:sizePartCategory:create";

    /** 权限码：尺寸部位分类编辑。 */
    public static final String PERM_SIZE_PART_CATEGORY_UPDATE = "product:sizePartCategory:update";

    /** 权限码：尺寸部位分类删除。 */
    public static final String PERM_SIZE_PART_CATEGORY_DELETE = "product:sizePartCategory:delete";

    /** 权限码：尺寸部位分类排序。 */
    public static final String PERM_SIZE_PART_CATEGORY_SORT = "product:sizePartCategory:sort";

    /** 权限码：尺寸部位分类移动。 */
    public static final String PERM_SIZE_PART_CATEGORY_MOVE = "product:sizePartCategory:move";

    /** 权限码：尺寸部位档案查询。 */
    public static final String PERM_SIZE_PART_QUERY = "product:sizePart:query";

    /** 权限码：尺寸部位档案新建。 */
    public static final String PERM_SIZE_PART_CREATE = "product:sizePart:create";

    /** 权限码：尺寸部位档案编辑。 */
    public static final String PERM_SIZE_PART_UPDATE = "product:sizePart:update";

    /** 权限码：尺寸部位档案删除。 */
    public static final String PERM_SIZE_PART_DELETE = "product:sizePart:delete";

    /** 权限码：尺寸部位档案启用。 */
    public static final String PERM_SIZE_PART_ENABLE = "product:sizePart:enable";

    /** 权限码：尺寸部位档案停用。 */
    public static final String PERM_SIZE_PART_DISABLE = "product:sizePart:disable";

    /** 权限码：尺寸部位档案排序。 */
    public static final String PERM_SIZE_PART_SORT = "product:sizePart:sort";

    /** 权限码：尺寸部位档案移动分类。 */
    public static final String PERM_SIZE_PART_MOVE = "product:sizePart:move";

    /** 权限码：尺寸部位档案导入。 */
    public static final String PERM_SIZE_PART_IMPORT = "product:sizePart:import";

    /** 权限码：尺寸部位档案导出。 */
    public static final String PERM_SIZE_PART_EXPORT = "product:sizePart:export";

    /** 权限码：尺寸部位档案变更记录查询。 */
    public static final String PERM_SIZE_PART_LOG_QUERY = "product:sizePart:logQuery";

    /** 权限码：款工艺路线查询。 */
    public static final String PERM_ROUTE_QUERY = "product:route:query";

    /** 权限码：款工艺路线保存。 */
    public static final String PERM_ROUTE_SAVE = "product:route:save";

    /** 权限码：款工艺路线独立删除。 */
    public static final String PERM_ROUTE_DELETE = "product:route:delete";

    /** 权限码：款工艺路线复制工艺。 */
    public static final String PERM_ROUTE_COPY = "product:route:copy";

    /** 权限码：款工艺路线审核。 */
    public static final String PERM_ROUTE_AUDIT = "product:route:audit";

    /** 权限码：款工艺路线撤消审核。 */
    public static final String PERM_ROUTE_UNAUDIT = "product:route:unaudit";

    /** 权限码：款工艺路线变更记录查询。 */
    public static final String PERM_ROUTE_LOG_QUERY = "product:route:logQuery";

    /**
     * 禁止实例化常量容器类。
     *
     * <p>执行流程：步骤一 -> 抛出 UnsupportedOperationException 防止外部误构造实例。</p>
     */
    private ProductArchiveEnums() {
        // 阻止通过反射或包内调用实例化静态常量容器
        throw new UnsupportedOperationException("常量类不允许实例化");
    }

    /**
     * 尺寸部位档案启停状态枚举（0 停用、1 启用）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum EnableStatus implements BaseEnum {

        /** 停用状态（仍占分类内编码唯一约束，不参与新业务下拉选择）。 */
        DISABLED(0, "停用"),

        /** 启用状态（尺寸部位新建默认值）。 */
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
            // 逐项匹配持久化状态编码，拦截非法状态值
            for (EnableStatus item : values()) {
                if (Objects.equals(item.value, value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 按中文展示名称查找启停状态枚举，供 Excel 导入文本转换使用。
         *
         * <p>执行流程：步骤一 -> 空文本直接返回 null -> 步骤二 -> 去除首尾空白后匹配中文名称 ->
         * 命中返回枚举项，未命中返回 null。</p>
         *
         * @param desc 状态中文文本
         * @return 匹配的启停状态枚举，未匹配返回 {@code null}
         */
        public static EnableStatus fromDesc(String desc) {
            if (desc == null) {
                return null;
            }
            // 去除导入单元格首尾空白后精确比对中文文案
            String normalized = desc.trim();
            for (EnableStatus item : values()) {
                if (item.desc.equals(normalized)) {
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
            // 解析启停枚举以输出同源中文文案
            EnableStatus item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }

    /**
     * 款工艺路线单级审核状态枚举（0 未审核、1 已审核）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Getter
    @AllArgsConstructor
    public enum RouteCheckState implements BaseEnum {

        /** 未审核状态（允许保存、删除与复制工艺）。 */
        UNCHECKED(0, "未审核"),

        /** 已审核状态（全面锁定路线保存、删除与复制，须撤消审核后解锁）。 */
        CHECKED(1, "已审核");

        /** 数据库持久化审核状态编码。 */
        private final Integer value;

        /** 审核状态中文展示名称。 */
        private final String desc;

        /**
         * 按持久化编码查找款工艺路线审核状态枚举。
         *
         * <p>执行流程：步骤一 -> 遍历枚举值逐项比对编码 -> 步骤二 -> 命中返回枚举项，未命中返回 null。</p>
         *
         * @param value 审核状态编码
         * @return 匹配的审核状态枚举，未匹配返回 {@code null}
         */
        public static RouteCheckState fromValue(Integer value) {
            // 逐项比对持久化审核编码
            for (RouteCheckState item : values()) {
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
            // 解析对应审核状态枚举返回标准中文名称
            RouteCheckState item = fromValue(value);
            return item == null ? "" : item.desc;
        }
    }
}
