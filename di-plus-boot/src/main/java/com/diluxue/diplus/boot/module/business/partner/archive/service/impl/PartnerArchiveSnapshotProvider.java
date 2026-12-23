package com.diluxue.diplus.boot.module.business.partner.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 往来单位档案数据变更审计安全快照提供器。
 *
 * <p>同时承接加工厂档案（4）与供应商档案（5）的审计快照读取；仅投影带中文标签的安全摘要列，
 * 不加载联系方式、银行账号、地址及文件标识等敏感或受限列，确保敏感值不会进入审计快照。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Component
@RequiredArgsConstructor
public class PartnerArchiveSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final PartnerArchiveDao partnerArchiveDao;

    /**
     * 判断当前快照提供器是否支持指定往来单位档案审计业务类型。
     *
     * <p>执行流程：步骤一 -> 判断传入业务类型编码是否为加工厂档案或供应商档案编译期编码并返回结果。</p>
     *
     * @param businessType 审计业务类型编码
     * @return 匹配加工厂档案或供应商档案返回 {@code true}
     */
    @Override
    public boolean supports(int businessType) {
        // 仅承接往来单位加工厂与供应商档案两类审计业务，不抢占其他模块快照
        return businessType == DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE
                || businessType == DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_VALUE;
    }

    /**
     * 按主键读取往来单位档案的最小安全白名单只读快照。
     *
     * <p>执行流程：步骤一 -> 目标主键为空时直接返回 null ->
     * 步骤二 -> 构造仅选择非敏感标注列的单表只读查询并按主键返回当前记录，不产生任何权限或写入副作用。</p>
     *
     * @param targetDataId 往来单位档案主键标识
     * @return 仅含安全标注列的档案快照实体；记录不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 仅投影基础标识、名称、状态、备用字段与版本号等安全白名单列，物理隔离联系方式、银行账号与文件 ID
        return partnerArchiveDao.selectOne(Wrappers.<PartnerArchiveEntity>lambdaQuery()
                .select(
                        PartnerArchiveEntity::getId,
                        PartnerArchiveEntity::getArchiveType,
                        PartnerArchiveEntity::getCode,
                        PartnerArchiveEntity::getExternalCode,
                        PartnerArchiveEntity::getName,
                        PartnerArchiveEntity::getShortName,
                        PartnerArchiveEntity::getExtendStr1,
                        PartnerArchiveEntity::getExtendStr2,
                        PartnerArchiveEntity::getExtendStr3,
                        PartnerArchiveEntity::getStatus,
                        PartnerArchiveEntity::getVersion
                )
                .eq(PartnerArchiveEntity::getId, targetDataId));
    }
}
