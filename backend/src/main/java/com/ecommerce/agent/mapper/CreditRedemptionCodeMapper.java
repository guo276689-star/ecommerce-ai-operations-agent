package com.ecommerce.agent.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.agent.entity.CreditRedemptionCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CreditRedemptionCodeMapper extends BaseMapper<CreditRedemptionCode> {

    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM credit_redemption_codes WHERE code = #{code} FOR UPDATE")
    CreditRedemptionCode selectByCodeForUpdate(@Param("code") String code);

    @InterceptorIgnore(tenantLine = "true")
    @Update("""
            UPDATE credit_redemption_codes
            SET status = 'USED', redeemed_by = #{userId}, redeemed_at = NOW()
            WHERE id = #{id} AND status = 'UNUSED'
            """)
    int markUsed(@Param("id") Long id, @Param("userId") Long userId);
}
