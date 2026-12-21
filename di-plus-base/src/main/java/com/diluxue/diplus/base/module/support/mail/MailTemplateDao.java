package com.diluxue.diplus.base.module.support.mail;


import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.module.support.mail.domain.MailTemplateEntity;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Component;

/**
 * 邮件模板
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface MailTemplateDao extends BaseMapper<MailTemplateEntity> {

}
