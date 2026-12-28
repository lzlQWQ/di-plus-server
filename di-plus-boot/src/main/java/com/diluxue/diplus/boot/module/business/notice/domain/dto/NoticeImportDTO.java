package com.diluxue.diplus.boot.module.business.notice.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 领料通知的导入原文。分组首行校验单头，全部关联字段按授权选项的显示文本匹配。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
public class NoticeImportDTO {
    /** 同组生成一张通知，空白行各自建单。 */
    @Size(max = 100, message = "分组号过长")
    private String groupKey;
    /** 首行开单日期。 */
    @Size(max = 10, message = "开单日期过长")
    private String date;
    /** 来源类型按界面中文名称填写。 */
    @Size(max = 20, message = "来源类型过长")
    private String sourceType;
    /** 已审核且可选的来源单号。 */
    @Size(max = 100, message = "来源单号过长")
    private String sourceId;
    /** 仅生产来源可填写已审核制单编号。 */
    @Size(max = 100, message = "制单编号过长")
    private String mpsId;
    /** 发料仓在当前用户可操作的仓库内反查。 */
    @Size(max = 200, message = "发料仓名称过长")
    private String warehouseId;
    /** 需料日期可以留空。 */
    @Size(max = 10, message = "需料日期过长")
    private String dueDate;
    /** 整单备注只取同组首行。 */
    @Size(max = 500, message = "单头备注过长")
    private String remark;
    /** 单头扩展值由动态字段工具解析。 */
    @Size(max = 32767, message = "单头动态字段过长")
    private String extensions;
    /** 来源明细的完整可见标签，禁止直接传入内部主键。 */
    @NotBlank(message = "来源行必填")
    @Size(max = 1000, message = "来源行过长")
    private String demand;
    /** 以文本接收，纠错时保留原始精度。 */
    @NotBlank(message = "通知数量必填")
    @Size(max = 30, message = "通知数量过长")
    private String quantity;
    /** 当前通知行备注。 */
    @Size(max = 500, message = "明细备注过长")
    private String lineRemark;
    /** 只允许填入本行获授权的动态列。 */
    @Size(max = 32767, message = "明细动态字段过长")
    private String rowExtensions;

    /** 发现未登记属性 -> 拒绝夹带单号、状态、主键和配库信息。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        // 不回显原始字段内容。
        throw new IllegalArgumentException("领料通知导入字段未在模板中登记");
    }
}
