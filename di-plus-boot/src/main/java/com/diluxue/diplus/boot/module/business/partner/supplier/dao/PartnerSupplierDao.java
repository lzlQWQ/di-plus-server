package com.diluxue.diplus.boot.module.business.partner.supplier.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto.query.PartnerSupplierQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerAttachmentEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierPayTypeEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 供应商档案扩展表及本子领域自定义并发锁定与条件更新 DAO。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface PartnerSupplierDao extends BaseMapper<PartnerSupplierEntity> {

    /**
     * 按统一筛选、树分类子树、表头条件及稳定顺序分页查询供应商视图（列表与普通导出共用）。
     *
     * @param page        MyBatis-Plus 分页参数
     * @param query       供应商查询条件与表头筛选排序
     * @param categoryIds 已展开的分类子树 ID 集合，可为空
     * @return 当前页供应商视图列表
     */
    List<PartnerSupplierVO> queryPage(Page<?> page,
                                      @Param("query") PartnerSupplierQueryDTO query,
                                      @Param("categoryIds") List<Long> categoryIds);

    /**
     * 按统一筛选与稳定顺序查询不超过上限的供应商列表，供多语言跨页导出判界与导出复用。
     *
     * @param query       供应商筛选与表头条件
     * @param categoryIds 已展开的分类子树 ID 集合，可为空
     * @param limit       最大查询条数（用于 10,001 判界）
     * @return 匹配的供应商视图列表
     */
    List<PartnerSupplierVO> queryTranslationList(@Param("query") PartnerSupplierQueryDTO query,
                                                 @Param("categoryIds") List<Long> categoryIds,
                                                 @Param("limit") int limit);

    /**
     * 锁定单条未删除供应商扩展记录，用于并发写入、版本校验与状态流转。
     *
     * @param id 供应商档案主键 ID
     * @return 已加行锁的有效供应商扩展实体；不存在返回 {@code null}
     */
    PartnerSupplierEntity lockExtension(@Param("id") Long id);

    /**
     * 按主键升序批量锁定未删除供应商扩展记录，防止批量操作死锁。
     *
     * @param ids 升序排列的供应商档案主键集合
     * @return 已加行锁的有效供应商扩展实体列表
     */
    List<PartnerSupplierEntity> lockExtensions(@Param("ids") Collection<Long> ids);

    /**
     * 查询当前有效供应商扩展表中的最大排序号，用于新建留空序号时递增分配。
     *
     * @return 最大有效排序号；无有效记录时返回 {@code null}
     */
    Integer selectMaxSortOrder();

    /**
     * 检查有效供应商中是否存在指定去空企业税号（编辑时排除自身）。
     *
     * @param taxNumber 去除首尾空白后的企业税号
     * @param excludeId 编辑或更新时需排除的自身档案 ID，新增传 {@code null}
     * @return 存在冲突返回 {@code true}
     */
    boolean existsActiveTaxNumber(@Param("taxNumber") String taxNumber,
                                  @Param("excludeId") Long excludeId);

    /**
     * 检查有效供应商中是否存在指定企业税号与银行账号一或二的组合冲突（排除自身）。
     *
     * @param taxNumber   去除首尾空白后的企业税号
     * @param bankAccount 去除首尾空白后的银行账号
     * @param slot        账号位置：1 表示 {@code bank_account_1}，2 表示 {@code bank_account_2}
     * @param excludeId   编辑时排除的自身档案 ID，新增传 {@code null}
     * @return 存在冲突返回 {@code true}
     */
    boolean existsTaxNumberWithBankAccount(@Param("taxNumber") String taxNumber,
                                           @Param("bankAccount") String bankAccount,
                                           @Param("slot") int slot,
                                           @Param("excludeId") Long excludeId);

    /**
     * 带前置启停状态与旧主表版本号条件更新供应商主档启停状态，外部接入档案同时保存本地停用标记。
     *
     * @param patch           承载目标 ID、目标 status、更新人与更新时间的补丁实体
     * @param expectedStatus  要求的前置启停状态（0 或 1）
     * @param expectedVersion 期望的旧主表乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateArchiveStatus(@Param("patch") PartnerArchiveEntity patch,
                            @Param("expectedStatus") Integer expectedStatus,
                            @Param("expectedVersion") Integer expectedVersion);

    /**
     * 带旧主表版本号条件更新供应商备用字段 1。
     *
     * @param patch           承载目标 ID、目标 extendStr1、更新人与更新时间的补丁实体
     * @param expectedVersion 期望的旧主表乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateArchiveExtendStr1(@Param("patch") PartnerArchiveEntity patch,
                                @Param("expectedVersion") Integer expectedVersion);

    /**
     * 带旧扩展版本号条件更新供应商排序号，用于本页相邻行调序交换。
     *
     * @param patch           承载目标 ID、目标 sortOrder、更新人与更新时间的补丁实体
     * @param expectedVersion 期望的旧扩展乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateSortOrder(@Param("patch") PartnerSupplierEntity patch,
                        @Param("expectedVersion") Integer expectedVersion);

    /**
     * 带前置普通审核状态、财审状态与旧扩展版本号条件更新普通审核结果。
     *
     * @param patch                承载目标 ID、checkState、checkBy、checkTime 与更新审计信息的补丁实体
     * @param expectedCheckState   期望的前置普通审核状态
     * @param expectedFinanceState 期望的前置财务审核状态（审核与撤审均要求为 0）
     * @param expectedVersion      期望的旧扩展乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateCheckState(@Param("patch") PartnerSupplierEntity patch,
                         @Param("expectedCheckState") Integer expectedCheckState,
                         @Param("expectedFinanceState") Integer expectedFinanceState,
                         @Param("expectedVersion") Integer expectedVersion);

    /**
     * 带前置普通审核状态、财审状态与旧扩展版本号条件更新财务审核结果。
     *
     * @param patch                承载目标 ID、financeState、financeName、financeTime 与更新审计信息的补丁实体
     * @param expectedCheckState   期望的前置普通审核状态（财审与撤财审均要求为 1）
     * @param expectedFinanceState 期望的前置财务审核状态
     * @param expectedVersion      期望的旧扩展乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateFinanceState(@Param("patch") PartnerSupplierEntity patch,
                           @Param("expectedCheckState") Integer expectedCheckState,
                           @Param("expectedFinanceState") Integer expectedFinanceState,
                           @Param("expectedVersion") Integer expectedVersion);

    /**
     * 带前置附件审核状态与旧扩展版本号条件更新附件列表审核结果。
     *
     * @param patch              承载目标 ID、filesState、filesName、filesTime 与更新审计信息的补丁实体
     * @param expectedFilesState 期望的前置附件审核状态
     * @param expectedVersion    期望的旧扩展乐观锁版本号
     * @return 实际受影响行数（期望为 1）
     */
    int updateFilesState(@Param("patch") PartnerSupplierEntity patch,
                         @Param("expectedFilesState") Integer expectedFilesState,
                         @Param("expectedVersion") Integer expectedVersion);

    /**
     * 锁定指定供应商当前全部有效付款方式明细行，用于默认项唯一性核对与批量保存。
     *
     * @param supplierId 供应商档案主键 ID
     * @return 按主键升序锁定的有效付款方式明细列表
     */
    List<PartnerSupplierPayTypeEntity> lockPayTypesBySupplier(@Param("supplierId") Long supplierId);

    /**
     * 带归属与旧版本号条件逻辑删除单条付款方式明细。
     *
     * @param id              明细主键 ID
     * @param supplierId      所属供应商主键 ID
     * @param expectedVersion 期望的行级乐观锁版本号
     * @param updateBy        操作人 ID
     * @param updateTime      操作时间
     * @return 实际受影响行数（期望为 1）
     */
    int logicDeletePayType(@Param("id") Long id,
                           @Param("supplierId") Long supplierId,
                           @Param("expectedVersion") Integer expectedVersion,
                           @Param("updateBy") Long updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按主键升序锁定属于指定供应商且为附件列表类别（{@code file_type = 2}）的有效附件行。
     *
     * @param supplierId 所属供应商主键 ID
     * @param ids        升序排列的目标附件行主键集合
     * @return 已加行锁的有效供应商附件行列表
     */
    List<PartnerAttachmentEntity> lockSupplierAttachments(@Param("supplierId") Long supplierId,
                                                          @Param("ids") Collection<Long> ids);

    /**
     * 判断指定供应商是否至少存在一条已保存的有效附件列表行（{@code file_type = 2} 且非协议/变更附件）。
     *
     * @param supplierId 所属供应商主键 ID
     * @return 存在有效附件行返回 {@code true}
     */
    boolean existsSupplierAttachment(@Param("supplierId") Long supplierId);

    /**
     * 带归属供应商、附件类别及旧版本号条件逻辑删除单条供应商附件列表行。
     *
     * @param id              附件行主键 ID
     * @param supplierId      所属供应商主键 ID
     * @param expectedVersion 期望的行级乐观锁版本号
     * @param updateBy        操作人 ID
     * @param updateTime      操作时间
     * @return 实际受影响行数（期望为 1）
     */
    int logicDeleteAttachment(@Param("id") Long id,
                              @Param("supplierId") Long supplierId,
                              @Param("expectedVersion") Integer expectedVersion,
                              @Param("updateBy") Long updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
