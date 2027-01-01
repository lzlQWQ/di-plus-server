package com.diluxue.diplus.boot.module.business.workpay.hours.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 计时工单持久化与事务内变更快照。
 * @author Codex
 * @since 2026/12/31
 */
@Mapper
public interface WorkHoursDao extends BaseMapper<WorkHoursEntity>, DataChangeLogSnapshotProvider {


    /** 调用方已持员工锁。按员工和有效月份读当前月结状态，不依赖是否计入绩效。 */
    @Select("SELECT EXISTS(SELECT 1 FROM workpay_sheet WHERE employee_id=#{employee} AND active_month=#{month} AND status='POSTED')")
    boolean posted(@Param("employee") Long employee, @Param("month") String month);

    /** 仅检查有效工资上的旧式手填工时，不暴露该工资的主键和金额。 */
    @Select("""
            SELECT EXISTS(SELECT 1 FROM workpay_sheet s JOIN workpay_item i ON i.sheet_id=s.id AND i.deleted=0
             WHERE s.employee_id=#{employee} AND s.active_month=#{month} AND i.kind='HOURS')
            """)
    boolean manual(@Param("employee") Long employee, @Param("month") String month);

    /** 员工锁内逐月核对未结清的工单。未财核或未被该张工资明确接收的工单均阻断月结。 */
    @Select("""
            SELECT EXISTS(SELECT 1 FROM workpay_hours h
             WHERE h.employee_id=#{employee} AND h.work_date BETWEEN #{first} AND #{last} AND h.deleted=0 AND h.status<>'VOID'
               AND (h.status<>'FINANCED' OR NOT EXISTS(SELECT 1 FROM workpay_item i WHERE i.kind='TIMED' AND i.deleted=0
                    AND i.active_source_id=h.id AND i.sheet_id=#{sheet})))
            """)
    boolean unsettled(@Param("employee") Long employee, @Param("first") java.time.LocalDate first,
                      @Param("last") java.time.LocalDate last, @Param("sheet") Long sheet);

    /** 同一员工、同一计划工序的派工或质检计件一旦被工资占用，不再允许同段工作生成计时。 */
    @Select("""
            SELECT EXISTS(SELECT 1 FROM dispatch_job d JOIN cutting_ticket c ON c.id=d.ticket_id
              WHERE c.plan_id=#{plan} AND d.process_id=#{operation} AND d.employee_id=#{employee}
                AND (EXISTS(SELECT 1 FROM workpay_item i WHERE i.kind='DISPATCH' AND i.deleted=0 AND i.active_source_id=d.id)
                  OR EXISTS(SELECT 1 FROM quality_workshop q JOIN workpay_item i ON i.active_source_id=q.id
                      AND i.kind='QUALITY' AND i.deleted=0 WHERE q.dispatch_id=d.id)))
            """)
    boolean piecePaid(@Param("employee") Long employee, @Param("plan") Long plan, @Param("operation") Long operation);

    /** 按真实的派工或质检关系追溯至工序。员工锁内阻止同一份工作从另一张计件凭证重复领取。 */
    @Select("""
            SELECT EXISTS(SELECT 1 FROM dispatch_job d JOIN cutting_ticket c ON c.id=d.ticket_id
              JOIN workpay_hours h ON h.plan_id=c.plan_id AND h.employee_id=d.employee_id AND h.operation_id=d.process_id
                AND h.deleted=0 AND h.status<>'VOID'
              WHERE d.id=CASE WHEN #{quality} THEN (SELECT q.dispatch_id FROM quality_workshop q WHERE q.id=#{source})
                              ELSE #{source} END)
            """)
    boolean timed(@Param("source") Long source, @Param("quality") boolean quality);

    /**
     * 核对类型值 -> 仅为计时工单提供审计。
     * @param businessType 审计框架分派的业务类型
     * @return 类型不符时返回 false，由框架选用其他业务提供者
     */
    @Override
    default boolean supports(int businessType) {
        // 不与其他业务的同号记录混用。
        return businessType == DataChangeLogBusinessTypeEnum.WORK_HOURS_VALUE;
    }

    /**
     * 按真实主键读取当次记录 -> 保留版本，删除或缺失返回空，不记录名称、关联键和动态值。
     * @param id 当前事务处理的工单主键
     * @return 可见记录的当前版本，缺失时返回空，读取错误由审计事务处理
     */
    @Override
    default Map<String, Object> snapshot(Long id) {
        // 仅内部切面使用，禁止将投影作为业务查询结果。
        var row = selectById(id);
        return row == null ? null : Map.of("version", row.getVersion());
    }
}
