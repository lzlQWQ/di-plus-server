package com.diluxue.diplus.boot.module.business.partner.supplier.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Set;

/**
 * 往来单位供应商档案业务枚举与状态常量集合。
 *
 * <p>集中维护供货类型、条码绑定方向、审核状态、附件类别及纳税信用等级白名单，
 * 供实体、请求模型、业务服务与导入导出转换统一引用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Getter
@AllArgsConstructor
public enum PartnerSupplierEnum implements BaseEnum {

    /** 供货类型：面料。 */
    FABRIC(PartnerSupplierEnum.SUPPLIER_TYPE_FABRIC, "面料"),

    /** 供货类型：辅料。 */
    ACCESSORY(PartnerSupplierEnum.SUPPLIER_TYPE_ACCESSORY, "辅料"),

    /** 供货类型：全部。 */
    ALL(PartnerSupplierEnum.SUPPLIER_TYPE_ALL, "全部");

    /** 供货类型持久化编码：1 面料。 */
    public static final int SUPPLIER_TYPE_FABRIC = 1;

    /** 供货类型持久化编码：2 辅料。 */
    public static final int SUPPLIER_TYPE_ACCESSORY = 2;

    /** 供货类型持久化编码：3 全部。 */
    public static final int SUPPLIER_TYPE_ALL = 3;

    /** 条码绑定方向编码：1 入库（开启条码未指定方向时的默认值）。 */
    public static final int BIND_TYPE_INBOUND = 1;

    /** 条码绑定方向编码：2 出库。 */
    public static final int BIND_TYPE_OUTBOUND = 2;

    /** 审核状态编码：0 未审核。 */
    public static final int AUDIT_UNCHECKED = 0;

    /** 审核状态编码：1 已审核。 */
    public static final int AUDIT_CHECKED = 1;

    /** 附件类别编码：2 供应商档案附件列表（本期固定取值）。 */
    public static final int ATTACHMENT_FILE_TYPE_FILE = 2;

    /** 列表调序方向字面量：上移。 */
    public static final String DIRECTION_UP = "up";

    /** 列表调序方向字面量：下移。 */
    public static final String DIRECTION_DOWN = "down";

    /** 供应商纳税信用评估允许的等级代码白名单。 */
    public static final Set<String> TAX_CREDIT_LEVELS = Set.of("A", "B", "C", "D", "E", "M");

    /** 供应商供货类型持久化编码。 */
    private final Integer value;

    /** 供应商供货类型中文描述。 */
    private final String desc;

    /**
     * 按整数编码解析供货类型枚举。
     *
     * <p>执行流程：步骤一 -> 传入为空直接返回 null ->
     * 步骤二 -> 遍历枚举项精确匹配持久化编码，命中返回对应枚举，否则返回 null。</p>
     *
     * @param value 数据库存储的供货类型编码
     * @return 匹配的供货类型枚举；未匹配返回 {@code null}
     */
    public static PartnerSupplierEnum fromSupplierType(Integer value) {
        if (value == null) {
            return null;
        }
        // 遍历全部供货类型枚举项进行精确值匹配
        for (PartnerSupplierEnum item : values()) {
            if (item.value.equals(value)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 按旧导入模板规则将非空供货类型文本映射为持久化编码：面料写 1，辅料写 2，其余非空写 3。
     *
     * <p>执行流程：步骤一 -> 空白输入返回 null ->
     * 步骤二 -> 精确匹配面料或辅料字面值，其余非空统一归入全部（3）。</p>
     *
     * @param rawText 导入单元格原始文本
     * @return 转换后的供货类型编码；空白时返回 {@code null}
     */
    public static Integer parseImportSupplierType(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return null;
        }
        String trimmed = rawText.trim();
        if (FABRIC.desc.equals(trimmed) || String.valueOf(SUPPLIER_TYPE_FABRIC).equals(trimmed)) {
            return SUPPLIER_TYPE_FABRIC;
        }
        if (ACCESSORY.desc.equals(trimmed) || String.valueOf(SUPPLIER_TYPE_ACCESSORY).equals(trimmed)) {
            return SUPPLIER_TYPE_ACCESSORY;
        }
        return SUPPLIER_TYPE_ALL;
    }

    /**
     * 判断供货类型编码是否在合法范围（1、2、3）内。
     *
     * <p>执行流程：步骤一 -> 调用 {@link #fromSupplierType(Integer)} 并检查是否非空。</p>
     *
     * @param value 供货类型编码
     * @return 合法返回 {@code true}
     */
    public static boolean isValidSupplierType(Integer value) {
        return fromSupplierType(value) != null;
    }

    /**
     * 判断条码绑定方向编码是否合法（1 入库或 2 出库）。
     *
     * <p>执行流程：步骤一 -> 检查取值是否等于入库或出库编码。</p>
     *
     * @param value 条码绑定方向编码
     * @return 合法返回 {@code true}
     */
    public static boolean isValidBindType(Integer value) {
        return value != null && (value == BIND_TYPE_INBOUND || value == BIND_TYPE_OUTBOUND);
    }

    /**
     * 将条码绑定方向编码转换为中文描述。
     *
     * <p>执行流程：步骤一 -> 按 1 入库、2 出库映射中文，其他返回空字符串。</p>
     *
     * @param value 条码绑定方向编码
     * @return 中文描述文本
     */
    public static String describeBindType(Integer value) {
        if (value == null) {
            return "";
        }
        if (value == BIND_TYPE_INBOUND) {
            return "入库";
        }
        if (value == BIND_TYPE_OUTBOUND) {
            return "出库";
        }
        return "";
    }

    /**
     * 将普通审核状态编码转换为中文描述。
     *
     * <p>执行流程：步骤一 -> 已审核返回“已审核”，未审核返回“未审核”，空值返回空字符串。</p>
     *
     * @param state 审核状态编码
     * @return 中文描述文本
     */
    public static String describeAuditState(Integer state) {
        if (state == null) {
            return "";
        }
        return state == AUDIT_CHECKED ? "已审核" : "未审核";
    }

    /**
     * 校验纳税信用评估代码是否属于允许等级（A、B、C、D、E、M）。
     *
     * <p>执行流程：步骤一 -> 检查非空代码是否命中允许等级白名单。</p>
     *
     * @param level 等级代码
     * @return 合法返回 {@code true}
     */
    public static boolean isValidTaxCreditEvaluation(String level) {
        return level != null && TAX_CREDIT_LEVELS.contains(level);
    }
}
