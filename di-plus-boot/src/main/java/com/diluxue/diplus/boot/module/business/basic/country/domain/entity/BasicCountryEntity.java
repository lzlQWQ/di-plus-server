package com.diluxue.diplus.boot.module.business.basic.country.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 国家地区档案持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_country", autoResultMap = true)
public class BasicCountryEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 国家地区名称。 */
    @DataChangeLogFieldLabel("国家地区名称")
    private String name;

    /** 简称（短码）。 */
    @DataChangeLogFieldLabel("简称（短码）")
    private String shortCode;

    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    private String enName;

    /** 上级地区。 */
    @DataChangeLogFieldLabel("上级地区")
    @SerializeAsString
    private Long parentId;

    /** 排序号。 */
    @DataChangeLogFieldLabel("排序号")
    private Integer sortOrder;

    /** 产地证名称。 */
    @DataChangeLogFieldLabel("产地证名称")
    private String gspFormName;

    /** 产地证号码。 */
    @DataChangeLogFieldLabel("产地证号码")
    private String gspFormNo;

    /** 分类标识。 */
    @DataChangeLogFieldLabel("分类标识")
    private String categoryIdentification;

    /** 吊牌类别。 */
    @DataChangeLogFieldLabel("吊牌类别")
    private String tagCategory;

    /** 主唛。 */
    @DataChangeLogFieldLabel("主唛")
    private String mainLabel;

    /** 洗水唛。 */
    @DataChangeLogFieldLabel("洗水唛")
    private String washedLabel;

    /** 尺码唛。 */
    @DataChangeLogFieldLabel("尺码唛")
    private String sizeLabel;

    /** 吊牌。 */
    @DataChangeLogFieldLabel("吊牌")
    private String listingLabel;

    /** 英文名。 */
    @DataChangeLogFieldLabel("英文名")
    private String nameEn;

    /** 繁体中文名。 */
    @DataChangeLogFieldLabel("繁体中文名")
    private String nameTw;

    /** 日文名。 */
    @DataChangeLogFieldLabel("日文名")
    private String nameJa;

    /** 越南语名。 */
    @DataChangeLogFieldLabel("越南语名")
    private String nameVi;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
