package com.diluxue.diplus.base.module.support.message.service.impl;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageTemplateEnum;
import com.diluxue.diplus.base.module.support.message.dao.BusinessMessageDao;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageEntity;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageVO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageTemplateSendDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/** 基础消息服务，仅负责消息自身持久化和接收者隔离。 @author lzl @since 2026/09/22 */
@Service
@Slf4j
public class BusinessMessageServiceImpl extends ServiceImpl<BusinessMessageDao, BusinessMessageEntity> implements BusinessMessageService {
    @Resource
    private ResolvedDataScope.EmployeeNames employeeNames;

    /** 分页查询。执行流程：固定排序 -> 建立分页 -> 查询消息 -> 包装分页。
     * @param queryDTO 查询条件 @return 消息分页 */
    @Override
    public PageResult<BusinessMessageVO> queryPage(BusinessMessageQueryDTO queryDTO) {
        // 排序不可由请求覆盖，统一创建时间降序。
        queryDTO.setSortItemList(null);
        // 复用分页边界与总数配置。
        Page<BusinessMessageVO> page = PageUtil.convert2PageQuery(queryDTO);
        // 现有 Mapper 保持搜索词与日期过滤契约。
        List<BusinessMessageVO> list = super.baseMapper.queryPage(page, queryDTO, employeeNames.employeeNameScope());
        // 返回消息分页元数据。
        return PageUtil.convert2PageResult(page, list);
    }
    /** 查询本人消息。执行流程：获取可信身份 -> 覆盖接收者条件 -> 执行分页。
     * @param queryDTO 筛选条件 @return 仅本人消息 */
    @Override
    public PageResult<BusinessMessageVO> queryMyPage(BusinessMessageQueryDTO queryDTO) {
        // 认证用户缺失时拒绝查询，禁止退化成无接收者条件。
        RequestUser user = requireUser();
        // 覆盖客户端提交的接收者，防止跨用户读取。
        queryDTO.setReceiverUserId(user.getUserId());
        queryDTO.setReceiverUserType(user.getUserType().getValue());
        // 复用同一查询并保留个人列表总数。
        return queryPage(queryDTO);
    }
    /** 统计未读。执行流程：按用户类型及主键约束 -> 统计有效未读记录。
     * @param userType 接收类型 @param userId 接收主键 @return 未读数 */
    @Override
    public Long getUnreadCount(UserTypeEnum userType, Long userId) {
        // 接收者条件始终同时生效。
        return super.lambdaQuery().eq(BusinessMessageEntity::getReceiverUserType, userType.getValue())
                .eq(BusinessMessageEntity::getReceiverUserId, userId).eq(BusinessMessageEntity::getReadFlag, false).count();
    }
    /** 统计本人未读。执行流程：读取身份 -> 调用限定接收者的统计。
     * @return 未读数 */
    @Override
    public Long getMyUnreadCount() {
        // 身份必须来自认证上下文。
        RequestUser user = requireUser();
        // 统计只覆盖当前接收人。
        return getUnreadCount(user.getUserType(), user.getUserId());
    }
    /** 标记本人已读。执行流程：获取身份 -> 调用限定接收者的更新。
     * @param messageId 消息标识 */
    @Override
    public void markMyRead(Long messageId) {
        // 读取当前可信接收者信息。
        RequestUser user = requireUser();
        // 更新方法在 SQL 内再次约束接收者。
        updateReadFlag(messageId, user.getUserType(), user.getUserId());
    }
    /** 更新已读状态。执行流程：带接收者条件更新未读记录 -> 未更新时校验是否本人已读；非法消息抛错。
     * @param messageId 消息标识 @param userType 接收类型 @param receiverUserId 接收主键 */
    @Override
    public void updateReadFlag(Long messageId, UserTypeEnum userType, Long receiverUserId) {
        // 数据库同时校验归属与未读状态，保留首次阅读时间。
        boolean updated = super.lambdaUpdate().eq(BusinessMessageEntity::getId, messageId)
                .eq(BusinessMessageEntity::getReceiverUserType, userType.getValue())
                .eq(BusinessMessageEntity::getReceiverUserId, receiverUserId).eq(BusinessMessageEntity::getReadFlag, false)
                .set(BusinessMessageEntity::getReadFlag, true).set(BusinessMessageEntity::getReadTime, DateUtil.now()).update();
        // 重复阅读本人有效记录幂等成功，越权或不存在明确失败。
        if (!updated && super.lambdaQuery().eq(BusinessMessageEntity::getId, messageId)
                .eq(BusinessMessageEntity::getReceiverUserType, userType.getValue())
                .eq(BusinessMessageEntity::getReceiverUserId, receiverUserId).count() == 0) {
            throw failure("消息不存在或无权访问");
        }
        // 日志不包含正文及接收人个人资料。
        log.info("业务消息 - 标记已读, messageId: {}", messageId);
    }
    /** 模板发送。执行流程：逐项解析模板 -> 组装固定渠道和业务类型 -> 原子保存。
     * @param forms 模板参数 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendTemplateMessage(BusinessMessageTemplateSendDTO... forms) {
        // 汇总模板消息，避免各接收者分别提交。
        List<BusinessMessageSendDTO> messages = new ArrayList<>();
        for (BusinessMessageTemplateSendDTO form : forms) {
            // 模板编码由公共枚举集中登记。
            BusinessMessageTemplateEnum template = form.getMessageTemplateEnum();
            if (template == null) { throw failure("消息模板不能为空"); }
            // 按模板参数替换文案，业务类型不能由模板调用方覆盖。
            BusinessMessageSendDTO message = new BusinessMessageSendDTO();
            // 固定站内信，历史渠道不可新发。
            message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
            message.setBusinessType(template.getBusinessType().getValue());
            // 使用指定接收者与业务关联信息。
            message.setReceiverUserType(form.getReceiverUserType().getValue());
            message.setReceiverUserId(form.getReceiverUserId());
            message.setDataId(form.getDataId());
            // 套用模板标题和正文。
            message.setTitle(template.getDesc());
            message.setContent(new StringSubstitutor(form.getContentParam()).replace(template.getContent()));
            // 保存到本轮批次，统一进入发送校验。
            messages.add(message);
        }
        // 当前事务覆盖整个模板批次。
        sendMessage(messages);
    }
    /** 可变参数发送。执行流程：转换集合 -> 原子批量写入。
     * @param forms 消息参数 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendMessage(BusinessMessageSendDTO... forms) {
        // 复用同一消息校验与持久化逻辑。
        sendMessage(Arrays.asList(forms));
    }
    /** 手工发送。执行流程：覆盖渠道和通用类型 -> 原子保存。
     * @param messages 手工消息 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendManualMessage(List<BusinessMessageSendDTO> messages) {
        for (BusinessMessageSendDTO message : messages) {
            // 管理端手工发送不能伪装历史渠道或业务通知。
            message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
            message.setBusinessType(BusinessMessageBusinessTypeEnum.GENERAL.getValue());
        }
        // 手工批次遵循同一事务原子性。
        sendMessage(messages);
    }
    /** 批量发送。执行流程：校验所有输入 -> 构造未读实体 -> 批量写入；任一失败回滚。
     * @param messages 待发消息 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendMessage(List<BusinessMessageSendDTO> messages) {
        // 构造完整批次后才进入数据库写入。
        List<BusinessMessageEntity> entities = new ArrayList<>();
        for (BusinessMessageSendDTO message : messages) {
            // 复用统一 Bean 校验，包括标题、正文与接收者必填项。
            String invalid = BeanUtil.verify(message);
            if (invalid != null) { throw failure(invalid); }
            // 精确校验当前发送渠道与已定义业务类型。
            if (!BusinessMessageChannelEnum.MAIL.getValue().equals(message.getMessageChannel())
                    || BusinessMessageBusinessTypeEnum.fromValue(message.getBusinessType()) == null) {
                throw failure("不支持的消息渠道或业务类型");
            }
            // 单独实体确保不持久化客户端附带的额外字段。
            BusinessMessageEntity entity = BeanUtil.copy(message, BusinessMessageEntity.class);
            // 无业务关联时保留数据库空值，而非字符串 null。
            entity.setDataId(message.getDataId() == null ? null : String.valueOf(message.getDataId()));
            // 所有新消息初始未读，客户端不能覆盖。
            entity.setReadFlag(false);
            // 累积待写实体，主键与审计字段由框架生成。
            entities.add(entity);
        }
        if (!entities.isEmpty()) {
            // 使用同一事务写入全部接收人，失败不得伪成功。
            if (!super.saveBatch(entities)) { throw failure("消息写入失败"); }
        }
        // 仅记录本轮条数。
        log.info("业务消息 - 批次发送完成, count: {}", entities.size());
    }
    /** 删除消息。执行流程：校验标识 -> 逻辑删除 -> 返回成功。
     * @param messageId 消息标识 @return 空成功结果 */
    @Override
    public String delete(Long messageId) {
        if (messageId == null) { throw failure("消息标识不能为空"); }
        // 框架根据全局配置执行逻辑删除。
        super.removeById(messageId);
        // 记录非敏感主键便于定位操作。
        log.info("业务消息 - 删除完成, messageId: {}", messageId);
        return null;
    }
    /** 获取认证身份。执行流程：读取上下文 -> 校验身份完整性 -> 返回可信用户。
     * @return 认证用户，未登录抛出异常 */
    private RequestUser requireUser() {
        // 使用框架设置的线程认证上下文。
        RequestUser user = RequestUtil.getRequestUser();
        if (user == null || user.getUserId() == null || user.getUserType() == null) { throw failure("用户未登录"); }
        return user;
    }
    /** 构造业务错误。执行流程：记录安全原因 -> 返回统一业务异常。
     * @param reason 失败原因 @return 业务异常 */
    private BusinessException failure(String reason) {
        // 不包含消息正文及接收人资料。
        log.error("业务消息 - 操作失败, reason: {}", reason);
        return new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }
}
