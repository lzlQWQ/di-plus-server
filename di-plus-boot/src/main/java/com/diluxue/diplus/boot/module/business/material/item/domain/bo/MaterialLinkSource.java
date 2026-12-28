package com.diluxue.diplus.boot.module.business.material.item.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;

/** 经过来源范围筛选的最小投影，停用只允许保留和查看。 */
@Data
public class MaterialLinkSource {
    /** 来源主键。 */
    @SerializeAsString
    private Long id;
    /** 旧系统也允许使用历史业务编码。 */
    private String code;
    /** 来源名称。 */
    private String name;
    /** 当前是否允许新增引用。 */
    private Boolean enabled;

    /** 返回页面展示标签。 */
    public String label() {
        return name == null || name.isBlank() ? code : code + " · " + name;
    }
}
