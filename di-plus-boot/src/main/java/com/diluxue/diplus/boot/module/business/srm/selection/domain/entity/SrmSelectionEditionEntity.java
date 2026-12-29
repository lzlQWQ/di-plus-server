package com.diluxue.diplus.boot.module.business.srm.selection.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 只追加的个人选商报表版本。事件版本保存入选事实标识，等级分布保存当时组合。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_selection_edition", autoResultMap = true)
public class SrmSelectionEditionEntity extends BaseEntity {
    /** 版本标识，不能作为单独的授权依据。 */
    @TableId
    private Long id;
    /** 网页为零，开放平台按专属账号与实际经办人共同隔离。 */
    private Long openAccount;
    /** 原选商报表类型，和选商分页 report 一致。 */
    private String report;
    /** 来源场景，见 {@link SrmSwitchEnum}，等级分布留空。 */
    private String scene;
    /** 原比例报表分组层级。 */
    private String groupLevel;
    /** 封存时所选业务起日。 */
    private LocalDate startDate;
    /** 封存时所选业务止日。 */
    private LocalDate endDate;
    /** 有权范围内的原始依据，仅供数据库投影，禁止直接下发或写日志。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Basis> basis;

    /** 每项对应一条不可变事件或一条参与等级统计的组合。 */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Basis {
        /** 事件或组合主键，类型由所属报表决定。 */
        private Long id;
        /** 当时的规范分类。 */
        private Long categoryId;
        /** 当时的主分类，决定供应商或加工厂身份。 */
        private String mainName;
        /** 当时的一级分类。 */
        private String firstName;
        /** 当时的二级分类。 */
        private String categoryName;
        /** 当时的分类重要性。 */
        private Integer importance;
        /** 供方档案，按此键跨分类去重。 */
        private Long archiveId;
        /** 当时的供方编码。 */
        private String archiveCode;
        /** 当时的供方名称。 */
        private String archiveName;
        /** 当时的合作状态，见 {@link CooperationState}。 */
        private String state;
        /** 当时的等级，见 {@link SrmGradeEnum}，缺失为 UNRATED。 */
        private String grade;
    }
}
