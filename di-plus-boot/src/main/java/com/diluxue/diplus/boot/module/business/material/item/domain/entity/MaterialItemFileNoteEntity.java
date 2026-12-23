package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料图档说明。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_file_note")
public class MaterialItemFileNoteEntity extends MaterialDetailEntity {

    /** 文件 ID。 */
    @SerializeAsString
    private Long fileId;

    /** 是否图片。 */
    private Boolean imageFlag;

    /** 显示名称。 */
    private String name;

    /** 说明。 */
    private String remark;

    /** 标注。 */
    private String note;

    /** 竖版。 */
    private Boolean portrait;
}
