package com.diluxue.diplus.boot.module.business.externalrecord.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 外部已办记录数据访问。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Mapper
public interface ExternalRecordDao extends BaseMapper<ExternalRecordEntity> {

    /**
     * 由可信专属账号解析公开应用标识。禁用应用即使有未完成请求也不能接收新单。
     *
     * @param account 调用网关绑定的专属账号
     * @return 有效应用公开标识，不读取密钥或配置内容
     */
    @Select("SELECT app_id FROM open_app WHERE account_id = #{account} AND enabled = 1")
    String appId(@Param("account") Long account);
}
