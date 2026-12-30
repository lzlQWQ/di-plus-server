package com.diluxue.diplus.boot.module.business.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户档案主表与品牌关系自定义 SQL 数据访问接口。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Mapper
public interface CustomerArchiveDao extends BaseMapper<CustomerArchiveEntity> {

    /** 引用仅返回布尔值，避免泄露其他范围的业务信息。 */
    boolean hasBusinessLinks(@Param("customerId") Long customerId);

    /**
     * 同源分页查询客户档案列表（默认按 {@code sort_order ASC, create_time DESC, id DESC} 排序）。
     *
     * @param page  分页参数对象
     * @param query 已转义 LIKE 通配符且校验表头权限的查询条件
     * @param dataScope 表头关联仓库的可见范围，不限制客户本身
     * @return 当前页客户档案视图列表
     */
    List<CustomerArchiveVO> queryPage(Page<?> page, @Param("query") CustomerArchiveQueryDTO query,
                                      @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按完整筛选条件与排序跨页查询待导出客户档案列表（带上限截断用于 10,000 行判界）。
     *
     * @param query 已转义 LIKE 通配符且校验表头权限的查询条件
     * @param dataScope 表头关联仓库的可见范围，不限制客户本身
     * @param limit 最大返回行数（调用方传 10,001 判界）
     * @return 符合条件的客户档案视图列表
     */
    List<CustomerArchiveVO> queryExportList(@Param("query") CustomerArchiveQueryDTO query,
                                            @Param("limit") int limit,
                                            @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按主键查询单个有效客户档案详情视图（同源左连接 {@code partner_factory} 派生加工厂绑定状态）。
     *
     * @param id 客户档案主键 ID
     * @return 客户档案详情视图；不存在或已删除返回 {@code null}
     */
    CustomerArchiveVO queryDetail(@Param("id") Long id);

    /**
     * 当前读查询绑定到指定客户的有效加工厂主键 ID（走 {@code partner_factory.active_customer_id} 加 {@code FOR SHARE}，
     * 防止长事务 ReadView 掩盖并发加工厂绑定）。
     *
     * @param customerId 客户档案主键 ID
     * @return 有效绑定的加工厂主键 ID；未绑定返回 {@code null}
     */
    Long selectActiveFactoryIdByCustomerIdForShare(@Param("customerId") Long customerId);

    /**
     * 无锁只读查询绑定到指定客户的有效加工厂主键 ID（供只读审计快照派生使用）。
     *
     * @param customerId 客户档案主键 ID
     * @return 有效绑定的加工厂主键 ID；未绑定返回 {@code null}
     */
    Long selectActiveFactoryIdByCustomerId(@Param("customerId") Long customerId);

    /**
     * 按有效编码与有效名称无锁只读预查唯一匹配客户主键 ID（供 B02 跨模块协同预探测复用客户并统一“先客后厂”锁序）。
     *
     * @param code 客户编码
     * @param name 客户名称
     * @return 匹配的客户主键 ID；未命中返回 {@code null}
     */
    Long selectActiveIdByCodeAndName(@Param("code") String code, @Param("name") String name);

    /**
     * 按有效编码与有效名称执行非阻塞当前读（{@code FOR SHARE NOWAIT}），供 B02 在持加工厂行锁后复核并发新建客户漂移，
     * 避免 {@code REPEATABLE_READ} 旧 ReadView 掩盖新提交客户并防止持厂锁回头等客户锁形成死锁。
     *
     * @param code 客户编码
     * @param name 客户名称
     * @return 匹配的客户主键 ID；未命中返回 {@code null}
     */
    Long selectActiveIdByCodeAndNameForShareNowait(@Param("code") String code, @Param("name") String name);

    /**
     * 无锁只读查询当前已被有效加工厂绑定的全部客户主键 ID 列表（供普通导入预检识别改名限制）。
     *
     * @return 已被有效加工厂绑定的客户主键 ID 列表
     */
    List<Long> selectAllBoundCustomerIds();

    /**
     * 锁定单条未删除客户档案主表记录（悲观行锁）。
     *
     * @param id 客户档案主键标识
     * @return 已锁定的客户实体；不存在或已删除返回 {@code null}
     */
    CustomerArchiveEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按稳定主键升序批量锁定未删除客户档案记录，用于批量动作、上下移、导入及跨模块防死锁锁定。
     *
     * @param ids 已去重且按升序排列的客户主键列表
     * @return 已锁定的客户实体列表
     */
    List<CustomerArchiveEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按有效编码与有效名称联合非阻塞锁定唯一匹配客户（{@code FOR UPDATE NOWAIT}，供 B02 首次绑定同码同名复用防死锁使用）。
     *
     * @param code 客户编码
     * @param name 客户名称
     * @return 已锁定的匹配客户实体；未命中返回 {@code null}
     */
    CustomerArchiveEntity selectByCodeAndNameForUpdate(@Param("code") String code, @Param("name") String name);

    /**
     * 查询当前企业有效客户档案中的最大排序序号（无记录时返回 0）。
     *
     * @return 当前最大排序序号
     */
    Integer selectMaxSortOrder();

    /**
     * 校验是否存在其他有效客户以指定客户作为总公司（取消母公司前在母公司行锁内复核）。
     *
     * @param parentCompanyId 目标母公司客户主键 ID
     * @return 存在有效下属客户引用返回 {@code true}
     */
    boolean existsChildCompany(@Param("parentCompanyId") Long parentCompanyId);

    /**
     * 反查当前有效引用指定文件的全部客户档案记录（覆盖图片 1 与图片 2）。
     *
     * @param fileId 公共文件主键标识
     * @return 有效引用该文件的客户最小归属记录列表
     */
    List<CustomerArchiveEntity> findFileOwners(@Param("fileId") Long fileId);

    /**
     * 检查指定文件是否曾被任意客户档案图片位引用（包含已逻辑删除记录），区分纯临时文件与历史业务文件。
     *
     * @param fileId 公共文件主键标识
     * @return 存在任意历史或当前引用返回 {@code true}
     */
    boolean hasAnyFileBinding(@Param("fileId") Long fileId);

    /**
     * 锁定指定客户下全部品牌关联行（显式包含已逻辑删除行），供重选品牌时恢复原键防唯一冲突。
     *
     * @param customerId 客户档案主键 ID
     * @return 含有效与已逻辑删除状态的全部品牌关联记录
     */
    List<CustomerBrandEntity> selectAllBrandsForUpdate(@Param("customerId") Long customerId);

    /**
     * 恢复已逻辑删除的客户品牌关联行并刷新选择顺序与版本号。
     *
     * @param id              关联行主键 ID
     * @param sortOrder       新选择顺序号（从 1 起）
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示恢复成功）
     */
    int restoreBrand(@Param("id") Long id,
                     @Param("sortOrder") Integer sortOrder,
                     @Param("expectedVersion") Integer expectedVersion,
                     @Param("updateBy") Long updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    /** 仅逻辑删除该来源键对应的客户，旧版本、其他来源及已删除记录不命中。 */
    int deleteSourceCustomer(@Param("sourceKey") String sourceKey, @Param("id") Long id,
                             @Param("version") Integer version, @Param("updateBy") Long updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按前置状态和版本号原子更新客户启停状态。
     *
     * @param id              客户主键 ID
     * @param targetStatus    目标启停状态
     * @param expectedStatus  期望前置启停状态
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示成功）
     */
    int updateStatus(@Param("id") Long id,
                     @Param("targetStatus") Integer targetStatus,
                     @Param("expectedStatus") Integer expectedStatus,
                     @Param("expectedVersion") Integer expectedVersion,
                     @Param("updateBy") Long updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按前置两级审核状态和版本号原子更新业务审核状态及审核人/时间。
     *
     * @param patch           承载目标 {@code checkState}、{@code checkBy}、{@code checkTime}、更新人与时间的实体
     * @param expectedCheck   期望前置业务审核状态
     * @param expectedFinance 期望前置财务审核状态（恒为 0）
     * @param expectedVersion 期望旧版本号
     * @return 实际受影响行数（1 表示成功）
     */
    int updateCheckState(@Param("patch") CustomerArchiveEntity patch,
                         @Param("expectedCheck") Integer expectedCheck,
                         @Param("expectedFinance") Integer expectedFinance,
                         @Param("expectedVersion") Integer expectedVersion);

    /**
     * 按前置两级审核状态和版本号原子更新财务审核状态及财审人/姓名/时间。
     *
     * @param patch           承载目标 {@code financeState}、{@code financeBy}、{@code financeName}、{@code financeTime} 的实体
     * @param expectedCheck   期望前置业务审核状态（恒为 1）
     * @param expectedFinance 期望前置财务审核状态
     * @param expectedVersion 期望旧版本号
     * @return 实际受影响行数（1 表示成功）
     */
    int updateFinanceState(@Param("patch") CustomerArchiveEntity patch,
                           @Param("expectedCheck") Integer expectedCheck,
                           @Param("expectedFinance") Integer expectedFinance,
                           @Param("expectedVersion") Integer expectedVersion);

    /**
     * 按未业务审核与期望版本号条件原子更新客户排序序号并递增版本号。
     *
     * @param id              客户主键 ID
     * @param sortOrder       新排序序号
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示成功）
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("updateBy") Long updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 当主表字段无变化仅品牌关联变化时，按期望旧版本号推进客户主表版本号。
     *
     * @param id              客户主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 实际受影响行数（1 表示成功）
     */
    int bumpVersion(@Param("id") Long id,
                    @Param("expectedVersion") Integer expectedVersion,
                    @Param("updateBy") Long updateBy,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * 统计全表有效客户中占用指定排序序号且主键不在排除集合内的记录数，用于判定直接交换是否产生同号撞车。
     *
     * @param sortOrder 目标排序序号
     * @param excludeId 需排除的客户主键 ID
     * @return 占用同一排序序号的其他有效客户数量
     */
    int countOtherBySortOrder(@Param("sortOrder") Integer sortOrder, @Param("excludeId") Long excludeId);

    /**
     * 按默认展示序查询排序序号落入闭区间 {@code [minSort, maxSort]} 的全部有效客户最小列集合，
     * 供列表上下移消除撞号时计算最小连续行段。
     *
     * @param minSort 最小排序序号（含）
     * @param maxSort 最大排序序号（含）
     * @return 区间内按默认序排列的有效客户列表
     */
    List<CustomerArchiveEntity> selectSortSegment(@Param("minSort") Integer minSort, @Param("maxSort") Integer maxSort);
}
