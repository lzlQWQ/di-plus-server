package com.diluxue.diplus.base.module.support.message.service;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageEntity;
import com.diluxue.diplus.base.module.support.message.domain.BusinessMessageVO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageTemplateSendDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import java.util.List;
/** 基础消息存储、查询和通用发送，不依赖具体业务领域。 @author lzl @since 2026/09/22 */
public interface BusinessMessageService extends IService<BusinessMessageEntity> {
    /** 查询管理消息。 @param queryDTO 查询条件 @return 分页，数据访问错误向上抛出 */
    PageResult<BusinessMessageVO> queryPage(BusinessMessageQueryDTO queryDTO);
    /** 查询当前用户消息。 @param queryDTO 查询条件 @return 当前用户分页，未登录抛出业务异常 */
    PageResult<BusinessMessageVO> queryMyPage(BusinessMessageQueryDTO queryDTO);
    /** 统计未读消息。 @param userType 接收用户类型 @param userId 接收用户标识 @return 未读数，数据库错误向上抛出 */
    Long getUnreadCount(UserTypeEnum userType, Long userId);
    /** 统计当前用户未读消息。 @return 未读数，未登录抛出业务异常 */
    Long getMyUnreadCount();
    /** 标记本人消息已读。 @param messageId 消息标识，越权不更新且抛出业务异常 */
    void markMyRead(Long messageId);
    /** 按接收者更新已读。 @param messageId 消息标识 @param userType 接收用户类型 @param receiverUserId 接收用户标识，越权抛出业务异常 */
    void updateReadFlag(Long messageId, UserTypeEnum userType, Long receiverUserId);
    /** 按登记模板批量发送。 @param forms 模板参数，无效模板抛出业务异常 */
    void sendTemplateMessage(BusinessMessageTemplateSendDTO... forms);
    /** 批量发送。 @param forms 消息参数，无效类型或写入失败抛出异常 */
    void sendMessage(BusinessMessageSendDTO... forms);
    /** 批量发送并原子保存。 @param messages 消息参数，无效类型或写入失败抛出异常 */
    void sendMessage(List<BusinessMessageSendDTO> messages);
    /** 手工发送固定站内信和通用类型。 @param messages 手工消息，无效接收者或写入失败抛出异常 */
    void sendManualMessage(List<BusinessMessageSendDTO> messages);
    /** 删除消息。 @param messageId 消息标识 @return 空成功结果，无效标识抛出业务异常 */
    String delete(Long messageId);
}
