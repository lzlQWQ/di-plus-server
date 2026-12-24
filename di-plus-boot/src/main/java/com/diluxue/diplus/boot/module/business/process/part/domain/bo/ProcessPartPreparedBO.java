package com.diluxue.diplus.boot.module.business.process.part.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;

import java.util.Set;

/**
 * 部位档案 11 列仅新增导入预检完成后的内部准备对象（已按拓扑父子序排好，仅在内部传递）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartPreparedBO {

    /** 原始物理行号。 */
    private int rowNumber;

    /** 部位类型编码（1/2/3/5）。 */
    private Integer partType;

    /** 既有数据库上级部位主键（若父级为同批新增节点则为 null，由 parentCode 在事务内解析）。 */
    @SerializeAsString
    private Long existingParentId;

    /** 上级部位编码（同批父子引用时使用）。 */
    private String parentCode;

    /** 是否自动生成 PT 编码。 */
    private boolean autoCode;

    /** 手填部位编码（自动发号行在预检期为 null）。 */
    private String code;

    /** 编码简称。 */
    private String shortCode;

    /** 部位名称。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 繁体名称。 */
    private String nameTw;

    /** 越南名称。 */
    private String nameVi;

    /** 日本名称。 */
    private String nameJa;

    /** 是否为辅料 BOM 默认部位（0 否、1 是）。 */
    private Integer isAccessoryBomPart;

    /** 备注。 */
    private String remark;

    /** 本行非空提交的受控字段名集合。 */
    private Set<String> submittedFields;
}
