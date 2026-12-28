package com.diluxue.diplus.boot.module.business.workday.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.workday.dao.WorkdayDao;
import com.diluxue.diplus.boot.module.business.workday.domain.entity.WorkdayEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 批量日期逐条经 Spring 代理登记变更，以外层整批事务为边界。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class WorkdayWriter {
    private final WorkdayDao dao;
    private final PageDesignService design;

    /** 新增日期 -> 检查动态值 -> 返回日志主键，冲突或规则不符整月回滚。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKDAY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "生成工作日历")
    public Long create(WorkdayEntity row, Map<String, List<String>> extensions) {
        // 实体携带主键后才能保存生成时共同填写的扩展值。
        checkWrite(dao.insert(row));
        design.save("workday", row.getId(), extensions, true);
        return row.getId();
    }

    /** 逐日乐观锁 -> 应用扩展值，动态字段权限或版本冲突均中止。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKDAY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#row.id", operation = "维护工作日历")
    public void update(WorkdayEntity row, Map<String, List<String>> extensions) {
        // 由框架更新版本并自动填充操作人，未提交字段不覆写。
        checkWrite(dao.updateById(row));
        design.save("workday", row.getId(), extensions, false);
    }

    /** 写入授权扩展值 -> 值有变动才推进版本，审计只使用日期主记录，不记录扩展值原文。 */
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKDAY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#id", operation = "修改工作日历动态字段")
    public boolean updateExtensions(Long id, Integer version, Map<String, List<String>> extensions) {
        // 同值时不触发审计字段自动填充，前后主记录一致，切面不投递事件。
        if (!design.save("workday", id, extensions, false)) return false;
        // 仅触发框架版本递增和操作人、时间更新，日期性质及备注保持原样。
        var patch = new WorkdayEntity();
        patch.setId(id);
        patch.setVersion(version);
        checkWrite(dao.updateById(patch));
        return true;
    }

    /** 单日应恰好写入一行，受影响行数异常时拒绝整批。 */
    private static void checkWrite(int count) {
        if (count != 1) {
            log.error("工作日历 - 单日更新失败, 影响行数: {}", count);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "日期已变化，请刷新后重试");
        }
    }
}
