package com.diluxue.diplus.boot.module.business.reportnote.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 报表行扩展备注的独立身份，数据范围始终继承真实业务行。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("report_note")
public class ReportNoteEntity extends BaseEntity implements PageDesignService.Row {
    /** 备注主键。 */
    @TableId
    private Long id;
    /** 页面登记的备注资源。 */
    private String resourceCode;
    /** 来源服务确认的稳定行键。 */
    private String businessKey;
    /** 仅备注自身变更时递增。 */
    private Integer version;
    /** 当前身份有权读取的扩展值。 */
    @TableField(exist = false)
    private Map<String, List<String>> extensions;
}
