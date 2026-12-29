package com.diluxue.diplus.boot.module.business.personnel.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 生产班组持久记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_team")
public class TeamEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    private Long id;

    /** 建档部门。 */
    private Long departmentId;

    /** 班组编码。 */
    private String code;

    /** 班组名称。 */
    private String name;

    /** 标准人数。 */
    private Integer people;

    /** 标准日工时。 */
    private BigDecimal hours;

    /** 擅长部位。 */
    private String specialty;

    /** 生产班组。 */
    private Boolean production;

    /** 委外班组。 */
    private Boolean outsourced;

    /** 参与排程。 */
    private Boolean scheduled;

    /** 停用。 */
    private Boolean disabled;

    /** 备注。 */
    private String remark;

    /** 版本。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
