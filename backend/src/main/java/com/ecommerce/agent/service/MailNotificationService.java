package com.ecommerce.agent.service;

import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@Slf4j
public class MailNotificationService {

    private final UserMapper userMapper;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    public MailNotificationService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:noreply@ecommerce-agent.local}")
    private String mailFrom;

    public void sendDailyReportNotice(Long userId, LocalDate reportDate, String preview) {
        if (!mailEnabled || mailSender == null) {
            log.info("邮件未启用，跳过用户 {} 的日报通知", userId);
            return;
        }
        User user = userMapper.selectById(userId);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            log.warn("用户 {} 无邮箱，跳过日报邮件", userId);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(user.getEmail());
            message.setSubject(reportDate + " 运营日报已生成");
            String body = "您好 " + user.getUsername() + "，\n\n"
                    + "系统已为您自动生成 " + reportDate + " 的运营日报。\n\n"
                    + "摘要预览：\n" + truncate(preview, 300)
                    + "\n\n请登录系统查看完整报告。";
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("发送日报邮件失败 userId={}: {}", userId, e.getMessage());
        }
    }

    public void sendResetCode(String toEmail, String username, String code) {
        if (!mailEnabled || mailSender == null) {
            log.info("邮件未启用，跳过密码重置邮件发送: {}", toEmail);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(toEmail);
            message.setSubject("密码重置验证码");
            String body = "您好 " + username + "，\n\n"
                    + "您正在重置 AI 电商运营分析平台的密码。\n\n"
                    + "验证码：" + code + "\n"
                    + "该验证码 10 分钟内有效，请勿泄露给他人。\n\n"
                    + "如非本人操作，请忽略此邮件。";
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("发送密码重置邮件失败: {}", e.getMessage());
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
