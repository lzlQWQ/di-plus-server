package com.diluxue.diplus.boot.module.business.dispatch.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;

/**
 * 计划按日期与执行状态筛选，显示名和单号参与表头排序。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "dispatchJob", value = {
        "number", "status", "planDate", "ticketNumber:ticketId", "employeeName:employeeId", "processName:processId",
        "planQuantity", "quantity", "onlineAt", "offlineAt", "sentAt", "receivedAt", "receiverName:receiverId",
        "receivedQuantity:quantity", "reworkQuantity", "repairedQuantity:reworkQuantity", "reason", "remark", "createTime", "updateTime"})
public class DispatchQueryDTO extends ExtensionQuery {
    /** 生产订单进度下钻，仅按真实制单配码行定位工票。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long productionId;
    /** 开放应用显式请求关联资料时须额外复核员工、班组、仓库与库位路径。 */
    private Boolean handoverDetails;
    /** 扫描工票或派工号。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 车间日计划所属日。 */
    private LocalDate planDate;
    /** 派工执行状态，见 {@link DispatchStatus}。 */
    private DispatchStatus status;

    /** 从枚举生成状态文字 -> 绑定受控表头 -> 同值按建档时间与主键稳定排序。 */
    public void applyHeaders(LambdaQueryWrapper<DispatchEntity> query) {
        // 中文状态由枚举生成，不接受来自页面的 SQL 表达式。
        String states = Arrays.stream(DispatchStatus.values())
                .map(state -> " WHEN '" + state.name() + "' THEN '" + state.getDesc() + "'")
                .collect(Collectors.joining("", "(CASE status", " END)"));
        // 主表显示文本与建档时保存的业务值一致，来源权限另行收敛。
        Map<String, SFunction<DispatchEntity, ?>> columns = Map.ofEntries(
                Map.entry("number", DispatchEntity::getNumber),
                Map.entry("planDate", DispatchEntity::getPlanDate),
                Map.entry("ticketNumber", DispatchEntity::getTicketNumber),
                Map.entry("employeeName", DispatchEntity::getEmployeeName),
                Map.entry("processName", DispatchEntity::getProcessName),
                Map.entry("planQuantity", DispatchEntity::getPlanQuantity),
                Map.entry("quantity", DispatchEntity::getQuantity),
                Map.entry("onlineAt", DispatchEntity::getOnlineAt),
                Map.entry("offlineAt", DispatchEntity::getOfflineAt),
                Map.entry("sentAt", DispatchEntity::getSentAt),
                Map.entry("receivedAt", DispatchEntity::getReceivedAt),
                Map.entry("receivedQuantity", DispatchEntity::getReceivedQuantity),
                Map.entry("repairedQuantity", DispatchEntity::getRepairedQuantity),
                Map.entry("receiverName", DispatchEntity::getReceiverName),
                Map.entry("reworkQuantity", DispatchEntity::getReworkQuantity),
                Map.entry("reason", DispatchEntity::getReason),
                Map.entry("remark", DispatchEntity::getRemark),
                Map.entry("createTime", DispatchEntity::getCreateTime),
                Map.entry("updateTime", DispatchEntity::getUpdateTime));
        // 授权先于分页。
        PageUtil.applyHeaders(this, query, columns, Map.of("status", states));
        query.orderByDesc(DispatchEntity::getCreateTime, DispatchEntity::getId);
    }
}
