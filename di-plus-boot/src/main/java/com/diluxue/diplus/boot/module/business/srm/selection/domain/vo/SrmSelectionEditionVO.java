package com.diluxue.diplus.boot.module.business.srm.selection.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 本人封存版本选择项。只返回请求类型及日期，原始行必须经选商报表重新授权。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmSelectionEditionVO {
    /** 封存版本定位键。 */
    @SerializeAsString
    private Long id;
    /** 本次选择的报表。 */
    private String report;
    /** 本次选择的场景，见 {@link SrmSwitchEnum}。 */
    private String scene;
    /** 已选择的比例分组层级。 */
    private String groupBy;
    /** 封存时指定的起日。 */
    private LocalDate startDate;
    /** 封存时指定的止日。 */
    private LocalDate endDate;
    /** 版本生成时间，复用原报表时间查看权。 */
    private LocalDateTime createTime;
}
