package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.UserPlan;
import com.ecommerce.agent.mapper.UserPlanMapper;
import com.ecommerce.agent.plan.PlanType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final UserPlanMapper userPlanMapper;
    private final CreditService creditService;

    @Transactional
    public void initFreePlan(Long userId) {
        UserPlan existing = userPlanMapper.selectByUserIdIgnoreTenant(userId);
        if (existing != null) {
            return;
        }
        UserPlan plan = new UserPlan();
        plan.setUserId(userId);
        plan.setPlanType(PlanType.FREE.getCode());
        plan.setDailyLimit(PlanType.FREE.getDefaultDailyLimit());
        plan.setDailyFreeQuota(PlanType.FREE.getDefaultDailyLimit());
        plan.setUsedToday(0);
        plan.setResetDate(LocalDate.now());
        plan.setUpdatedAt(LocalDateTime.now());
        userPlanMapper.insertPlanIgnoreTenant(plan);
    }

    public UserPlan getOrCreate(Long userId) {
        UserPlan plan = findByUserId(userId);
        if (plan == null) {
            initFreePlan(userId);
            plan = findByUserId(userId);
        }
        if (plan == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "套餐初始化失败");
        }
        downgradeIfExpired(plan);
        resetIfNewDay(plan);
        return plan;
    }

    public boolean isPro(Long userId) {
        UserPlan plan = getOrCreate(userId);
        if (!PlanType.fromCode(plan.getPlanType()).isPro()) {
            return false;
        }
        return plan.getExpireAt() == null || plan.getExpireAt().isAfter(LocalDateTime.now());
    }

    public int getDailyFreeQuota(Long userId) {
        UserPlan plan = getOrCreate(userId);
        if (plan.getDailyFreeQuota() != null) {
            return plan.getDailyFreeQuota();
        }
        PlanType type = PlanType.fromCode(plan.getPlanType());
        return type.getDefaultDailyLimit();
    }

    public int getDailyLimit(Long userId) {
        return getDailyFreeQuota(userId);
    }

    public int getUsedTodayFromDb(Long userId) {
        UserPlan plan = getOrCreate(userId);
        return plan.getUsedToday() != null ? plan.getUsedToday() : 0;
    }

    public LocalDateTime getExpireAt(Long userId) {
        UserPlan plan = getOrCreate(userId);
        return plan.getExpireAt();
    }

    @Transactional
    public void syncUsedToday(Long userId, int used) {
        UserPlan plan = getOrCreate(userId);
        plan.setUsedToday(used);
        plan.setResetDate(LocalDate.now());
        plan.setUpdatedAt(LocalDateTime.now());
        userPlanMapper.updateById(plan);
    }

    public Map<String, Object> getPlanInfo(Long userId) {
        UserPlan plan = getOrCreate(userId);
        boolean pro = isPro(userId);
        int limit = getDailyFreeQuota(userId);
        int used = plan.getUsedToday() != null ? plan.getUsedToday() : 0;

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("planType", pro ? PlanType.PRO.getCode() : PlanType.FREE.getCode());
        info.put("planLabel", pro ? "Pro 版" : "免费版");
        info.put("dailyLimit", limit);
        info.put("dailyFreeQuota", limit);
        info.put("usedToday", used);
        info.put("remaining", Math.max(0, limit - used));
        info.put("pro", pro);
        info.put("expireAt", plan.getExpireAt() != null ? plan.getExpireAt().toString() : null);
        return info;
    }

    @Transactional
    public Map<String, Object> upgradeToPro(Long userId) {
        activatePro(userId, 30, 3, "demo-upgrade");
        creditService.addCredits(userId, 500, CreditService.BIZ_GIFT, "demo-upgrade", "演示升级赠送积分");
        return getPlanInfo(userId);
    }

    @Transactional
    public void activatePro(Long userId, int proDays, int dailyFreeBonus, String orderNo) {
        UserPlan plan = getOrCreate(userId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime base = plan.getExpireAt() != null && plan.getExpireAt().isAfter(now)
                ? plan.getExpireAt() : now;
        plan.setPlanType(PlanType.PRO.getCode());
        plan.setDailyLimit(dailyFreeBonus);
        plan.setDailyFreeQuota(dailyFreeBonus);
        plan.setExpireAt(base.plusDays(proDays));
        plan.setUsedToday(0);
        plan.setResetDate(LocalDate.now());
        plan.setUpdatedAt(now);
        userPlanMapper.updateById(plan);
    }

    @Transactional
    public void downgradeToFree(Long userId) {
        UserPlan plan = getOrCreate(userId);
        plan.setPlanType(PlanType.FREE.getCode());
        plan.setDailyLimit(PlanType.FREE.getDefaultDailyLimit());
        plan.setDailyFreeQuota(PlanType.FREE.getDefaultDailyLimit());
        plan.setExpireAt(null);
        plan.setUsedToday(0);
        plan.setResetDate(LocalDate.now());
        plan.setUpdatedAt(LocalDateTime.now());
        userPlanMapper.updateById(plan);
    }

    public List<UserPlan> findExpiredProPlans() {
        return userPlanMapper.selectList(
                new LambdaQueryWrapper<UserPlan>()
                        .eq(UserPlan::getPlanType, PlanType.PRO.getCode())
                        .isNotNull(UserPlan::getExpireAt)
                        .lt(UserPlan::getExpireAt, LocalDateTime.now()));
    }

    private UserPlan findByUserId(Long userId) {
        return userPlanMapper.selectOne(
                new LambdaQueryWrapper<UserPlan>().eq(UserPlan::getUserId, userId));
    }

    private void downgradeIfExpired(UserPlan plan) {
        if (!PlanType.fromCode(plan.getPlanType()).isPro()) {
            return;
        }
        if (plan.getExpireAt() != null && !plan.getExpireAt().isAfter(LocalDateTime.now())) {
            plan.setPlanType(PlanType.FREE.getCode());
            plan.setDailyLimit(PlanType.FREE.getDefaultDailyLimit());
            plan.setDailyFreeQuota(PlanType.FREE.getDefaultDailyLimit());
            plan.setExpireAt(null);
            plan.setUpdatedAt(LocalDateTime.now());
            userPlanMapper.updateById(plan);
        }
    }

    private void resetIfNewDay(UserPlan plan) {
        LocalDate today = LocalDate.now();
        if (plan.getResetDate() == null || !plan.getResetDate().equals(today)) {
            plan.setUsedToday(0);
            plan.setResetDate(today);
            plan.setUpdatedAt(LocalDateTime.now());
            userPlanMapper.updateById(plan);
        }
    }
}
