package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 仓库业务筛选或授权选仓条件。
 * @author lzl
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicWarehouse", value = {"identity:", "type", "enabled", "warehouseType", "produceUnit",
        "floor", "remark", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class BasicWarehouseQueryDTO extends ExtensionQuery {

    /** 仓库名称或编码。 */
    @Size(max = 255, groups = PageParam.Filter.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String warehouse;

    /** 生产单位。 */
    @Size(max = 50, groups = PageParam.Filter.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String produceUnit;

    /** 关联选择或授权的用途。 */
    @Pattern(regexp = "customer|transfer|parent|locationTarget|material|grantRead|grantOperate", groups = PageParam.Filter.class)
    private String purpose;

    /** 授权目标角色。 */
    @SerializeAsString
    @Positive(groups = PageParam.Filter.class)
    private Long roleId;

    /** 授权目标用户。 */
    @SerializeAsString
    @Positive(groups = PageParam.Filter.class)
    private Long userId;
}
