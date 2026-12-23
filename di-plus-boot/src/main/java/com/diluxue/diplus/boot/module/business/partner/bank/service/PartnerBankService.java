package com.diluxue.diplus.boot.module.business.partner.bank.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankAddDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.PartnerBankUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.query.PartnerBankQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.vo.PartnerBankVO;

/**
 * 往来单位银行目录业务服务接口。
 *
 * <p>加工厂与供应商收款账户共用银行目录，支持按名称、代码、行号检索、新建目录项、
 * 锁行检查引用后删除以及供收款账户事务锁行读取目录登记值。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerBankService extends IService<PartnerBankEntity> {

    /** 银行目录字段权限资源标识。 */
    String RESOURCE_CODE = "partnerBank";

    /** 银行目录字段标识：开户银行名称。 */
    String FIELD_BANK_NAME = "bankName";

    /** 银行目录字段标识：银行代码。 */
    String FIELD_BANK_CODE = "bankCode";

    /** 银行目录字段标识：开户行行号。 */
    String FIELD_BANK_NUMBER = "bankNumber";

    /**
     * 按名称、代码、行号及受控表头条件分页查询银行目录。
     *
     * @param query 分页与筛选参数
     * @return 银行目录分页结果
     */
    PageResult<PartnerBankVO> queryPage(PartnerBankQueryDTO query);

    /**
     * 新增银行目录项，代码与行号按文本保留前导零。
     *
     * @param input 经过字段权限过滤的新增参数
     * @return 新建银行目录雪花主键 ID
     */
    Long create(PartnerBankAddDTO input);

    /**
     * 锁定银行目录行、核对乐观锁版本并检查全部有效收款账户引用后逻辑删除。
     *
     * @param input 目标银行目录主键及预期版本号
     */
    void delete(PartnerBankUpdateDTO input);

    /**
     * 在当前事务内锁定有效银行目录行，供收款账户开户与换选银行时读取登记值并与目录删除串行化。
     *
     * @param id 银行目录主键 ID
     * @return 已锁定的有效银行目录实体；不存在或已删除时抛出业务异常
     */
    PartnerBankEntity lockById(Long id);
}
