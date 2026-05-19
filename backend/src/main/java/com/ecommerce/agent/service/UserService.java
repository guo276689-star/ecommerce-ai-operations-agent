package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.dto.AuthResponse;
import com.ecommerce.agent.dto.ForgotPasswordRequest;
import com.ecommerce.agent.dto.LoginRequest;
import com.ecommerce.agent.dto.RegisterRequest;
import com.ecommerce.agent.config.BillingProperties;
import com.ecommerce.agent.dto.ResetPasswordRequest;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.user.UserRole;
import com.ecommerce.agent.user.UserStatus;
import com.ecommerce.agent.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final String RESET_CODE_PREFIX = "reset:";
    private static final Duration RESET_CODE_TTL = Duration.ofMinutes(10);

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final PlanService planService;
    private final CreditService creditService;
    private final BillingProperties billingProperties;
    private final ShopProfileService shopProfileService;
    private final MailNotificationService mailNotificationService;
    private final RedisTemplate<String, String> redisTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (count != null && count > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名已存在");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            user.setEmail(normalizeEmail(request.getEmail()));
        }
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        planService.initFreePlan(user.getId());
        creditService.initWallet(user.getId());
        int gift = billingProperties.getRegisterGiftCredits();
        if (gift > 0) {
            creditService.addCredits(user.getId(), gift, CreditService.BIZ_GIFT,
                    "register", "注册赠送积分");
        }
        shopProfileService.ensureDefaultOwnShop(user.getId());

        String role = resolveRole(user);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), role);
        return new AuthResponse(token, user.getId(), user.getUsername(), role);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        if (UserStatus.DISABLED.equals(user.getStatus())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号已禁用");
        }
        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);

        String role = resolveRole(user);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), role);
        return new AuthResponse(token, user.getId(), user.getUsername(), role);
    }

    private static String resolveRole(User user) {
        return user.getRole() != null ? user.getRole() : UserRole.USER;
    }

    public void sendResetCode(ForgotPasswordRequest request) {
        String email = normalizeEmail(request.getEmail());
        User user = findUserByEmail(email);
        if (user == null) {
            // 不暴露邮箱是否存在，统一返回成功
            return;
        }
        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        redisTemplate.opsForValue().set(RESET_CODE_PREFIX + email, code, RESET_CODE_TTL);
        mailNotificationService.sendResetCode(email, user.getUsername(), code);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String email = normalizeEmail(request.getEmail());
        String inputCode = normalizeCode(request.getCode());
        String storedCode = redisTemplate.opsForValue().get(RESET_CODE_PREFIX + email);
        if (storedCode == null || !normalizeCode(storedCode).equals(inputCode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "验证码无效或已过期");
        }
        User user = findUserByEmail(email);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户不存在");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);
        redisTemplate.delete(RESET_CODE_PREFIX + email);
    }

    private User findUserByEmail(String email) {
        return userMapper.selectOne(
                new LambdaQueryWrapper<User>().apply("LOWER(email) = {0}", normalizeEmail(email)));
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    /** 统一为 6 位数字字符串，避免 JSON 数字类型或前导零丢失导致校验失败 */
    private static String normalizeCode(String code) {
        if (code == null) {
            return "";
        }
        String trimmed = code.trim().replaceAll("\\s+", "");
        if (trimmed.matches("\\d{1,6}")) {
            return String.format("%06d", Integer.parseInt(trimmed));
        }
        return trimmed;
    }
}
