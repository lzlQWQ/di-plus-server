package com.diluxue.diplus.boot.module.business.product.item.domain.dto.query;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 档案使用记录仅接受摘要列，按目标资源重新核对字段权限，再映射为原业务的表头条件。
 *
 * @author Codex
 * @since 2026/12/28
 */
@NoArgsConstructor
@PageParam.Headers({"code","name","date","status","quantity","amount","color","size","brandName","subItemCode","subItemName"})
public class ProductUsageQueryDTO extends PageParam {
    @Getter @Setter
    @Schema(description = "关联资源码，按档案类型限定", example = "productionOrder")
    @NotBlank @Size(max = 40)
    private String target;

    /** 按原分页参数构造内部查询。 */
    public ProductUsageQueryDTO(String target, int pageNum, int pageSize) {
        this.target = target;
        setPageNum((long) pageNum);
        setPageSize((long) pageSize);
    }

    @Override @Min(1) @Max(1000000)
    public Long getPageNum() { return super.getPageNum(); }

    @Override @Min(1)
    public Long getPageSize() { return super.getPageSize(); }

    /** 先拒绝未知、重复及无权列，再向目标查询复制表头。禁止透传自由排序或来源字段。 */
    public <T extends PageParam> T project(T result, List<String> visible, Map<String,String> aliases) {
        PageUtil.validateHeaders(this);
        result.setPageNum(getPageNum());
        result.setPageSize(getPageSize());
        if (getHeaderFilters() != null) {
            result.setHeaderFilters(getHeaderFilters().stream().map(source -> {
                var filter = new HeaderFilter();
                filter.setField(column(source.getField(), visible, aliases));
                filter.setValue(source.getValue());
                return filter;
            }).toList());
        }
        if (getHeaderSort() != null) {
            var sort = new HeaderSort();
            sort.setField(column(getHeaderSort().getField(), visible, aliases));
            sort.setAsc(getHeaderSort().getAsc());
            result.setHeaderSort(sort);
        }
        return result;
    }

    private String column(String key, List<String> visible, Map<String,String> aliases) {
        if (!visible.contains(key)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "该关联业务的表头字段不可用，请重置筛选");
        }
        return aliases.getOrDefault(key, key);
    }
}
