package com.diluxue.diplus.boot.module.business.process.operation.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 工序档案 Excel 导入预检完成后的内部准备对象（仅用于 Importer 与 Service 事务保存之间传递，不对外绑定）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOperationPreparedBO {

    /** 原始物理行号（便于事务期并发冲突错误定位）。 */
    private int rowNumber;

    /** 是否为更新既有工序（false 表示新增，true 表示更新未审核工序）。 */
    private boolean updateAction;

    /** 更新模式匹配到的目标工序 ID。 */
    @SerializeAsString
    private Long existingId;

    /** 更新模式预检期读取的乐观锁版本号（写入事务锁行后再次核对）。 */
    private Integer existingVersion;

    /** 是否需要自动生成 PO 编码（仅新增且原码为空时为 true）。 */
    private boolean autoCode;

    /** 规范化后的工序编码（自动发号行在预检期为 null，写入事务期批量分配）。 */
    private String code;

    /** 解析后的所属分类 ID（更新模式未提供时为 null）。 */
    @SerializeAsString
    private Long categoryId;

    /** 解析后的所属工序组 ID（更新模式未提供时为 null）。 */
    @SerializeAsString
    private Long groupId;

    /** 工序名称。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 繁体名称。 */
    private String nameTw;

    /** 越南名称。 */
    private String nameVi;

    /** 日本名称。 */
    private String nameJa;

    /** 工序代码。 */
    private String operationMark;

    /** 基准单价。 */
    private BigDecimal benchmarkPrice;

    /** 工价。 */
    private BigDecimal price;

    /** 打单价。 */
    private BigDecimal dozenPrice;

    /** 工时。 */
    private BigDecimal workHours;

    /** 解析后的关联部位有序 ID 列表（更新模式未提供列时为 null，表示不覆盖原关联）。 */
    @SerializeElementsAsString
    private List<Long> partIds;

    /** 解析后的前置工序 ID（若指向同批新增工序则在事务写入后按编码解析）。 */
    @SerializeAsString
    private Long preOperationId;

    /** 前置工序编码原文（用于同批新增相互引用解析）。 */
    private String preOperationCode;

    /** 工艺指示。 */
    private String craft;

    /** 工艺指示英文。 */
    private String craftEn;

    /** 工艺描述。 */
    private String processDesc;

    /** 备注。 */
    private String remark;

    /** 本行非空提交的受控字段名集合（供事务保存入口二次复核字段修改权）。 */
    private Set<String> submittedFields;
}
