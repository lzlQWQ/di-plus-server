package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductProductionTypeEnum;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款号主档持久化实体。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item")
public class ProductItemEntity extends BaseEntity {

    /** 主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属套装款号 ID，仅内建子款填写。 */
    @SerializeAsString
    private Long ownerSetId;

    /** 款号。 */
    private String code;

    /** 当前款号是否由服务端发号。授权人工更正后由服务端置为否。 */
    private Boolean autoCode;

    /** 款名。 */
    private String name;

    /** 英文名。 */
    private String nameEn;

    /** 繁体中文名。 */
    private String nameTw;

    /** 越南语名。 */
    private String nameVi;

    /** 日文名。 */
    private String nameJa;

    /** 套装标记。 */
    private Boolean setFlag;

    /** 品牌分规格标记。 */
    private Boolean splitBrandFlag;

    /** 款号分类 ID。 */
    @SerializeAsString
    private Long categoryId;

    /** 款式风格 ID。 */
    @SerializeAsString
    private Long styleId;

    /** 设计款号。 */
    private String designNo;

    /** 设计师。 */
    private String designer;

    /** 设计说明。 */
    private String designDescription;

    /** 计量单位字典项 ID。 */
    @SerializeAsString
    private Long unitId;

    /** 产品年份。 */
    private Integer productYear;

    /** 季节字典项 ID。 */
    @SerializeAsString
    private Long seasonId;

    /** 系列字典项 ID。 */
    @SerializeAsString
    private Long seriesId;

    /** 波段字典项 ID。 */
    @SerializeAsString
    private Long waveId;

    /** 适用性别字典项 ID。 */
    @SerializeAsString
    private Long genderId;

    /** 主题。 */
    private String theme;

    /** 样衣阶段字典项 ID。 */
    @SerializeAsString
    private Long sampleStageId;

    /** 选用的尺码组 ID。 */
    @SerializeAsString
    private Long sizeGroupId;

    /** 生产类型，见 {@link ProductProductionTypeEnum}。 */
    private Integer productionType;

    /** 工艺师员工 ID。 */
    @SerializeAsString
    private Long technologistId;

    /** 排版师员工 ID。 */
    @SerializeAsString
    private Long markerMakerId;

    /** 打版师员工 ID。 */
    @SerializeAsString
    private Long patternMakerId;

    /** 绘图师员工 ID。 */
    @SerializeAsString
    private Long draftsmanId;

    /** 生产工时（分钟/计量单位）。 */
    private BigDecimal productionMinutes;

    /** 面料系列字典项 ID。 */
    @SerializeAsString
    private Long fabricSeriesId;

    /** 成分说明 1。 */
    @TableField("composition_1")
    private String composition1;

    /** 成分说明 2。 */
    @TableField("composition_2")
    private String composition2;

    /** 成分说明 3。 */
    @TableField("composition_3")
    private String composition3;

    /** 洗涤说明。 */
    private String washing;

    /** 执行标准。 */
    private String executionStandard;

    /** 安全类别。 */
    private String safetyCategory;

    /** 款号说明。 */
    private String description;

    /** 参考链接。 */
    private String referenceUrl;

    /** 备注。 */
    private String remark;

    /** 吊牌价（元）。 */
    private BigDecimal tagPrice;

    /** 出货价（元）。 */
    private BigDecimal outPrice;

    /** 成本价（元）。 */
    private BigDecimal costPrice;

    /** 指定加工单价（元）。 */
    private BigDecimal processingPrice;

    /** 开发核价（元，手填）。 */
    private BigDecimal developmentPrice;

    /** 大货核价（元，手填）。 */
    private BigDecimal bulkPrice;

    /** 款号体积，保留与单件尺码体积的区别。 */
    private BigDecimal volume;
    /** 各组独立审撤，普通编辑不接受审核标志。 */
    private Boolean imagesApprovedFlag;
    private Boolean attachmentsApprovedFlag;
    /** 尺寸表及工艺说明分别锁定，二次工艺仍独立维护。 */
    private Boolean measurementsApprovedFlag;
    private Boolean craftsApprovedFlag;
    private Boolean partsApprovedFlag;

    /** 初始阶段由新增入口决定，保存后只允许转设计和转正动作修改，保留款号主键。 */
    private Boolean designFlag;

    /** 最近一次实际转正式款的时间，退回设计仍保留原记录。 */
    private LocalDateTime formalTime;

    /** 款号主资料是否已经审核。 */
    private Boolean approvedFlag;

    /** 下单许可只由允许和取消动作变更，与审核和设计状态相互独立。 */
    private Boolean orderAllowedFlag;

    /** 最近一次允许下单的时间，取消时清空。 */
    private LocalDateTime orderAllowedTime;

    /** 送审报价时锁定的客户，禁止作为主档普通字段直接返回。 */
    private Long quoteCustomerId;

    /** 停用状态。 */
    private Boolean disabledFlag;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 删除状态。 */
    @TableLogic
    private Boolean deleted;

    /** 建档部门。 */
    @SerializeAsString
    private Long departmentId;
}
