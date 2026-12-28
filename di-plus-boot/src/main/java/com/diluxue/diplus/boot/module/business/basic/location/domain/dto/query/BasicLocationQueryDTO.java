package com.diluxue.diplus.boot.module.business.basic.location.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 单仓直属库位分页与导出共用条件。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicLocation", value = {"code", "name", "enabled", "isEmptyBox", "capacityQty",
        "shelfNo", "layerNo", "layerHeight", "replenishEmptyBox", "boxBackToWarehouse", "customers:customerIds",
        "accessories:accessoryIds", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class BasicLocationQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 导出按当前筛选读取全部记录，不要求客户端携带页码和页大小。 */
    public interface Export extends PageParam.Filter {
    }

    /** 禁止旧排序协议在分页插件中抢占业务排序。执行流程：读取继承值 -> 校验集合为空。 */
    @Override
    @Size(max = 0, groups = {Default.class, Export.class}, message = "请使用库位排序方式")
    public List<SortItem> getSortItemList() {
        // 保留请求原值，让入口校验拒绝未约定的排序字段。
        return super.getSortItemList();
    }

    /** 只查当前仓，不递归下级。 */
    @NotNull(groups = {Default.class, Export.class}, message = "请选择所属仓库")
    @Positive(groups = {Default.class, Export.class}, message = "仓库标识无效")
    @SerializeAsString
    private Long warehouseId;

    /** 库位名称包含的文本。 */
    @Size(max = 100, groups = {Default.class, Export.class}, message = "库位名称最多 100 字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 省略时包含停用库位。 */
    private Boolean enabled;

    /** 默认按编码，另支持主键及自然顺序；不接受任意列名。 */
    @Pattern(regexp = "code|id|natural", groups = {Default.class, Export.class}, message = "库位排序方式无效")
    private String order = "code";
}
