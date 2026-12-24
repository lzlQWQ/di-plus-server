package com.diluxue.diplus.boot.module.business.partner.factory.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.util.List;

/**
 * 加工厂档案业务枚举与固定业务常量。
 *
 * <p>集中维护加工厂字段权限资源标识、关联字典编码、交接点编码及手工/导入转换契约、
 * 外发模式枚举与数值精度边界，供服务层、导入器、控制器与单元测试统一引用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public final class PartnerFactoryEnum {

    /** 加工厂主档与扩展字段权限资源标识。 */
    public static final String RESOURCE_FACTORY = "partnerFactory";

    /** 加工厂生产线字段权限资源标识。 */
    public static final String RESOURCE_FACTORY_LINE = "partnerFactoryLine";

    /** 字典编码：加工类型（专管目录，由 T3 独占维护）。 */
    public static final String DICT_FACTORY_TYPE = "partner_factory_type";

    /** 字典编码：付款方式。 */
    public static final String DICT_PAY_TYPE = "partner_pay_type";

    /** 字典编码：发票类型。 */
    public static final String DICT_INVOICE_TYPE = "partner_invoice_type";

    /** 字典编码：税率。 */
    public static final String DICT_TAX_RATE = "partner_tax_rate";

    /** 字典编码：贸易条件。 */
    public static final String DICT_TRADE = "partner_trade";

    /** 字典编码：纳税类型。 */
    public static final String DICT_PAY_TAX_TYPE = "partner_pay_tax_type";

    /** 字典编码：生产单位。 */
    public static final String DICT_PRODUCE_UNIT = "partner_produce_unit";

    /** 字典编码：加工厂认证要求。 */
    public static final String DICT_CERT_REQUIRE = "partner_factory_cert_require";

    /** 字典编码：加工厂品质情况。 */
    public static final String DICT_QUALITY_REQ = "partner_factory_quality_req";

    /** 加工厂改名与修改简称所需的额外操作权限码。 */
    public static final String PERM_RENAME = "partner:factory:rename";

    /** 加工厂启用操作权限码。 */
    public static final String PERM_ENABLE = "partner:factory:enable";

    /** 加工厂停用操作权限码。 */
    public static final String PERM_DISABLE = "partner:factory:disable";

    /** 加工厂新建操作权限码。 */
    public static final String PERM_CREATE = "partner:factory:create";

    /** 加工厂编辑操作权限码。 */
    public static final String PERM_UPDATE = "partner:factory:update";

    /** 加工厂生产线新建操作权限码。 */
    public static final String PERM_LINE_CREATE = "partner:factory:lineCreate";

    /** 加工厂生成客户操作权限码（表单开关与列表批量生成共用）。 */
    public static final String PERM_GEN_CUSTOMER = "partner:factory:genCustomer";

    /** 生产效率允许的最大值（大于 0 且不超过 2）。 */
    public static final BigDecimal MAX_PRODUCE_EFFICIENCY = new BigDecimal("2");

    /** 生产效率与生产线四项工时指标允许的最大小数位数。 */
    public static final int SCALE_TWO = 2;

    /** 税率、票点、折扣率与 CPM 允许的最大小数位数。 */
    public static final int SCALE_FOUR = 4;

    /** 税率、票点与折扣率允许的最大整数位数（decimal(10,4)）。 */
    public static final int MAX_RATE_INTEGER_DIGITS = 6;

    /** CPM 允许的最大整数位数（decimal(16,4)）。 */
    public static final int MAX_CPM_INTEGER_DIGITS = 12;

    /** 生产线四项工时效率指标允许的最大整数位数（decimal(16,2)）。 */
    public static final int MAX_LINE_METRIC_INTEGER_DIGITS = 14;

    /** 单次批量操作或生产线批量提交允许的最大行数。 */
    public static final int MAX_BATCH_SIZE = 200;

    /**
     * 禁止实例化工具常量类。
     *
     * <p>执行流程：步骤一 -> 抛出 UnsupportedOperationException 防止误构造。</p>
     */
    private PartnerFactoryEnum() {
        throw new UnsupportedOperationException("常量类不允许实例化");
    }

    /**
     * 加工厂交接点枚举。
     *
     * <p>手工新建或修改仅允许选择 2（裁片加工）、4（外发加工）、7（洗水）、8（成衣外购）；
     * 1（裁床）、3（车缝）、5（尾部）仅保留用于历史回显或旧导入规则落值。</p>
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @AllArgsConstructor
    public enum HandoverPoint implements BaseEnum {

        /** 裁床（历史值或导入默认回落值，禁止手工新选）。 */
        CUT(1, "裁床", false),

        /** 裁片加工（手工可选）。 */
        CUT_PROCESSING(2, "裁片加工", true),

        /** 车缝（历史值，禁止手工新选）。 */
        SEWING(3, "车缝", false),

        /** 外发加工（手工可选）。 */
        OUTSOURCE_PROCESSING(4, "外发加工", true),

        /** 尾部（历史值，禁止手工新选）。 */
        FINISHING(5, "尾部", false),

        /** 洗水（手工可选；导入按旧 4a 规则转换为 1）。 */
        WASHING(7, "洗水", true),

        /** 成衣外购（手工可选；导入按旧 4a 规则转换为 1）。 */
        GARMENT_PURCHASE(8, "成衣外购", true);

        /** 数据库存储编码。 */
        private final Integer value;

        /** 中文显示名称。 */
        private final String desc;

        /** 是否允许在表单中手工选择。 */
        private final boolean manualSelectable;

        /**
         * 按持久化编码解析交接点枚举。
         *
         * <p>执行流程：步骤一 -> 编码为空返回 null ->
         * 步骤二 -> 遍历枚举匹配编码并返回，未命中返回 null。</p>
         *
         * @param value 数据库编码
         * @return 匹配的交接点枚举，未匹配返回 {@code null}
         */
        public static HandoverPoint fromValue(Integer value) {
            if (value == null) {
                return null;
            }
            // 按数据库存储编码精确匹配合法交接点
            for (HandoverPoint item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }

        /**
         * 判断给定交接点编码是否允许在表单中手工新选（仅限 2、4、7、8）。
         *
         * <p>执行流程：步骤一 -> 解析交接点枚举 ->
         * 步骤二 -> 存在且允许手工选择时返回 true，否则返回 false。</p>
         *
         * @param value 候选交接点编码
         * @return 允许手工选择返回 {@code true}
         */
        public static boolean isManualSelectableValue(Integer value) {
            HandoverPoint point = fromValue(value);
            return point != null && point.manualSelectable;
        }

        /**
         * 按旧系统 4a 导入契约将交接点单元格文本转换为持久化编码。
         *
         * <p>执行流程：步骤一 -> 去除首尾空白，为空时返回 null（不覆盖原值） ->
         * 步骤二 -> 裁床→1、裁片加工→2、车缝→3、外发加工→4、尾部→5，
         * 洗水、成衣外购及其他一切未识别非空文本均落为 1（裁床）。</p>
         *
         * @param rawText 导入单元格原始文本
         * @return 转换后的持久化编码；输入为空白时返回 {@code null}
         */
        public static Integer fromImportText(String rawText) {
            String normalized = StringUtils.trimToNull(rawText);
            if (normalized == null) {
                return null;
            }
            // 严格沿用旧系统 DepotService 导入映射：仅前五项映射 1-5，洗水/成衣外购及其他非空值一律落为 1
            return switch (normalized) {
                case "裁床" -> CUT.value;
                case "裁片加工" -> CUT_PROCESSING.value;
                case "车缝" -> SEWING.value;
                case "外发加工" -> OUTSOURCE_PROCESSING.value;
                case "尾部" -> FINISHING.value;
                default -> CUT.value;
            };
        }

        /**
         * 返回导入模板交接点列下拉辅助提示文字列表（前五项按 1-5 映射）。
         *
         * <p>执行流程：步骤一 -> 固定返回裁床、裁片加工、车缝、外发加工、尾部有序列表。</p>
         *
         * @return 模板辅助选项列表
         */
        public static List<String> importTemplateOptions() {
            return List.of(
                    CUT.desc,
                    CUT_PROCESSING.desc,
                    SEWING.desc,
                    OUTSOURCE_PROCESSING.desc,
                    FINISHING.desc
            );
        }
    }

    /**
     * 加工厂外发模式枚举（0 CMT、1 FOB）。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Getter
    @AllArgsConstructor
    public enum OutsourceType implements BaseEnum {

        /** 仅来料加工模式（CMT）。 */
        CMT(0, "CMT"),

        /** 包工包料模式（FOB）。 */
        FOB(1, "FOB");

        /** 数据库存储编码。 */
        private final Integer value;

        /** 外发模式展示名称。 */
        private final String desc;

        /**
         * 按持久化编码解析外发模式枚举。
         *
         * <p>执行流程：步骤一 -> 编码为空返回 null ->
         * 步骤二 -> 遍历匹配编码并返回，未命中返回 null。</p>
         *
         * @param value 数据库编码
         * @return 匹配的外发模式枚举，未匹配返回 {@code null}
         */
        public static OutsourceType fromValue(Integer value) {
            if (value == null) {
                return null;
            }
            // 按持久化数值精确匹配外发模式
            for (OutsourceType item : values()) {
                if (item.value.equals(value)) {
                    return item;
                }
            }
            return null;
        }
    }
}
