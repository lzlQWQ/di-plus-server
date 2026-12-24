package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 仓库业务筛选或授权选仓条件。
 * @author lzl
 */
@Data
public class BasicWarehouseQueryDTO {

    /** 仓库名称或编码。 */
    @Size(max = 255)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String warehouse;

    /** 生产单位。 */
    @Size(max = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String produceUnit;

    /** 关联选择或授权的用途。 */
    @Pattern(regexp = "customer|transfer|parent|locationTarget|material|grantRead|grantOperate")
    private String purpose;

    /** 授权目标角色。 */
    @SerializeAsString
    @Positive
    private Long roleId;

    /** 授权目标用户。 */
    @SerializeAsString
    @Positive
    private Long userId;
}
