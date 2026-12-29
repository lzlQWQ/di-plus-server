package com.diluxue.diplus.boot.module.business.srm.rules.service;

import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleAddDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmRuleActionDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSettingsUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.dto.SrmSwitchUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmSettingsVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmGradeVO;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 评分、选商、评估与审批共用的公司规则入口。
 * @author Codex
 * @since 2026/12/29
 */
public interface SrmRuleService {
    /**
     * 仅允许显式开启演练的开发服务使用当前管理端人员身份。
     * @return 本人可按顺序办理自己提交的供应商申请，其他场景返回否
     */
    boolean adminTrial();

    /**
     * 获取换标、非最低价中标和重报的指定审批人，与开发中心共用人选。
     * @param applicantId 当前业务申请人，无效、节点未配置或自审均阻断
     * @return 已复核在岗的审批人
     */
    Long bidApprover(Long applicantId);

    /**
     * 核验合作状态变更的本人办理分支。
     * @param applicantId 申请人
     * @return 仅两中心在岗指定人返回真
     */
    boolean relationSelf(Long applicantId);

    /**
     * 解析合作状态变更的人员矩阵。
     * @param applicantId 申请人
     * @return 指定人本人或所属部门负责人，节点无效时阻断
     */
    Long relationApprover(Long applicantId);

    /**
     * 判断当前公司接手人是否仍有效，无配置时返回否。
     * @param userId 待核验用户
     * @return 仅当前配置的有效人员返回真
     */
    boolean isSuccessor(Long userId);

    /**
     * 查询实际审批人用于审批失效预览，授权或节点失效时返回空。
     * @param center 评分中心
     * @param scorerId 评分人
     * @return 可用审批人或空
     */
    Long currentApprover(String center, Long scorerId);

    /**
     * 查询规则版本。缺少必要配置或非法写入抛出业务异常。
     * @param query 列表筛选条件
     * @return 查询规则版本的结果
     */
    PageResult<SrmRuleVO> queryPage(SrmRuleQueryDTO query);

    /**
     * 查看规则详情。缺少必要配置或非法写入抛出业务异常。
     * @param id 规则版本标识
     * @return 查看规则详情的结果
     */
    SrmRuleVO queryDetail(Long id);

    /**
     * 新增规则版本。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     * @return 新增规则版本的结果
     */
    Long create(SrmRuleAddDTO input);

    /**
     * 试算规则影响。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     * @return 试算规则影响的结果
     */
    SrmRuleVO trial(SrmRuleActionDTO input);

    /**
     * 发布并重算规则。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     * @return 发布并重算规则的结果
     */
    SrmRuleVO publish(SrmRuleActionDTO input);

    /**
     * 重跑当前规则。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     * @return 重跑当前规则的结果
     */
    SrmRuleVO rerun(SrmRuleActionDTO input);

    /**
     * 查询组织与业务开关。缺少必要配置或非法写入抛出业务异常。
     * @return 查询组织与业务开关的结果
     */
    SrmSettingsVO querySettings();

    /**
     * 维护评分组织与周期。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     */
    void updateSettings(SrmSettingsUpdateDTO input);

    /**
     * 调整公司业务开关。缺少必要配置或非法写入抛出业务异常。
     * @param input 经权限裁剪的操作参数
     */
    void updateSwitches(SrmSwitchUpdateDTO input);

    /**
     * 按主分类、角色及公司顺序取得有效版本，无匹配时为空。缺少必要配置或非法写入抛出业务异常。
     * @param mainName 规范主分类
     * @return 按主分类、角色及公司顺序取得有效版本，无匹配时为空的结果
     */
    SrmRuleVO match(String mainName);

    /**
     * 模拟指定候选版本生效后的规则选择。缺少必要配置或非法写入抛出业务异常。
     * @param mainName 规范主分类
     * @param candidate 试算版本
     * @return 模拟指定候选版本生效后的规则选择的结果
     */
    SrmRuleVO match(String mainName, SrmRuleVO candidate);

    /**
     * 计算覆盖率、双中心得分与最终等级，输入异常时保留原因。缺少必要配置或非法写入抛出业务异常。
     * @param rule 命中规则
     * @param scores 已验证分值
     * @param invoiceAbility 开票能力
     * @param initialized 是否尚在首评期
     * @param invalidReason 身份或关联异常
     * @return 计算覆盖率、双中心得分与最终等级，输入异常时保留原因的结果
     */
    SrmGradeVO calculate(SrmRuleVO rule, Map<String, BigDecimal> scores, String invoiceAbility, boolean initialized, String invalidReason);

    /**
     * 按申请人实际部门取有效负责人。缺少必要配置或非法写入抛出业务异常。
     * @param applicantId 申请人
     * @return 按申请人实际部门取有效负责人的结果
     */
    Long manager(Long applicantId);

    /**
     * 按顺序查两位总监并拦截自审。缺少必要配置或非法写入抛出业务异常。
     * @param applicantId 申请人
     * @return 按顺序查两位总监并拦截自审的结果
     */
    List<Long> directors(Long applicantId);

    /**
     * 取得启停清退的全岗会签人和最后一位设计总监。
     * @param applicantId 发起人，缺人、节点重复或自审时阻断
     * @return 按用户标识排序的会签人和末位设计总监
     */
    List<Long> statusDirectors(Long applicantId);

    /**
     * 查财务审批人并拦截自审。缺少必要配置或非法写入抛出业务异常。
     * @param applicantId 申请人
     * @return 查财务审批人并拦截自审的结果
     */
    Long finance(Long applicantId);

    /**
     * 检查在职人员和中心授权。缺少必要配置或非法写入抛出业务异常。
     * @param center 评分中心
     * @param scorerId 评分员
     * @return 检查在职人员和中心授权的结果
     */
    boolean canScore(String center, Long scorerId);

    /**
     * 检查中心授权与指定审批人。缺少必要配置或非法写入抛出业务异常。
     * @param center 评分中心
     * @param scorerId 评分员
     * @return 检查中心授权与指定审批人的结果
     */
    Long approver(String center, Long scorerId);

    /**
     * 检查指定业务开关，无配置默认关闭。缺少必要配置或非法写入抛出业务异常。
     * @param key 开关编码
     * @return 检查指定业务开关，无配置默认关闭的结果
     */
    boolean enabled(String key);

    /**
     * 取得周期模式，未配置为空。缺少必要配置或非法写入抛出业务异常。
     * @return 取得周期模式，未配置为空的结果
     */
    String reviewMode();

    /**
     * 取得截止天数，未配置为空。缺少必要配置或非法写入抛出业务异常。
     * @return 取得截止天数，未配置为空的结果
     */
    Integer reviewDueDays();
}
