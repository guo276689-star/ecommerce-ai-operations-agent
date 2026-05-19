package com.ecommerce.agent.credit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface CreditCheck {

    CreditAction action();

    /** 0 表示从配置 app.billing.credit-costs 读取 */
    int cost() default 0;
}
