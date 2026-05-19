package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.CreditRedemptionCode;
import com.ecommerce.agent.mapper.CreditRedemptionCodeMapper;
import com.ecommerce.agent.util.RedemptionCodeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RedemptionCodeService {

    private final CreditRedemptionCodeMapper redemptionCodeMapper;
    private final CreditService creditService;
    private final AdminAuditService adminAuditService;

    @Transactional
    public Map<String, Object> createBatch(int credits, int count, Integer validDays, String remark) {
        if (credits <= 0 || count <= 0 || count > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "积分面额须为正数，单次最多生成 500 张");
        }
        String batchNo = "B" + System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validUntil = validDays != null && validDays > 0 ? now.plusDays(validDays) : null;
        Long adminId = UserContext.getUserId();
        List<Map<String, String>> codes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CreditRedemptionCode row = new CreditRedemptionCode();
            String code = RedemptionCodeUtil.generateCode();
            row.setCode(code);
            row.setCredits(credits);
            row.setBatchNo(batchNo);
            row.setStatus(CreditRedemptionCode.STATUS_UNUSED);
            row.setValidFrom(now);
            row.setValidUntil(validUntil);
            row.setCreatedBy(adminId);
            row.setRemark(remark);
            row.setCreatedAt(now);
            redemptionCodeMapper.insert(row);
            Map<String, String> item = new HashMap<>();
            item.put("code", code);
            item.put("display", RedemptionCodeUtil.formatDisplay(code));
            codes.add(item);
        }
        adminAuditService.log("CODE_BATCH_CREATE", "REDEMPTION_BATCH", batchNo,
                Map.of("credits", credits, "count", count));
        Map<String, Object> result = new HashMap<>();
        result.put("batchNo", batchNo);
        result.put("credits", credits);
        result.put("count", count);
        result.put("codes", codes);
        return result;
    }

    public Map<String, Object> listBatches(int page, int size) {
        Page<CreditRedemptionCode> p = redemptionCodeMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<CreditRedemptionCode>()
                        .orderByDesc(CreditRedemptionCode::getCreatedAt));
        Map<String, Object> out = new HashMap<>();
        out.put("total", p.getTotal());
        out.put("records", p.getRecords().stream().map(this::toMap).collect(Collectors.toList()));
        return out;
    }

    @Transactional
    public int redeem(Long userId, String rawCode) {
        String code = RedemptionCodeUtil.normalizeInput(rawCode);
        if (!RedemptionCodeUtil.isValidFormat(code)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密格式无效");
        }
        CreditRedemptionCode row = redemptionCodeMapper.selectByCodeForUpdate(code);
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密不存在");
        }
        if (CreditRedemptionCode.STATUS_REVOKED.equals(row.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密已作废");
        }
        if (CreditRedemptionCode.STATUS_USED.equals(row.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密已使用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (row.getValidFrom() != null && now.isBefore(row.getValidFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密尚未生效");
        }
        if (row.getValidUntil() != null && now.isAfter(row.getValidUntil())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "卡密已过期");
        }
        int updated = redemptionCodeMapper.markUsed(row.getId(), userId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "卡密兑换失败，请重试");
        }
        creditService.addCredits(userId, row.getCredits(), CreditService.BIZ_REDEEM,
                code, "卡密兑换积分");
        return row.getCredits();
    }

    @Transactional
    public void revoke(Long id) {
        CreditRedemptionCode row = redemptionCodeMapper.selectById(id);
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "卡密不存在");
        }
        if (CreditRedemptionCode.STATUS_USED.equals(row.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "已使用的卡密无法作废");
        }
        row.setStatus(CreditRedemptionCode.STATUS_REVOKED);
        redemptionCodeMapper.updateById(row);
        adminAuditService.log("CODE_REVOKE", "REDEMPTION_CODE", String.valueOf(id), null);
    }

    private Map<String, Object> toMap(CreditRedemptionCode row) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", row.getId());
        m.put("code", RedemptionCodeUtil.formatDisplay(row.getCode()));
        m.put("credits", row.getCredits());
        m.put("batchNo", row.getBatchNo());
        m.put("status", row.getStatus());
        m.put("validUntil", row.getValidUntil() != null ? row.getValidUntil().toString() : null);
        m.put("redeemedBy", row.getRedeemedBy());
        m.put("redeemedAt", row.getRedeemedAt() != null ? row.getRedeemedAt().toString() : null);
        m.put("createdAt", row.getCreatedAt() != null ? row.getCreatedAt().toString() : null);
        return m;
    }
}
