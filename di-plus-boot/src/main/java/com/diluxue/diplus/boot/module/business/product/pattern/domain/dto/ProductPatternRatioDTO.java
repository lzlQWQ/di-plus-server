package com.diluxue.diplus.boot.module.business.product.pattern.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/**
 * 单版尺码比增量，不能由客户端声明款号、原系数行键、编码、合计、归属及审核状态。
 * @param version 当前版单版本
 * @param itemVersion 本次选尺码时的款号版本
 * @param rows 仅含主动变动的行，前端筛选不能隐式删除未选行
 * @author Codex
 * @since 2027/01/01
 */
public record ProductPatternRatioDTO(@NotNull @PositiveOrZero Integer version,
                                     @NotNull @PositiveOrZero Integer itemVersion,
                                     @AuditField(policy = AuditFieldPolicy.IGNORE)
                                     @NotNull @Size(min = 1, max = 1000) List<@NotNull @Valid Row> rows) {
    /**
     * @param itemSizeId 原款码行键
     * @param itemSizeVersion 原款码行版本
     * @param coefficient 非负十进制系数，只有显式清除时才可缺省
     * @param remove 仅允许清除已保存的系数
     * @param rowExtensions 本行按授权列提交的动态值
     */
    public record Row(@NotNull @Positive Long itemSizeId, @NotNull @PositiveOrZero Integer itemSizeVersion,
                      @Size(max = 17) String coefficient, Boolean remove,
                      @Size(max = 100) Map<String, List<String>> rowExtensions) {}
}
