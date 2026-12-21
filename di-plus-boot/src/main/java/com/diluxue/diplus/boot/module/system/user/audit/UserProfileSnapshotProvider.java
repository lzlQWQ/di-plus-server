package com.diluxue.diplus.boot.module.system.user.audit;

import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserProfileVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 本人资料白名单快照，身份证不离开服务。
 *
 * @author wwm
 * @date 2026-11-09
 */
@Component
@RequiredArgsConstructor
public class UserProfileSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final UserService userService;

    /**
     * 匹配本人资料审计。
     *
     * 执行流程：步骤一 -> 比较唯一类型。
     *
     * @param type 编码
     * @return 是否匹配
     */
    @Override
    public boolean supports(int type) {
        // 不与管理员通用账号维护日志抢占快照。
        return DataChangeLogBusinessTypeEnum.USER_PROFILE.equalsValue(type);
    }

    /**
     * 读取安全快照。
     *
     * 执行流程：步骤一 -> 按主键读取基础资料所需的最小字段，不存在时返回空；
     * 步骤二 -> 映射基础资料白名单字段；
     * 步骤三 -> 返回不包含原始身份内容的快照。
     *
     * @param id 账号主键
     * @return 安全快照
     */
    @Override
    public Object snapshot(Long id) {
        // 仅查询当前基础资料，避免读取会员认证资料。
        UserEntity account = userService.lambdaQuery().select(UserEntity::getId, UserEntity::getNickname,
                UserEntity::getPhone, UserEntity::getAvatar, UserEntity::getGender).eq(UserEntity::getId, id).one();
        if (account == null) {
            return null;
        }
        // 使用明确VO，避免完整实体中的凭据进入变更事件。
        return BeanUtil.copy(account, UserProfileVO.class);
    }
}
