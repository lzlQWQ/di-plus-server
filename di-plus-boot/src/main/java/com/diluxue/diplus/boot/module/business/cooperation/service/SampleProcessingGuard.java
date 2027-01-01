package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleProcessingDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleProcessingVO;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.check;

/**
 * 连接样单配码与外协产出。首次关联只认业务主键和版本，后续校验读取已保存的来源键。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
final class SampleProcessingGuard {
    private SampleProcessingGuard() {}

    /**
     * 源单锁内绑定一张加工草稿。逐行版本来自独立的原配码选择，目标字段继续走普通新增校验。
     * @param source 服务端重新读取的已审样单
     * @param input 预览后提交的样单主键、版本和配码引用
     * @param doc 已解析的目标草稿
     * @param rows 新建的加工行。允许另行填写原料
     */
    static void bind(SampleProcessingVO source, SampleProcessingDTO input, CooperationDocument doc,
                     List<CooperationLine> rows) {
        check(source.id().equals(input.id()) && source.version().equals(input.version()),
                "样品订单版本已变化，请重新预览");
        check(doc.sampleOrderId==null && doc.sampleOrderVersion==null && input.lines()!=null
                && input.lines().size()==source.lines().size(),"请完整保留原样单配码");
        doc.sampleOrderId=source.id();
        doc.sampleOrderVersion=source.version();
        int index=0;
        for (var row:rows) {
            // 外协用料由操作人员另录，不消耗配码主键，不借用样单资料。
            if (!"OUTPUT".equals(row.lineType)) continue;
            check(index<input.lines().size(),"不能增加样单以外的产出行");
            var ref=input.lines().get(index++);
            row.sampleLineId=ref.id();
            row.sampleLineVersion=ref.version();
        }
        check(index==input.lines().size(),"请完整保留原样单产出行");
        verify(source,doc,rows);
    }

    /**
     * 在原稿锁内保护工厂、工序和来源。样单未指定工厂时，第一次保存所选工厂同样不可改挂。
     * @param previous 锁定的原加工单
     * @param doc 修改后的加工单
     */
    static void protect(CooperationDocument previous, CooperationDocument doc) {
        check(Objects.equals(previous.sampleOrderId,doc.sampleOrderId)
                && Objects.equals(previous.sampleOrderVersion,doc.sampleOrderVersion)
                && Objects.equals(previous.processId,doc.processId) && Objects.equals(previous.factoryId,doc.factoryId),
                "样单来源、工厂和外发工序不可改挂，请作废后重新转单");
    }

    /**
     * 核对全部产出主键、版本、配码及数量。样单财审和送厂登记仅推进单头版本，不修改原配码。
     * @param source 当前已审且在操作范围内的来源
     * @param doc 加工单及其服务端来源
     * @param rows 待保存、审批或调整的全部行
     */
    static void verify(SampleProcessingVO source, CooperationDocument doc, List<CooperationLine> rows) {
        check(CooperationKind.process.name().equals(doc.kind) && source.id().equals(doc.sampleOrderId)
                && doc.sampleOrderVersion!=null && source.version()>=doc.sampleOrderVersion
                && doc.productionId==null && doc.mpsId==null && doc.sourceId==null && doc.autoTriggerId==null,
                "样单转外协不能混用生产单、制单或其他来源");
        check(doc.factoryId!=null && doc.processId!=null
                && (source.factoryId()==null || source.factoryId().equals(doc.factoryId)),
                "请选择有效外发工序和加工厂，并保留样单已指定的工厂");
        var byId=new HashMap<Long,SampleProcessingVO.Line>();
        for (var line:source.lines()) {
            // 不以款色尺码归并同名行。
            check(byId.put(line.id(),line)==null,"样单配码主键重复，请核对原单");
        }
        check(!byId.isEmpty(),"原样单缺少配码");
        for (var row:rows) {
            check(row.productionLineId==null && row.sourceLineId==null && row.sourceBomId==null && row.mpsLineId==null,
                    "样单产出与用料不能混用其他来源行");
            if ("BOM".equals(row.lineType)) {
                check(row.sampleLineId==null && row.sampleLineVersion==null,"样单产出不能改为原料行");
                continue;
            }
            var line=byId.remove(row.sampleLineId);
            check("OUTPUT".equals(row.lineType) && line!=null && line.version().equals(row.sampleLineVersion)
                    && source.styleId().equals(row.styleId) && line.color().equals(row.color)
                    && line.size().equals(row.size) && row.quantity!=null
                    && new BigDecimal(line.quantity()).compareTo(row.quantity)==0,
                    "样单产出行已变化，不能增删、重复或更改原配码、款号和件数");
        }
        check(byId.isEmpty(),"请保留原样单所有产出行");
    }
}
