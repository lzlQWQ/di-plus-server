package com.diluxue.diplus.boot.module.business.partner.factory.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 加工厂与加工类型多选关系持久化实体，映射 {@code partner_factory_type} 表。
 *
 * <p>加工厂可多选加工类型，按首次选择顺序从 1 连续保存 {@code sort_order}；
 * 同一加工厂与同一加工类型通过唯一键 {@code uk_factory_type (factory_id, type_id)} 唯一约束，
 * 供加工类型删除引用校验及加工厂档案同步维护共用。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_factory_type")
public class PartnerFactoryTypeEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 加工厂档案 ID，逻辑关联 {@code partner_factory.id}。 */
    @SerializeAsString
    private Long factoryId;

    /** 加工类型字典项 ID，逻辑关联专管字典 {@code partner_factory_type} 下的 {@code dict_data.id}。 */
    @SerializeAsString
    private Long typeId;

    /** 加工类型选择顺序号，从 1 起连续递增。 */
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
