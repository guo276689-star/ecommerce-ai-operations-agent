package com.ecommerce.agent.service;

import com.ecommerce.agent.entity.UserNotification;
import com.ecommerce.agent.entity.WorkbenchSignal;
import com.ecommerce.agent.mapper.UserNotificationMapper;
import com.ecommerce.agent.mapper.WorkbenchSignalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class WorkbenchNotificationService {

    private final WorkbenchSignalMapper workbenchSignalMapper;
    private final UserNotificationMapper userNotificationMapper;

    public void addSignal(Long userId, Long shopId, String signalType, String level,
                          String title, String content, String refType, String refId) {
        WorkbenchSignal s = new WorkbenchSignal();
        s.setUserId(userId);
        s.setShopId(shopId);
        s.setSignalType(signalType);
        s.setLevel(level);
        s.setTitle(title);
        s.setContent(content);
        s.setRefType(refType);
        s.setRefId(refId);
        s.setCreatedAt(LocalDateTime.now());
        workbenchSignalMapper.insert(s);
    }

    public void addNotification(Long userId, String category, String title, String body, String linkPath) {
        UserNotification n = new UserNotification();
        n.setUserId(userId);
        n.setCategory(category);
        n.setTitle(title);
        n.setBody(body);
        n.setLinkPath(linkPath);
        n.setCreatedAt(LocalDateTime.now());
        userNotificationMapper.insert(n);
    }
}
