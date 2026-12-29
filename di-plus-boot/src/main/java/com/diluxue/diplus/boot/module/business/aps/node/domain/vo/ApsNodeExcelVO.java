package com.diluxue.diplus.boot.module.business.aps.node.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import lombok.Data;

/**
 * 排产档案生产节点全量筛选受控导出模型。
 *
 * <p>全部导出列映射至 {@code apsNode} 字段权限目录，由 {@code ExcelUtil} 在开流前同步裁剪无查看权列；
 * 关联来源名称同时在服务层核对来源查询权与来源字段查看权。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ApsNodeEntity.RESOURCE, purpose = FieldResource.Purpose.EXPORT)
public class ApsNodeExcelVO {

    /** 节点名称。 */
    @ExcelProperty(value = "节点名称", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 简称。 */
    @ExcelProperty(value = "简称", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shortName;

    /** 外部ID。 */
    @ExcelProperty(value = "外部ID", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String externalId;

    /** 节点类型中文描述。 */
    @ExcelProperty(value = "节点类型", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nodeType;

    /** 适用订单类型中文描述。 */
    @ExcelProperty(value = "适用订单类型", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String orderType;

    /** 序号。 */
    @ExcelProperty(value = "序号", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 数据来源中文描述。 */
    @ExcelProperty(value = "数据来源", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sourceType;

    /** 日期类型中文描述。 */
    @ExcelProperty(value = "日期类型", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dateType;

    /** 日期来源中文描述。 */
    @ExcelProperty(value = "日期来源", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dateSource;

    /** 期限类型中文描述。 */
    @ExcelProperty(value = "期限类型", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String termType;

    /** 物料来源中文描述。 */
    @ExcelProperty(value = "物料来源", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String materialSource;

    /** 主料或全部中文描述。 */
    @ExcelProperty(value = "主料或全部", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String mainMaterialFlag;

    /** 待办结案取需求数量中文描述。 */
    @ExcelProperty(value = "结案取需求数", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String closeNeedQtyFlag;

    /** 工序组类型中文描述。 */
    @ExcelProperty(value = "工序组类型", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String processGroupType;

    /** 工序组名称文本。 */
    @ExcelProperty(value = "工序组", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processGroupId")
    private String processGroupName;

    /** 车间交接点中文描述。 */
    @ExcelProperty(value = "交接点", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sendType;

    /** 单选加工工序名称文本。 */
    @ExcelProperty(value = "单选加工工序", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "externalProcessId")
    private String externalProcessName;

    /** 多选加工工序名称拼接文本。 */
    @ExcelProperty(value = "多选加工工序", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "externalProcessIds")
    private String externalProcessNames;

    /** 生产工序名称文本。 */
    @ExcelProperty(value = "生产工序", index = 18)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processId")
    private String processName;

    /** 生产工序匹配方式中文描述。 */
    @ExcelProperty(value = "生产工序匹配方式", index = 19)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String processMatchType;

    /** 上线工序中文描述。 */
    @ExcelProperty(value = "上线工序", index = 20)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String onlineFlag;

    /** 发出部门名称拼接文本。 */
    @ExcelProperty(value = "发出部门", index = 21)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sendFactoryIds")
    private String sendFactoryNames;

    /** 接收部门名称拼接文本。 */
    @ExcelProperty(value = "接收部门", index = 22)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "receiveFactoryIds")
    private String receiveFactoryNames;

    /** 归属部门名称拼接文本。 */
    @ExcelProperty(value = "归属部门", index = 23)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "belongFactoryIds")
    private String belongFactoryNames;

    /** 物料分类名称拼接文本。 */
    @ExcelProperty(value = "物料分类", index = 24)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialCategoryIds")
    private String materialCategoryNames;

    /** 订单或样板上报节点文本。 */
    @ExcelProperty(value = "订单或样板节点", index = 25)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reportNodeCode")
    private String reportNodeName;

    /** 达成率文本。 */
    @ExcelProperty(value = "达成率%", index = 26)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String reachRate;

    /** 产能全算文本。 */
    @ExcelProperty(value = "产能全算", index = 27)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String fullCapacityRate;

    /** 产能算前一天文本。 */
    @ExcelProperty(value = "产能算前一天", index = 28)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String previousDayRate;

    /** 实际完成率类型中文描述。 */
    @ExcelProperty(value = "实际完成率类型", index = 29)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String finishPercentType;

    /** 数量来源中文描述。 */
    @ExcelProperty(value = "数量来源", index = 30)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qtySource;

    /** 实际达成率类型中文描述。 */
    @ExcelProperty(value = "实际达成率类型", index = 31)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String actualRateType;

    /** 交接数量口径中文描述。 */
    @ExcelProperty(value = "交接数量口径", index = 32)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String handoverQtyType;

    /** 手填完成数中文描述。 */
    @ExcelProperty(value = "手填完成数", index = 33)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String manualFinishFlag;

    /** 订单结案中文描述。 */
    @ExcelProperty(value = "订单结案", index = 34)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String orderClosedFlag;

    /** 按款/单合并中文描述。 */
    @ExcelProperty(value = "按款/单", index = 35)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String mergeFlag;

    /** 当前进度是否考虑完工数量中文描述。 */
    @ExcelProperty(value = "当前进度是否考虑完工数量", index = 36)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String byFinishQtyFlag;

    /** 采集时分秒中文描述。 */
    @ExcelProperty(value = "采集时分秒", index = 37)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String preciseTimeFlag;

    /** 库存释放方式中文描述。 */
    @ExcelProperty(value = "库存释放方式", index = 38)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String releaseStockType;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 39)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 40)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty(value = "创建时间", index = 41)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 42)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty(value = "更新时间", index = 43)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
