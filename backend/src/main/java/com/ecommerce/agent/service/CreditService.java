package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.agent.entity.CreditLedger;
import com.ecommerce.agent.entity.UserWallet;
import com.ecommerce.agent.mapper.CreditLedgerMapper;
import com.ecommerce.agent.mapper.UserWalletMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CreditService {

    public static final String BIZ_RECHARGE = "RECHARGE";
    public static final String BIZ_CONSUME = "CONSUME";
    public static final String BIZ_GIFT = "GIFT";
    public static final String BIZ_REFUND = "REFUND";
    public static final String BIZ_ADJUST = "ADJUST";
    public static final String BIZ_REDEEM = "REDEEM";

    private final UserWalletMapper userWalletMapper;
    private final CreditLedgerMapper creditLedgerMapper;

    @Transactional
    public void initWallet(Long userId) {
        UserWallet existing = userWalletMapper.selectById(userId);
        if (existing != null) {
            return;
        }
        UserWallet wallet = new UserWallet();
        wallet.setUserId(userId);
        wallet.setBalance(0);
        wallet.setUpdatedAt(LocalDateTime.now());
        userWalletMapper.insert(wallet);
    }

    public int getBalance(Long userId) {
        UserWallet wallet = userWalletMapper.selectById(userId);
        return wallet != null && wallet.getBalance() != null ? wallet.getBalance() : 0;
    }

    @Transactional
    public int addCredits(Long userId, int amount, String bizType, String bizId, String remark) {
        if (amount <= 0) {
            throw new IllegalArgumentException("入账积分必须为正数");
        }
        UserWallet wallet = lockWallet(userId);
        int newBalance = wallet.getBalance() + amount;
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        userWalletMapper.updateById(wallet);
        insertLedger(userId, amount, newBalance, bizType, bizId, remark);
        return newBalance;
    }

    @Transactional
    public int adjustCredits(Long userId, int delta, String remark) {
        if (delta == 0) {
            return getBalance(userId);
        }
        if (delta > 0) {
            return addCredits(userId, delta, BIZ_ADJUST, "admin", remark);
        }
        return consumeCredits(userId, -delta, "admin-adjust", remark);
    }

    @Transactional
    public int consumeCredits(Long userId, int amount, String bizId, String remark) {
        if (amount <= 0) {
            throw new IllegalArgumentException("扣费积分必须为正数");
        }
        UserWallet wallet = lockWallet(userId);
        if (wallet.getBalance() < amount) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "积分不足，请充值或购买 Pro 套餐");
        }
        int newBalance = wallet.getBalance() - amount;
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        userWalletMapper.updateById(wallet);
        insertLedger(userId, -amount, newBalance, BIZ_CONSUME, bizId, remark);
        return newBalance;
    }

    public List<Map<String, Object>> listLedger(Long userId, int page, int size) {
        Page<CreditLedger> result = creditLedgerMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<CreditLedger>()
                        .eq(CreditLedger::getUserId, userId)
                        .orderByDesc(CreditLedger::getCreatedAt));
        return result.getRecords().stream().map(this::toLedgerMap).collect(Collectors.toList());
    }

    private UserWallet lockWallet(Long userId) {
        initWallet(userId);
        UserWallet wallet = userWalletMapper.selectForUpdate(userId);
        if (wallet == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "钱包初始化失败");
        }
        return wallet;
    }

    private void insertLedger(Long userId, int delta, int balanceAfter,
                            String bizType, String bizId, String remark) {
        CreditLedger ledger = new CreditLedger();
        ledger.setUserId(userId);
        ledger.setDelta(delta);
        ledger.setBalanceAfter(balanceAfter);
        ledger.setBizType(bizType);
        ledger.setBizId(bizId);
        ledger.setRemark(remark);
        ledger.setCreatedAt(LocalDateTime.now());
        creditLedgerMapper.insert(ledger);
    }

    private Map<String, Object> toLedgerMap(CreditLedger ledger) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", ledger.getId());
        m.put("delta", ledger.getDelta());
        m.put("balanceAfter", ledger.getBalanceAfter());
        m.put("bizType", ledger.getBizType());
        m.put("bizId", ledger.getBizId());
        m.put("remark", ledger.getRemark());
        m.put("createdAt", ledger.getCreatedAt() != null ? ledger.getCreatedAt().toString() : null);
        return m;
    }
}
