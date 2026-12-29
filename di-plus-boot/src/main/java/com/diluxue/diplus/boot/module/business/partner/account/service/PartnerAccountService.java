package com.diluxue.diplus.boot.module.business.partner.account.service;

import org.slf4j.LoggerFactory;
import java.util.Objects;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountAddDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.dto.PartnerAccountUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.account.domain.entity.PartnerAccountEntity;
import com.diluxue.diplus.boot.module.business.partner.account.domain.vo.PartnerAccountVO;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;

import java.util.List;

/**
 * 往来单位收款账户业务服务接口。
 *
 * <p>加工厂与供应商严格按控制器固定传入的可信身份隔离查询、新增、修改、删除与启停操作，
 * 严禁由请求体选择或切换档案身份；所有写操作在本地事务内锁父档与目标账户行并按整批原子提交或回滚。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerAccountService extends IService<PartnerAccountEntity> {

    /** 收款账户字段权限资源标识。 */
    String RESOURCE_CODE = "partnerAccount";

    /** 加工厂收款账户新增操作权限码。 */
    String PERM_FACTORY_ACCOUNT_CREATE = "partner:factory:accountCreate";

    /** 加工厂收款账户启用操作权限码。 */
    String PERM_FACTORY_ACCOUNT_ENABLE = "partner:factory:accountEnable";

    /** 加工厂收款账户停用操作权限码。 */
    String PERM_FACTORY_ACCOUNT_DISABLE = "partner:factory:accountDisable";

    /** 供应商收款账户新增操作权限码。 */
    String PERM_SUPPLIER_ACCOUNT_CREATE = "partner:supplier:accountCreate";

    /** 供应商收款账户启用操作权限码。 */
    String PERM_SUPPLIER_ACCOUNT_ENABLE = "partner:supplier:accountEnable";

    /** 供应商收款账户停用操作权限码。 */
    String PERM_SUPPLIER_ACCOUNT_DISABLE = "partner:supplier:accountDisable";

    /**
     * 按可信身份与档案 ID 查询本档全部有效收款账户（包含停用记录，不按付款业务过滤）。
     *
     * @param type      可信业务身份枚举（工厂或供应商）
     * @param archiveId 所属档案主键 ID
     * @return 按创建时间降序、主键降序排列的有效收款账户视图列表
     */
    List<PartnerAccountVO> queryList(PartnerArchiveEnum type, Long archiveId);

    /**
     * 批量新增指定往来单位档案的收款账户，任一行校验失败整批回滚。
     *
     * @param type  可信业务身份枚举
     * @param input 包含父档版本与待新增行列表的请求参数
     */
    void create(PartnerArchiveEnum type, PartnerAccountAddDTO input);

    /**
     * 批量保存（更新已有行或混合新增行）指定往来单位档案的收款账户，逐项核验字段权限与行版本，任一行失败整批回滚。
     *
     * @param type  可信业务身份枚举
     * @param input 包含父档版本与变更行列表的请求参数
     */
    void update(PartnerArchiveEnum type, PartnerAccountUpdateDTO input);

    /**
     * 批量逻辑删除指定往来单位档案的收款账户，校验归属、版本与外部同步锁定，任一行失败整批回滚。
     *
     * @param type  可信业务身份枚举
     * @param input 包含父档版本与待删除行定位列表的请求参数
     */
    void delete(PartnerArchiveEnum type, PartnerAccountUpdateDTO input);

    /**
     * 批量切换指定往来单位档案的收款账户启停状态（严格 0→1 或 1→0），按目标状态复核启停操作权与状态字段修改权。
     *
     * @param type  可信业务身份枚举
     * @param input 包含父档版本、目标状态与待切换行定位列表的请求参数
     */
    void changeStatus(PartnerArchiveEnum type, PartnerAccountUpdateDTO input);

    /** 查询指定账户原文，须单独授权并复核档案归属及账号查看权。 */
    PartnerAccountVO queryPlaintext(PartnerArchiveEnum type, Long archiveId, Long accountId);

    /** 仅由变更单审核、撤审调用。恢复原目录关联时使用锁定的历史银行主键。 */
    void applyReview(PartnerArchiveEnum type, PartnerAccountUpdateDTO input, Long restoreBankId);

    /** 统一遮罩账号 -> 不满五位时不展示原文，否则仅保留末四位。 */
    static String masked(String account) {
        // 短号不显示完整内容，空值不补占位。
        return account == null || account.isBlank() ? null : "****" + (account.length() > 4 ? account.substring(account.length() - 4) : "");
    }

    /** 主档编辑、覆盖导入 -> 比较锁定的旧账号 -> 有修改时引导另建收款账户。 */
    static void requireUnchanged(PartnerArchiveEntity archive, String first, String second, String alipay) {
        // 只比较原值，错误及日志不携带账号。
        if (!Objects.equals(first, archive.getBankAccount1()) || !Objects.equals(second, archive.getBankAccount2())
                || !Objects.equals(alipay, archive.getAlipayAccount())) {
            LoggerFactory.getLogger(PartnerAccountService.class).error("收款账户 - 拒绝主档修改旧账号, archiveId: {}", archive.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "历史账号不可直接改写，请在收款账户中逐户登记并复核");
        }
    }
}
