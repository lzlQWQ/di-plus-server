package com.diluxue.diplus.boot.module.business.process.operation.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;

/**
 * 工序档案全量筛选受控导出模型（支持 CURRENT 与 ALL 两种范围导出）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, purpose = FieldResource.Purpose.EXPORT)
public class ProcessOperationExcelVO {

    /** 所属分类名称。 */
    @ExcelProperty(value = "所属分类", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_CATEGORY, value = "name")
    private String categoryName;

    /** 所属工序组名称。 */
    @ExcelProperty(value = "所属工序组", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_GROUP, value = "name")
    private String groupName;

    /** 工序编码。 */
    @ExcelProperty(value = "工序编码", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 工序名称。 */
    @ExcelProperty(value = "工序名称", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 英文名称。 */
    @ExcelProperty(value = "英文名称", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameEn;

    /** 繁体名称。 */
    @ExcelProperty(value = "繁体名称", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameTw;

    /** 越南名称。 */
    @ExcelProperty(value = "越南名称", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameVi;

    /** 日本名称。 */
    @ExcelProperty(value = "日本名称", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameJa;

    /** 工序代码。 */
    @ExcelProperty(value = "工序代码", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String operationMark;

    /** 关联部位名称拼接串。 */
    @ExcelProperty(value = "关联部位", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProcessEnums.RESOURCE_PROCESS_PART, value = "name")
    private String partNames;

    /** 基准单价。 */
    @ExcelProperty(value = "基准单价", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String benchmarkPrice;

    /** 工序单价。 */
    @ExcelProperty(value = "工序单价", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String operationPrice;

    /** 工价。 */
    @ExcelProperty(value = "工价", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String price;

    /** 打单价。 */
    @ExcelProperty(value = "打单价", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dozenPrice;

    /** 工时。 */
    @ExcelProperty(value = "工时", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String workHours;

    /** 工价录入方式。 */
    @ExcelProperty(value = "工价录入方式", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String inputPriceType;

    /** 前置工序名称。 */
    @ExcelProperty(value = "前置工序", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String preOperationName;

    /** 交接点。 */
    @ExcelProperty(value = "交接点", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sendType;

    /** 分组完工。 */
    @ExcelProperty(value = "分组完工", index = 18)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String groupCompletion;

    /** 数量来源。 */
    @ExcelProperty(value = "数量来源", index = 19)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qtySource;

    /** 止口。 */
    @ExcelProperty(value = "止口", index = 20)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String seamAllowance;

    /** 用针。 */
    @ExcelProperty(value = "用针", index = 21)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String usingNeedle;

    /** 针数。 */
    @ExcelProperty(value = "针数", index = 22)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String needleCount;

    /** 面线/底线。 */
    @ExcelProperty(value = "面线/底线", index = 23)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String upperBottomThread;

    /** 工艺指示。 */
    @ExcelProperty(value = "工艺指示", index = 24)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String craft;

    /** 工艺指示（英文）。 */
    @ExcelProperty(value = "工艺指示(英文)", index = 25)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String craftEn;

    /** 工艺描述。 */
    @ExcelProperty(value = "工艺描述", index = 26)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String processDesc;

    /** 组末工序。 */
    @ExcelProperty(value = "组末工序", index = 27)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isGroupLast;

    /** 检验工序。 */
    @ExcelProperty(value = "检验工序", index = 28)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isInspect;

    /** 整床完工。 */
    @ExcelProperty(value = "整床完工", index = 29)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isWholeBedComplete;

    /** 整单完工。 */
    @ExcelProperty(value = "整单完工", index = 30)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isWholeOrderComplete;

    /** 裁剪工序。 */
    @ExcelProperty(value = "裁剪工序", index = 31)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isCut;

    /** 关键工序。 */
    @ExcelProperty(value = "关键工序", index = 32)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isKeyOperation;

    /** 最末工序。 */
    @ExcelProperty(value = "最末工序", index = 33)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isFinalOperation;

    /** 线外工序。 */
    @ExcelProperty(value = "线外工序", index = 34)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isOffline;

    /** 配套裁剪。 */
    @ExcelProperty(value = "配套裁剪", index = 35)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isMatchingCut;

    /** 默认工序。 */
    @ExcelProperty(value = "默认工序", index = 36)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isDefaultOperation;

    /** 织造工序。 */
    @ExcelProperty(value = "织造工序", index = 37)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isKnitting;

    /** 大包工序。 */
    @ExcelProperty(value = "大包工序", index = 38)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isBigPackage;

    /** 上线工序。 */
    @ExcelProperty(value = "上线工序", index = 39)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isOnline;

    /** 编辑单价。 */
    @ExcelProperty(value = "编辑单价", index = 40)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isEditPrice;

    /** 是否 GST 下发。 */
    @ExcelProperty(value = "是否GST下发", index = 41)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isGstIssued;

    /** 是否有视频。 */
    @ExcelProperty(value = "是否有视频", index = 42)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String hasVideo;

    /** 特殊工序。 */
    @ExcelProperty(value = "特殊工序", index = 43)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isSpecial;

    /** 生成面料出库单。 */
    @ExcelProperty(value = "生成面料出库单", index = 44)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isGenerateFabricOut;

    /** 排序号。 */
    @ExcelProperty(value = "排序号", index = 45)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 启停状态。 */
    @ExcelProperty(value = "启停状态", index = 46)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 审核状态。 */
    @ExcelProperty(value = "审核状态", index = 47)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkState;

    /** 审核人姓名。 */
    @ExcelProperty(value = "审核人", index = 48)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间。 */
    @ExcelProperty(value = "审核时间", index = 49)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkTime;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 50)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 51)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @ExcelProperty(value = "创建时间", index = 52)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 53)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @ExcelProperty(value = "更新时间", index = 54)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;
}
