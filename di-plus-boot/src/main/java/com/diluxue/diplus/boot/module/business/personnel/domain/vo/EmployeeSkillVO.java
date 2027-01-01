package com.diluxue.diplus.boot.module.business.personnel.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

/** 仅供已授权员工明细面板使用，主档原有读写不附带技能评定。 */
@Slf4j
@Data
@FieldResource(value = "personnelEmployee", name = "业务员工", purpose = FieldResource.Purpose.OUTPUT)
public class EmployeeSkillVO implements PageDesignService.Row {

    /** 员工主键，亦为明细动态工作簿所属记录。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 当前员工版本，同时约束技能和原员工资料的更新。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 对应的公司页面版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer revision;

    /** 当前可读的员工姓名，用于再次确认评定对象。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String employeeName;

    /** 工序技能分组受独立的查看和修改权限控制。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序技能", editable = true, order = 21)
    private List<Line> operationSkills;

    /** 职责仅限行级工作簿，禁止经此入口写入员工表头扩展。 */
    @Override
    @JsonIgnore
    public void setExtensions(Map<String, List<String>> values) {
        if (values != null && !values.isEmpty()) {
            log.error("员工工序技能 - 传入了非明细的动态字段");
            throw new UnsupportedOperationException("员工技能面板仅处理明细列");
        }
    }

    /** 工序按主键关联，展示名称读取当前已授权的工序档案。 */
    @Data
    @FieldResource(value = "personnelEmployee", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line implements DetailColumn {

        /** 持久化明细行键。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 该行保存时需要的版本。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Integer version;

        /** 选定或已关联的工序。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评定工序", editable = true, order = 22)
        private Long skillOperationId;

        /** 工序引用标签，另验来源名称授权。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "skillOperationId")
        private String operationName;

        /** 原六档评定，与员工综合分相互独立。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序评定等级", editable = true, order = 23)
        private Integer operationLevel;

        /** 仅返回本分组经公司发布且可读的动态值。 */
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;
    }
}
