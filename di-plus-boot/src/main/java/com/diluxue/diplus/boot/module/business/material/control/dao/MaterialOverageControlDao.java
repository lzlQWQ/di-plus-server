package com.diluxue.diplus.boot.module.business.material.control.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.query.MaterialOverageControlQueryDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.control.domain.vo.MaterialOverageControlVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 物料超数控制数据访问接口。
 *
 * <p>提供规则联表分页与导出、按主键升序与按控制维度字典序悲观锁读、
 * 带前置状态与乐观锁版本的条件审核/撤审/逻辑删除以及反向引用存在性校验。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface MaterialOverageControlDao extends BaseMapper<MaterialOverageControlEntity> {

    /**
     * 查询单条物料超数控制已保存记录，用于授权页面按钮。
     * @param id 主记录标识
     * @return 物料超数控制视图
     */
    MaterialOverageControlVO queryDetail(@Param("id") Long id);

    /**
     * 按筛选条件、静态表头过滤与排序分页查询物料超数控制规则视图（仅在当前账号授权与 201/202 范围内匹配文本）。
     *
     * @param page        MyBatis-Plus 分页参数
     * @param query       规则筛选与表头排序条件
     * @param filterScope 当前账号对各关联文本字段的查看权及面料 201/辅料 202 数据范围
     * @return 当前页规则视图列表
     */
    List<MaterialOverageControlVO> queryPage(Page<?> page,
                                             @Param("query") MaterialOverageControlQueryDTO query,
                                             @Param("filterScope") QueryFilterScope filterScope);

    /**
     * 按与分页一致的筛选与排序条件查询全量导出记录（带上限判界与侧信道防护范围）。
     *
     * @param query       规则筛选与表头排序条件
     * @param filterScope 当前账号对各关联文本字段的查看权及面料 201/辅料 202 数据范围
     * @param limit       最大查询条数（用于 10,001 判界）
     * @return 符合条件的规则视图列表
     */
    List<MaterialOverageControlVO> queryExportList(@Param("query") MaterialOverageControlQueryDTO query,
                                                   @Param("filterScope") QueryFilterScope filterScope,
                                                   @Param("limit") int limit);

    /**
     * 按主键升序批量锁定未删除规则记录，防止批量编辑、删除与审核死锁。
     *
     * @param ids 升序排列的目标规则主键集合
     * @return 已加排他行锁的有效规则实体列表
     */
    List<MaterialOverageControlEntity> selectByIdsForUpdate(@Param("ids") Collection<Long> ids);

    /**
     * 按控制维度 6 元组经 {@code idx_dimension} 锁定该维度下全部有效规则（在 REPEATABLE_READ 下兼锁间隙）。
     *
     * @param billType   控制主体编码
     * @param providerId 供应商 ID（0 表示不按供应商）
     * @param mateType   物料维度编码
     * @param materialId 物料 ID（0 表示全物料或按分类）
     * @param categoryId 物料分类 ID（0 表示按物料或全物料）
     * @param dataType   单据类别编码
     * @return 该控制维度下按主键升序锁定的全部未删除规则实体
     */
    List<MaterialOverageControlEntity> selectByDimensionForUpdate(@Param("billType") Integer billType,
                                                                  @Param("providerId") Long providerId,
                                                                  @Param("mateType") Integer mateType,
                                                                  @Param("materialId") Long materialId,
                                                                  @Param("categoryId") Long categoryId,
                                                                  @Param("dataType") Integer dataType);

    /**
     * 带前置审核状态与旧版本号条件更新单条规则的审核/撤审状态。
     *
     * @param id                 规则主键 ID
     * @param expectedCheckState 期望的前置审核状态（审核要求 0，撤审要求 1）
     * @param targetCheckState   目标审核状态（审核写 1，撤审写 0）
     * @param checkBy            审核人 ID（撤审时传 {@code null}）
     * @param checkTime          审核时间（撤审时传 {@code null}）
     * @param expectedVersion    期望乐观锁版本号
     * @param updateBy           本次操作人 ID
     * @param updateTime         本次操作时间
     * @return 实际受影响行数（期望为 1）
     */
    int conditionalUpdateAudit(@Param("id") Long id,
                               @Param("expectedCheckState") Integer expectedCheckState,
                               @Param("targetCheckState") Integer targetCheckState,
                               @Param("checkBy") Long checkBy,
                               @Param("checkTime") LocalDateTime checkTime,
                               @Param("expectedVersion") Integer expectedVersion,
                               @Param("updateBy") Long updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带待审核状态与旧版本号条件逻辑删除单条未审核规则。
     *
     * @param id              规则主键 ID
     * @param expectedVersion 期望乐观锁版本号
     * @param updateBy        本次操作人 ID
     * @param updateTime      本次操作时间
     * @return 实际受影响行数（期望为 1）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 检查指定面辅料主键集合是否存在未删除的物料超数控制引用（面辅料删除前反向拦截）。
     *
     * @param materialIds 待检查的面辅料主键集合
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByMaterialIds(@Param("materialIds") Collection<Long> materialIds);

    /**
     * 检查指定物料分类是否存在未删除的物料超数控制引用（物料分类删除及停用前反向拦截）。
     *
     * @param categoryId 待检查的物料分类主键 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 检查指定供应商是否存在未删除的物料超数控制引用（供供应商删除开放时反向拦截复用）。
     *
     * @param providerId 待检查的供应商主键 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByProviderId(@Param("providerId") Long providerId);

    /**
     * 列表与导出文本搜索/表头筛选侧信道防护范围（仅授权查看且在 201/202 范围内的列允许参与文本匹配与排序）。
     *
     * @param canSearchSupplierCode  是否允许匹配供应商编码
     * @param canSearchSupplierName  是否允许匹配供应商名称
     * @param canSearchFabricCode    是否允许匹配面料编码
     * @param canSearchFabricName    是否允许匹配面料名称
     * @param fabricScope            面料（201）数据权限范围
     * @param canSearchAccessoryCode 是否允许匹配辅料编码
     * @param canSearchAccessoryName 是否允许匹配辅料名称
     * @param accessoryScope         辅料（202）数据权限范围
     * @param canSearchCategoryCode  是否允许匹配物料分类编码
     * @param canSearchCategoryName  是否允许匹配物料分类名称
     * @param canSearchRemark        是否允许匹配备注
     */
    record QueryFilterScope(boolean canSearchSupplierCode,
                            boolean canSearchSupplierName,
                            boolean canSearchFabricCode,
                            boolean canSearchFabricName,
                            ResolvedDataScope fabricScope,
                            boolean canSearchAccessoryCode,
                            boolean canSearchAccessoryName,
                            ResolvedDataScope accessoryScope,
                            boolean canSearchCategoryCode,
                            boolean canSearchCategoryName,
                            boolean canSearchRemark) {

        /** 供 MyBatis OGNL 读取供应商编码可搜标记。 */
        public boolean isCanSearchSupplierCode() {
            return canSearchSupplierCode;
        }

        /** 供 MyBatis OGNL 读取供应商名称可搜标记。 */
        public boolean isCanSearchSupplierName() {
            return canSearchSupplierName;
        }

        /** 供 MyBatis OGNL 读取面料编码可搜标记。 */
        public boolean isCanSearchFabricCode() {
            return canSearchFabricCode;
        }

        /** 供 MyBatis OGNL 读取面料名称可搜标记。 */
        public boolean isCanSearchFabricName() {
            return canSearchFabricName;
        }

        /** 供 MyBatis OGNL 读取面料（201）数据权限范围。 */
        public ResolvedDataScope getFabricScope() {
            return fabricScope;
        }

        /** 供 MyBatis OGNL 读取辅料编码可搜标记。 */
        public boolean isCanSearchAccessoryCode() {
            return canSearchAccessoryCode;
        }

        /** 供 MyBatis OGNL 读取辅料名称可搜标记。 */
        public boolean isCanSearchAccessoryName() {
            return canSearchAccessoryName;
        }

        /** 供 MyBatis OGNL 读取辅料（202）数据权限范围。 */
        public ResolvedDataScope getAccessoryScope() {
            return accessoryScope;
        }

        /** 供 MyBatis OGNL 读取物料分类编码可搜标记。 */
        public boolean isCanSearchCategoryCode() {
            return canSearchCategoryCode;
        }

        /** 供 MyBatis OGNL 读取物料分类名称可搜标记。 */
        public boolean isCanSearchCategoryName() {
            return canSearchCategoryName;
        }

        /** 供 MyBatis OGNL 读取备注可搜标记。 */
        public boolean isCanSearchRemark() {
            return canSearchRemark;
        }
    }
}
