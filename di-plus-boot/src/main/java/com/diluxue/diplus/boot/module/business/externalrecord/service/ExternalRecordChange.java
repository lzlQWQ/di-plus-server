package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordEditDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;

/**
 * 外部已办记录的版本判定。受理动作与来源版本共同约束状态迁移。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Slf4j
record ExternalRecordChange(Action action, String externalId, Long sourceVersion,
                            String docNo, String title, LocalDateTime completedAt,
                            String referenceNo, List<ExternalRecordLine> lines, String reason) {

    /** 来源动作，撤销后只能恢复。 */
    enum Action { ADD, EDIT, WITHDRAW, RESTORE }

    /** 本地更正尚未由来源确认，来源版本仍是上次接收值。 */
    static final String LOCAL_EDIT = "LOCAL_EDIT";

    /**
     * 本地提交总是要求版本。来源对本地已更正记录的后续动作也须确认看到的版本。
     * @param row 在当前应用和模块范围内锁定的记录
     * @param version 本次确认的本地版本，未发生本地更正的来源可沿用原协议
     */
    static void checkVersion(ExternalRecordEntity row, Integer version) {
        if ((version != null || LOCAL_EDIT.equals(row.getLastAction())) && !Objects.equals(version, row.getVersion())) {
            log.warn("外部已办记录版本变化，记录 {}", row.getId());
            throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "已办资料已变更，请读取最新详情并核对本地版本后再提交");
        }
    }

    /**
     * 步骤一 -> 验证单头及版本 -> 步骤二 -> 从已锁定原值补齐未更正的必填字段。
     * @param input 来源应用实际提交内容
     * @param row 同一应用、同一模块下的当前已办
     * @param lines 按列合并后的完整明细、整组替换，或空值表示保留
     * @return 本次更正内容
     */
    static ExternalRecordChange correction(ExternalRecordEditDTO input, ExternalRecordEntity row,
                                           List<ExternalRecordLine> lines) {
        var number = input.getDocNo();
        var title = input.getTitle();
        var completed = input.getCompletedAt();
        if (input.getVersion() == null && (number == null || title == null || completed == null || input.getLinePatches() != null)) {
            throw failure("按列更正须回传详情中的本地版本，未回传时请填写单号、标题及办结时间");
        }
        if (number == null && title == null && completed == null && input.getReferenceNo() == null && lines == null) {
            throw failure("请填写要更正的单头或明细");
        }
        if (number != null && number.isBlank()) throw failure("来源单号不能为空");
        if (title != null && title.isBlank()) throw failure("来源标题不能为空");
        return new ExternalRecordChange(Action.EDIT, input.getExternalId(), input.getSourceVersion(),
                number == null ? row.getDocNo() : number, title == null ? row.getTitle() : title,
                completed == null ? row.getCompletedAt() : completed, input.getReferenceNo(), lines, null);
    }

    /**
     * 步骤一 -> 拒绝超出数据库精度的办结时间 -> 步骤二 -> 核验明细行号唯一性。
     */
    ExternalRecordChange {
        // 数据库时间字段精确到秒，不能先截断后把版本相同的不同请求当成重复。
        if (completedAt != null && (completedAt.getYear() < 1000 || completedAt.getNano() != 0)) {
            throw failure("办结时间需为有效日期并精确到秒");
        }
        if (lines != null) {
            // 调用方只能携带固定类型的有效行，禁止同一行号覆盖另一行。
            lines = List.copyOf(lines);
            var seen = new HashSet<String>();
            for (var line : lines) {
                if (!seen.add(line.getLineNo())) throw failure("来源明细行号不能重复");
            }
        }
    }

    /**
     * 收款账户只允许固定文案与回执编号。禁止携带账号、关联号、自由说明或明细行。
     * @param module 按路径解析的模块，不能由客户端改写
     */
    void validateReceipt(ExternalRecordModule module) {
        if (!module.accountReceipt()) return;
        boolean accepted = switch (action) {
            case ADD, EDIT -> module.title().equals(title) && receiptCode(docNo)
                    && (referenceNo == null || referenceNo.isEmpty()) && (lines == null || lines.isEmpty());
            case WITHDRAW -> "来源撤销".equals(reason);
            case RESTORE -> "来源恢复".equals(reason);
        };
        if (!receiptCode(externalId) || !accepted) {
            throw failure("收款账户仅接收固定文案及回执编号，请勿填写账户资料、关联号或明细");
        }
    }

    /** @return 回执编号须以字母开头，避免把以分隔符拆开的长账号作为回执号 */
    private static boolean receiptCode(String code) {
        return code.matches("[A-Za-z][A-Za-z0-9-]*") && code.chars().filter(Character::isDigit).count() <= 8;
    }

    /**
     * 步骤一 -> 校验旧版本与动作 -> 步骤二 -> 按提交内容核验重试或判断下一状态。
     * @param row 应用、模块及来源键范围内的当前记录
     * @return 是否已完整受理过该动作
     */
    boolean replay(ExternalRecordEntity row) {
        // 日期、明细按实际入库值比较，未提交可选属性不会覆盖原值。
        if (sourceVersion.equals(row.getSourceVersion())) {
            if (action.name().equals(row.getLastAction()) && matches(row)) return true;
            throw failure("同一来源版本的操作或内容不一致");
        }
        if (sourceVersion < row.getSourceVersion()) throw failure("来源版本落后，请先回查最新版本");
        if (action == Action.ADD) throw failure("来源键已存在，请使用更正或恢复");
        if (row.getWithdrawn() != (action == Action.RESTORE)) {
            throw failure(row.getWithdrawn() ? "已撤回的记录请先恢复" : "仅已撤回的记录可恢复");
        }
        return false;
    }

    /**
     * @param row 同版本持久化内容
     * @return 原动作的全部可写字段是否一致
     */
    private boolean matches(ExternalRecordEntity row) {
        // 撤销和恢复只接收原因，禁止借状态变化夹带单据更正。
        if (reason != null) return reason.equals(row.getReason());
        return Objects.equals(docNo, row.getDocNo()) && Objects.equals(title, row.getTitle())
                && Objects.equals(completedAt, row.getCompletedAt())
                && (referenceNo == null || referenceNo.equals(row.getReferenceNo()))
                && (lines == null || lines.equals(row.getLines()));
    }

    /**
     * 步骤一 -> 生成本次有权写入的字段 -> 步骤二 -> 标记版本和动作，保留未触及的来源内容。
     * @return 限定字段的待保存对象，不包含身份、范围或审计数据
     */
    ExternalRecordEntity values() {
        var row = new ExternalRecordEntity();
        row.setSourceVersion(sourceVersion);
        row.setLastAction(action.name());
        row.setWithdrawn(action == Action.WITHDRAW);
        if (reason != null) {
            row.setReason(reason);
        } else {
            row.setDocNo(docNo);
            row.setTitle(title);
            row.setCompletedAt(completedAt);
            row.setReferenceNo(referenceNo);
            row.setLines(lines);
        }
        return row;
    }

    /**
     * @param message 对接方可据此修正的失败原因
     * @return 不包含来源键与原始内容的异常
     */
    static BusinessException failure(String message) {
        log.error("外部已办记录受理失败，原因 {}", message);
        return new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
