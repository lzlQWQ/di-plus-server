package com.diluxue.diplus.boot.module.business.partner.archive.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveCategoryEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 往来单位档案主表及同域关联数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerArchiveDao extends BaseMapper<PartnerArchiveEntity> {

    /**
     * 按可信身份对有效档案执行范围锁定读（含空范围插入间隙），供可重复读事务内名称与启用简称查重使用。
     *
     * @param archiveType 可信档案身份编码（1 供应商，2 加工厂）
     * @return 按主键升序锁定的同身份有效档案查重行列表
     */
    List<PartnerArchiveEntity> lockIdentityRange(@Param("archiveType") Integer archiveType);

    /**
     * 按可信身份与主键锁定单条有效往来单位档案，不在 XML 直接映射 {@code other_contacts} 泛型集合。
     *
     * @param archiveType 可信档案身份编码（1 供应商，2 加工厂）
     * @param id          档案主键标识
     * @return 已锁定的有效档案主表记录；不存在、已删除或身份不匹配时返回 {@code null}
     */
    PartnerArchiveEntity selectForUpdate(@Param("archiveType") Integer archiveType, @Param("id") Long id);

    /**
     * 按稳定主键顺序锁定指定身份下全部有效分类节点，用于挂靠分类时与分类删除操作共用行锁。
     *
     * @param categoryType 可信分类身份编码（1 供应商分类，2 加工厂分类）
     * @param categoryIds  去重后的目标分类主键列表
     * @return 实际存在且属于当前身份的有效分类主键列表
     */
    List<Long> lockValidCategoryIds(@Param("categoryType") Integer categoryType,
                                    @Param("categoryIds") List<Long> categoryIds);

    /**
     * 按稳定主键顺序锁定指定档案下全部历史及有效分类关系行（显式包含已逻辑删除行），
     * 供分类重选时恢复原键以防 {@code uk_archive_category} 唯一键冲突。
     *
     * @param archiveId 档案主键标识
     * @return 含有效与已逻辑删除状态的全部关系记录
     */
    List<PartnerArchiveCategoryEntity> selectAllCategoriesForUpdate(@Param("archiveId") Long archiveId);

    /**
     * 恢复已逻辑删除的档案分类关系行并更新顺序号与乐观锁版本号。
     *
     * @param id              关系行主键标识
     * @param sortOrder       新选择顺序号（从 1 起）
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示恢复成功）
     */
    int restoreArchiveCategory(@Param("id") Long id,
                               @Param("sortOrder") Integer sortOrder,
                               @Param("expectedVersion") Integer expectedVersion,
                               @Param("updateBy") Long updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    /**
     * 当主表字段未变但分类等关联关系发生变化时，按旧版本号推进主表乐观锁版本号。
     *
     * @param archiveType     可信档案身份编码
     * @param id              档案主键标识
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示版本推进成功）
     */
    int bumpVersion(@Param("archiveType") Integer archiveType,
                    @Param("id") Long id,
                    @Param("expectedVersion") Integer expectedVersion,
                    @Param("updateBy") Long updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * 反查当前有效引用指定文件的全部往来单位档案主表记录（覆盖三张基本图片、供应商主附件及有效供应商附件行）。
     *
     * @param fileId 公共文件主键标识
     * @return 引用该文件的有效往来单位档案列表（含最小归属及图片位字段）
     */
    List<PartnerArchiveEntity> findFileOwners(@Param("fileId") Long fileId);

    /**
     * 反查将指定文件作为基本资料主附件的有效供应商档案主键列表。
     *
     * @param fileId 公共文件主键标识
     * @return 有效供应商档案主键列表
     */
    List<Long> findSupplierMainAttachmentOwners(@Param("fileId") Long fileId);

    /**
     * 反查在供应商附件列表中有效引用指定文件的供应商档案主键列表（仅限供应商归属且不含协议与变更单附件）。
     *
     * @param fileId 公共文件主键标识
     * @return 有效供应商档案主键列表
     */
    List<Long> findSupplierAttachmentListOwners(@Param("fileId") Long fileId);

    /**
     * 检查目标档案是否存在另一身份的有效扩展记录，防止双重身份扩展数据进入写链路。
     *
     * @param archiveType 可信档案身份编码（1 供应商查 partner_factory，2 加工厂查 partner_supplier）
     * @param id          档案主键标识
     * @return 存在对侧有效扩展记录返回 {@code true}
     */
    boolean existsOppositeExtension(@Param("archiveType") Integer archiveType, @Param("id") Long id);

    /**
     * 按可信身份锁定本侧有效扩展表记录并返回乐观锁版本号，供父档及下挂收款账户写入口核对两级版本。
     *
     * @param archiveType 可信档案身份编码（1 供应商锁 partner_supplier，2 加工厂锁 partner_factory）
     * @param id          档案主键标识
     * @return 已锁定的本侧扩展表版本号；扩展记录缺失或已删除时返回 {@code null}
     */
    Integer selectExtensionVersionForUpdate(@Param("archiveType") Integer archiveType, @Param("id") Long id);

    /**
     * 检查指定文件是否曾被任意往来单位档案图片、供应商主附件或附件表记录引用（含已删除或非供应商归属记录），
     * 用于严格区分未绑定的临时上传文件与已解除或已删除的历史业务文件。
     *
     * @param fileId 公共文件主键标识
     * @return 存在任意绑定记录返回 {@code true}
     */
    boolean hasAnyFileBinding(@Param("fileId") Long fileId);
    /** 主档加锁后判断 SRM 准入状态，禁止绕过整档审批或改码。 */
    Long admitted(@Param("archiveId") Long archiveId);
}
