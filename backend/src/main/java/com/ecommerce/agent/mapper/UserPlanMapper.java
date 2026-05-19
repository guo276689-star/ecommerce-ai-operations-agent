package com.ecommerce.agent.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.agent.entity.UserPlan;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserPlanMapper extends BaseMapper<UserPlan> {

    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM user_plan WHERE user_id = #{userId} LIMIT 1")
    UserPlan selectByUserIdIgnoreTenant(Long userId);

    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM user_plan WHERE plan_type = 'pro'")
    List<UserPlan> selectAllProPlans();

    @InterceptorIgnore(tenantLine = "true")
    @Insert("""
            INSERT INTO user_plan (user_id, plan_type, daily_limit, used_today, reset_date,
                daily_free_quota, updated_at)
            VALUES (#{userId}, #{planType}, #{dailyLimit}, #{usedToday}, #{resetDate},
                #{dailyFreeQuota}, #{updatedAt})
            """)
    int insertPlanIgnoreTenant(UserPlan plan);
}
