package com.ecommerce.agent.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ecommerce.agent.entity.PaymentOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PaymentOrderMapper extends BaseMapper<PaymentOrder> {

    @Select("SELECT * FROM payment_orders WHERE order_no = #{orderNo} LIMIT 1")
    PaymentOrder selectByOrderNo(String orderNo);

    /** 乐观锁：仅 PENDING 可置为 PAID，防止并发回调重复发货 */
    @Update("""
            UPDATE payment_orders
            SET status = 'PAID', wx_transaction_id = #{wxTransactionId}, paid_at = NOW()
            WHERE order_no = #{orderNo} AND status = 'PENDING'
            """)
    int markPaidIfPending(@Param("orderNo") String orderNo,
                          @Param("wxTransactionId") String wxTransactionId);
}
