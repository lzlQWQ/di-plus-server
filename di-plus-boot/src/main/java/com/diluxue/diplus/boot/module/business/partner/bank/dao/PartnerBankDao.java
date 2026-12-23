package com.diluxue.diplus.boot.module.business.partner.bank.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 往来单位银行目录数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerBankDao extends BaseMapper<PartnerBankEntity> {

    /**
     * 按主键锁定未删除的银行目录行，使银行删除与账户开户/换选银行串行化执行。
     *
     * @param id 银行目录主键 ID
     * @return 已锁定的有效银行目录实体；不存在或已删除时返回 {@code null}
     */
    PartnerBankEntity lockById(@Param("id") Long id);

    /**
     * 检查目标银行目录是否被任意有效收款账户引用（含按银行 ID 绑定及未绑定目录的遗留三项文本组合匹配）。
     *
     * @param bank 已锁定的银行目录实体
     * @return 存在有效收款账户引用返回 {@code true}，否则返回 {@code false}
     */
    boolean hasReferences(@Param("bank") PartnerBankEntity bank);

    /**
     * 按主键与预期版本号执行银行目录逻辑删除并递增乐观锁版本号。
     *
     * @param id              银行目录主键 ID
     * @param expectedVersion 期望的旧版本号
     * @param updateBy        操作人用户 ID
     * @param updateTime      操作时间
     * @return 受影响行数，正常为 1
     */
    int logicDelete(@Param("id") Long id,
                    @Param("expectedVersion") Integer expectedVersion,
                    @Param("updateBy") Long updateBy,
                    @Param("updateTime") LocalDateTime updateTime);
}
