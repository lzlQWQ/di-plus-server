package com.diluxue.diplus.boot.module.business.archive.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 旧档案最小建档数据。关联资料按业务编码或字典名称定位，禁止写入主键和审计字段。
 * @author Codex
 * @since 2026/12/23
 */
@Data
public class ArchiveImportDTO {
    /** 保留前导零，空白表示申请通用单号。 */
    @Size(max = 80)
    private String code;
    /** 业务名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;
    /** 上级分类、所属分类或尺码组的编码。 */
    @Size(max = 64)
    private String parentCode;
    /** 物料类型字典。 */
    @Size(max = 100)
    private String kind;
    /** 采购、工艺共用的基础单位。 */
    @Size(max = 100)
    private String unit;
}
