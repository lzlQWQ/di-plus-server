package com.diluxue.diplus.boot.module.business.process.operation.domain.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 工序档案 19 列同步 Excel 导入原始文本输入 DTO。
 *
 * <p>严格按业务规则固定 19 列表头顺序建模，全部属性为 {@code String} 以便将非法数字与引用编码保留原文并汇总行错误；
 * 因同时支持“留空发 PO 码新增”与“同码未审更新（空白列不覆盖原值）”，必填性在导入器 {@code validateAndConvert} 中按动作精确判定。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOperationImportDTO {

    /** 第 1 列：所属分类编码（新增必填）。 */
    @Size(max = 64, message = "所属分类编码最多 64 字符")
    private String categoryCode;

    /** 第 2 列：所属工序组编码（新增必填）。 */
    @Size(max = 64, message = "所属工序组编码最多 64 字符")
    private String groupCode;

    /** 第 3 列：工序编码（留空自动发 PO 码新增，填写既有编码则更新未审记录）。 */
    @Size(max = 64, message = "工序编码最多 64 字符")
    private String code;

    /** 第 4 列：工序名称（新增必填）。 */
    @Size(max = 200, message = "工序名称最多 200 字符")
    private String name;

    /** 第 5 列：英文名称。 */
    @Size(max = 200, message = "英文名称最多 200 字符")
    private String nameEn;

    /** 第 6 列：繁体名称。 */
    @Size(max = 200, message = "繁体名称最多 200 字符")
    private String nameTw;

    /** 第 7 列：越南名称。 */
    @Size(max = 200, message = "越南名称最多 200 字符")
    private String nameVi;

    /** 第 8 列：日本名称。 */
    @Size(max = 200, message = "日本名称最多 200 字符")
    private String nameJa;

    /** 第 9 列：工序代码。 */
    @Size(max = 50, message = "工序代码最多 50 字符")
    private String operationMark;

    /** 第 10 列：基准单价（非负数字，最多 4 位小数）。 */
    @Size(max = 32, message = "基准单价格式过长")
    private String benchmarkPrice;

    /** 第 11 列：工价（非负数字，最多 4 位小数）。 */
    @Size(max = 32, message = "工价格式过长")
    private String price;

    /** 第 12 列：打单价（非负数字，最多 2 位小数）。 */
    @Size(max = 32, message = "打单价格式过长")
    private String dozenPrice;

    /** 第 13 列：工时（非负数字，最多 6 位小数）。 */
    @Size(max = 32, message = "工时格式过长")
    private String workHours;

    /** 第 14 列：关联部位编码（多个用逗号或分号分隔）。 */
    @Size(max = 1000, message = "关联部位编码总长度过长")
    private String partCodes;

    /** 第 15 列：前置工序编码。 */
    @Size(max = 64, message = "前置工序编码最多 64 字符")
    private String preOperationCode;

    /** 第 16 列：工艺指示。 */
    @Size(max = 500, message = "工艺指示最多 500 字符")
    private String craft;

    /** 第 17 列：工艺指示（英文）。 */
    @Size(max = 500, message = "工艺指示英文最多 500 字符")
    private String craftEn;

    /** 第 18 列：工艺描述。 */
    @Size(max = 200, message = "工艺描述最多 200 字符")
    private String processDesc;

    /** 第 19 列：备注。 */
    @Size(max = 255, message = "备注最多 255 字符")
    private String remark;
}
