package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 批次或卷逐行新增，原单号用于对照供应商送货单。
 * @param rows 一行一张供货记录，顺序与返回的主键一致
 * @author Codex
 * @since 2026/12/28
 */
public record DeliveryBatchDTO(@NotNull @Size(min = 1, max = 100) List<@Valid @NotNull Command> rows) {}
