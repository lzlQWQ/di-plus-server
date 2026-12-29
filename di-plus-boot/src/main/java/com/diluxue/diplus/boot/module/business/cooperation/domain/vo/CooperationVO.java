package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDateTime;
import java.util.*;

/** 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。 */
public record CooperationVO(@JsonValue Map<String,Object> fields) {
    /** 已授权记录及总数。 */
    public record Listing(long total, List<CooperationVO> list) {}

    /** 受控操作摘要，禁止附带操作者主键、价格、备注及变更前后原文。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 加工用料审核时的可领量。物料和类别来自授权范围下的原始档案。 */
    public record Raw(String sourceLineId, String kind, String materialId, String materialLabel, String spec,
                      String quantity) {}

    /** 本次审核实际需要的输入和后续动作，不能由客户端回传为策略。 */
    public record ApprovalPlan(String inKind, List<Raw> raws, boolean approveIn, boolean postIn,
                               boolean approveOut, boolean postOut, boolean rawFromIn, String planFingerprint) {}
}
