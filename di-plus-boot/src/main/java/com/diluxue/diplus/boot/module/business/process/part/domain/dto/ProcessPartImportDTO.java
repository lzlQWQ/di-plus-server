package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 部位档案 11 列同步 Excel 仅新增导入原始文本 DTO。
 *
 * <p>严格按业务规则固定 11 列表头顺序建模，支持同批先父后子任意行序解析并防成环；
 * 同部位类型编码或同类型同级名称已存在时直接报行错误。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartImportDTO {

    /** 第 1 列：部位类型（必填：裁床部位/工序部位/来料部位/整件部位，兼容整合部位或数字 1/2/3/5）。 */
    @NotBlank(message = "部位类型不能为空")
    @Size(max = 32, message = "部位类型最多 32 字符")
    private String partType;

    /** 第 2 列：上级部位编码（留空建顶级；填写同部位类型既有或同批编码）。 */
    @Size(max = 64, message = "上级部位编码最多 64 字符")
    private String parentCode;

    /** 第 3 列：编码（留空自动生成 PT 码）。 */
    @Size(max = 64, message = "部位编码最多 64 字符")
    private String code;

    /** 第 4 列：编码简称（最多 30 字符）。 */
    @Size(max = 30, message = "编码简称最多 30 字符")
    private String shortCode;

    /** 第 5 列：名称（必填）。 */
    @NotBlank(message = "部位名称不能为空")
    @Size(max = 100, message = "部位名称最多 100 字符")
    private String name;

    /** 第 6 列：英文名称。 */
    @Size(max = 200, message = "英文名称最多 200 字符")
    private String nameEn;

    /** 第 7 列：繁体名称。 */
    @Size(max = 200, message = "繁体名称最多 200 字符")
    private String nameTw;

    /** 第 8 列：越南名称。 */
    @Size(max = 200, message = "越南名称最多 200 字符")
    private String nameVi;

    /** 第 9 列：日本名称。 */
    @Size(max = 200, message = "日本名称最多 200 字符")
    private String nameJa;

    /** 第 10 列：是否辅料 BOM 默认部位（是/否 或 1/0，留空默认否）。 */
    @Size(max = 16, message = "是否辅料BOM默认部位格式过长")
    private String isAccessoryBomPart;

    /** 第 11 列：备注。 */
    @Size(max = 255, message = "备注最多 255 字符")
    private String remark;
}
