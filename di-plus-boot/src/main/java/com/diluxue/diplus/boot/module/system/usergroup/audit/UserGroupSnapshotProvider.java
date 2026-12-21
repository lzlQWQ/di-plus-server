package com.diluxue.diplus.boot.module.system.usergroup.audit;

import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.system.usergroup.dao.UserGroupDao;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 系统管理用户分组数据变更审计快照提供者。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Component
@RequiredArgsConstructor
public class UserGroupSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final UserGroupDao userGroupDao;

    /**
     * 判断当前快照提供者是否支持用户分组审计业务类型。
     *
     * 执行流程：步骤一 -> 比较传入业务类型编码与 USER_GROUP_VALUE 是否一致并返回结果。
     *
     * @param businessType 审计业务类型编码
     * @return true 表示匹配用户分组审计类型
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接系统管理用户分组业务类型的字段级变更快照读取
        return businessType == DataChangeLogBusinessTypeEnum.USER_GROUP_VALUE;
    }

    /**
     * 按主键读取用户分组只读快照。
     *
     * 执行流程：步骤一 -> 目标主键为空时直接返回 null -> 步骤二 -> 调用持久层按主键查询当前记录返回。
     *
     * @param targetDataId 用户分组主键
     * @return 当前用户分组持久化实体，不存在时返回 null
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 按主键读取只读快照，不触发任何权限过滤或写入副作用
        return userGroupDao.selectById(targetDataId);
    }
}
