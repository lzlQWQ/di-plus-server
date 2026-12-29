package com.diluxue.diplus.boot.module.business.mps.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * 制单导入原文。每行一单，不接受制单号、来源主键、技术快照或状态。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@Slf4j
public class MpsImportDTO {
    /** 已审核生产单号，保留前导零。 */
    @NotBlank(message = "生产订单号必填")
    @Size(max = 100, message = "生产订单号过长")
    private String productionNo;
    /** 开单业务日期。 */
    @NotBlank(message = "开单日期必填")
    @Size(max = 10, message = "开单日期过长")
    private String date;
    /** 制单交货日期。 */
    @NotBlank(message = "交货日期必填")
    @Size(max = 10, message = "交货日期过长")
    private String dueDate;
    /** 本单备注。 */
    @Size(max = 1000, message = "制单备注过长")
    private String remark;
    /** 一格多行的款色码、PO、件数及行备注。 */
    @NotBlank(message = "配码明细必填")
    @Size(max = 32767, message = "配码明细过长")
    private String lines;
    /** 一格多行的已审工序、工价和工序备注。 */
    @Size(max = 32767, message = "工序明细过长")
    private String steps;
    /** 单头扩展用字段代码或名称定位，每行一对。 */
    @Size(max = 32767, message = "动态字段过长")
    private String extensions;

    /** 拒绝模板以外的参数 -> 不在日志和响应中暴露未知输入。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        // 避免打印单元格原文。
        log.error("生产制单 - 导入模板列校验失败");
        throw new IllegalArgumentException("生产制单导入字段未在模板中登记");
    }
}
