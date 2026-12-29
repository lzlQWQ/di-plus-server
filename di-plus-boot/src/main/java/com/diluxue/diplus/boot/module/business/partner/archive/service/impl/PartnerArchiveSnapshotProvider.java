package com.diluxue.diplus.boot.module.business.partner.archive.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.dao.PartnerFactoryDao;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 往来单位档案数据变更审计安全快照提供器。
 *
 * <p>同时承接加工厂档案（4）与供应商档案（5）的审计快照读取；仅投影带中文标签的安全摘要列
 * 及加工厂客户绑定扩展列（{@code isGenCustomer}、{@code customerId}），
 * 不加载联系方式、银行账号、地址及文件标识等敏感或受限列，确保敏感值不会进入审计快照。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Component
public class PartnerArchiveSnapshotProvider implements DataChangeLogSnapshotProvider {

    private final PartnerArchiveDao partnerArchiveDao;
    private final PartnerFactoryDao partnerFactoryDao;

    /**
     * 供 Spring 注入主档与加工厂扩展 DAO 的完整构造方法。
     *
     * <p>执行流程：步骤一 -> 保存主档 DAO 与加工厂扩展 DAO 引用。</p>
     *
     * @param partnerArchiveDao 往来单位主档 DAO
     * @param partnerFactoryDao 加工厂扩展 DAO
     */
    @Autowired
    public PartnerArchiveSnapshotProvider(PartnerArchiveDao partnerArchiveDao, PartnerFactoryDao partnerFactoryDao) {
        this.partnerArchiveDao = partnerArchiveDao;
        this.partnerFactoryDao = partnerFactoryDao;
    }

    /**
     * 兼容仅校验主档快照场景的单参构造方法。
     *
     * <p>执行流程：步骤一 -> 委托双参构造，将加工厂扩展 DAO 置为空。</p>
     *
     * @param partnerArchiveDao 往来单位主档 DAO
     */
    public PartnerArchiveSnapshotProvider(PartnerArchiveDao partnerArchiveDao) {
        this(partnerArchiveDao, null);
    }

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
     * 按主键读取往来单位档案的最小安全白名单只读快照（加工厂同步补读生成客户绑定字段）。
     *
     * <p>执行流程：步骤一 -> 目标主键为空时直接返回 null ->
     * 步骤二 -> 构造仅选择非敏感标注列的单表只读查询并按主键读取主档 ->
     * 步骤三 -> 若为加工厂身份且已注入扩展 DAO，补读 isGenCustomer 与 customerId 组装加工厂安全快照返回。</p>
     *
     * @param targetDataId 往来单位档案主键标识
     * @return 仅含安全标注列的档案快照对象；记录不存在时返回 {@code null}
     */
    @Override
    public Object snapshot(Long targetDataId) {
        if (targetDataId == null) {
            return null;
        }
        // 仅投影基础标识、名称、状态、备用字段与版本号等安全白名单列，物理隔离联系方式、银行账号与文件 ID
        PartnerArchiveEntity archive = partnerArchiveDao.selectOne(Wrappers.<PartnerArchiveEntity>lambdaQuery()
                .select(
                        PartnerArchiveEntity::getId,
                        PartnerArchiveEntity::getArchiveType,
                        PartnerArchiveEntity::getCode,
                        PartnerArchiveEntity::getExternalCode,
                        PartnerArchiveEntity::getExternalMode,
                        PartnerArchiveEntity::getName,
                        PartnerArchiveEntity::getShortName,
                        PartnerArchiveEntity::getExtendStr1,
                        PartnerArchiveEntity::getExtendStr2,
                        PartnerArchiveEntity::getExtendStr3,
                        PartnerArchiveEntity::getStatus,
                        PartnerArchiveEntity::getVersion
                )
                .eq(PartnerArchiveEntity::getId, targetDataId));
        if (archive == null) {
            return null;
        }
        if (partnerFactoryDao == null
                || !Objects.equals(archive.getArchiveType(), PartnerArchiveEnum.FACTORY.getValue())) {
            return archive;
        }
        // 加工厂快照补充读取客户绑定单一事实源 customerId，并由 customerId IS NOT NULL 派生 isGenCustomer
        PartnerFactoryEntity ext = partnerFactoryDao.selectOne(Wrappers.<PartnerFactoryEntity>lambdaQuery()
                .select(
                        PartnerFactoryEntity::getId,
                        PartnerFactoryEntity::getCustomerId
                )
                .eq(PartnerFactoryEntity::getId, targetDataId));
        PartnerFactorySnapshot snapshot = new PartnerFactorySnapshot();
        snapshot.setId(archive.getId());
        snapshot.setArchiveType(archive.getArchiveType());
        snapshot.setCode(archive.getCode());
        snapshot.setExternalCode(archive.getExternalCode());
        snapshot.setName(archive.getName());
        snapshot.setShortName(archive.getShortName());
        snapshot.setExtendStr1(archive.getExtendStr1());
        snapshot.setExtendStr2(archive.getExtendStr2());
        snapshot.setExtendStr3(archive.getExtendStr3());
        snapshot.setStatus(archive.getStatus());
        snapshot.setVersion(archive.getVersion());
        if (ext != null) {
            snapshot.setCustomerId(ext.getCustomerId());
            snapshot.setIsGenCustomer(ext.getCustomerId() != null
                    ? PartnerArchiveEnum.FLAG_YES : PartnerArchiveEnum.FLAG_NO);
        }
        return snapshot;
    }

    /**
     * 加工厂安全审计快照模型（合并主档安全白名单列与客户绑定扩展列）。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    static class PartnerFactorySnapshot {

        /** 主键 ID。 */
        @SerializeAsString
        @DataChangeLogFieldLabel("主键ID")
        private Long id;

        /** 档案身份类型。 */
        @DataChangeLogFieldLabel("档案类型")
        private Integer archiveType;

        /** 加工厂编码。 */
        @DataChangeLogFieldLabel("编码")
        private String code;

        /** 外部编码。 */
        @DataChangeLogFieldLabel("外部编码")
        private String externalCode;

        /** 加工厂名称。 */
        @DataChangeLogFieldLabel("名称")
        private String name;

        /** 加工厂简称。 */
        @DataChangeLogFieldLabel("简称")
        private String shortName;

        /** 备用字段 1。 */
        @DataChangeLogFieldLabel("备用字段1")
        private String extendStr1;

        /** 备用字段 2。 */
        @DataChangeLogFieldLabel("备用字段2")
        private String extendStr2;

        /** 备用字段 3。 */
        @DataChangeLogFieldLabel("备用字段3")
        private String extendStr3;

        /** 启停状态。 */
        @DataChangeLogFieldLabel("状态")
        private Integer status;

        /** 主表版本号。 */
        @DataChangeLogFieldLabel("版本号")
        private Integer version;

        /** 是否生成客户标志（0 否、1 是）。 */
        @DataChangeLogFieldLabel("是否生成客户")
        private Integer isGenCustomer;

        /** 关联客户主键 ID。 */
        @SerializeAsString
        @DataChangeLogFieldLabel("关联客户")
        private Long customerId;
    }
}
