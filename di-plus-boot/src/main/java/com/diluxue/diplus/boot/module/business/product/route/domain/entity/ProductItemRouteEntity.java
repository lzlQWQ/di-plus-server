package com.diluxue.diplus.boot.module.business.product.route.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 款工艺路线明细行持久化实体，映射 {@code product_item_route} 表。
 *
 * <p>同一款号下未删除路线由生成列 {@code active_route_key} 兜底五元组
 * {@code (item_id, sub_item_id, outsource_id, part_id, pattern_code)} 唯一；
 * 成衣款色集合与 4 类受保护文件 ID 集合均通过精确泛型 {@link LongJsonListTypeHandler} 读写。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "product_item_route", autoResultMap = true)
public class ProductItemRouteEntity extends BaseEntity {

    /** 工艺路线主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属款号 ID（关联 {@code product_item.id}）。 */
    @SerializeAsString
    private Long itemId;

    /** 套装子款号 ID（仅套装款允许填写，非套装为空）。 */
    @SerializeAsString
    private Long subItemId;

    /** 外发工序 ID（必填，关联 {@code process_outsource.id}）。 */
    @SerializeAsString
    private Long outsourceId;

    /** 加工厂 ID（关联 {@code partner_factory.id} / {@code partner_archive.id}）。 */
    @SerializeAsString
    private Long factoryId;

    /** 工序部位 ID（关联 {@code process_part.id}）。 */
    @SerializeAsString
    private Long partId;

    /** 花型编码（非空默认空串，参与同款五元组唯一键）。 */
    private String patternCode;

    /** 花型名称（非空默认空串）。 */
    private String patternName;

    /** 币种 ID（关联 {@code basic_currency.id}）。 */
    @SerializeAsString
    private Long currencyId;

    /** 汇率（非负高精度数值，对齐数据库 {@code decimal(24,10) unsigned}）。 */
    private BigDecimal exchangeRate;

    /** 原币单价（非负数值，最多 4 位小数）。 */
    private BigDecimal originalPrice;

    /** 本币工价（非负数值，最多 4 位小数）。 */
    private BigDecimal price;

    /** 其他费用（非负数值，最多 4 位小数）。 */
    private BigDecimal otherCost;

    /** 成衣颜色（本款 {@code product_item_color.id} 有序 JSON 数组）。 */
    @SerializeElementsAsString
    @TableField(value = "color_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> colorIds;

    /** 工艺说明（非空默认空串）。 */
    private String craftRemark;

    /** 备注（非空默认空串）。 */
    private String remark;

    /** 受保护工艺图文件 ID 有序 JSON 数组。 */
    @SerializeElementsAsString
    @TableField(value = "image_file_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> imageFileIds;

    /** 受保护颜色图示文件 ID 有序 JSON 数组。 */
    @SerializeElementsAsString
    @TableField(value = "color_image_file_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> colorImageFileIds;

    /** 受保护位置图文件 ID 有序 JSON 数组。 */
    @SerializeElementsAsString
    @TableField(value = "position_image_file_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> positionImageFileIds;

    /** 受保护附件文件 ID 有序 JSON 数组。 */
    @SerializeElementsAsString
    @TableField(value = "attachment_file_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> attachmentFileIds;

    /** 款内排序序号（非负整数，升序展示）。 */
    private Integer sortOrder;

    /** 数据库生成列：同款有效五元组唯一键（只读不写）。 */
    @TableField(value = "active_route_key", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeRouteKey;

    /** 行乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除标记（0 有效、1 已删除）。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
