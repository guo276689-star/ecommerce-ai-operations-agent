package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.shop.ShopCreateRequest;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.config.AppProperties;
import com.ecommerce.agent.mapper.ShopProfileMapper;
import com.ecommerce.agent.mapper.UploadedFileMapper;
import com.ecommerce.agent.shop.DataKind;
import com.ecommerce.agent.shop.ShopProfileType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopProfileService {

    private final ShopProfileMapper shopProfileMapper;
    private final UploadedFileMapper uploadedFileMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AppProperties appProperties;

    public void ensureDefaultOwnShop(Long userId) {
        Long count = shopProfileMapper.selectCount(
                new LambdaQueryWrapper<ShopProfile>()
                        .eq(ShopProfile::getUserId, userId)
                        .eq(ShopProfile::getProfileType, ShopProfileType.OWN));
        if (count != null && count > 0) {
            return;
        }
        ShopProfile shop = new ShopProfile();
        shop.setUserId(userId);
        shop.setName("我的店铺");
        shop.setPlatform("other");
        shop.setProfileType(ShopProfileType.OWN);
        shop.setNote("系统默认自营档案");
        shop.setCreatedAt(LocalDateTime.now());
        shop.setUpdatedAt(LocalDateTime.now());
        shopProfileMapper.insert(shop);
    }

    public List<ShopProfile> list(String type) {
        Long userId = UserContext.getUserId();
        ensureDefaultOwnShop(userId);
        LambdaQueryWrapper<ShopProfile> q = new LambdaQueryWrapper<ShopProfile>()
                .eq(ShopProfile::getUserId, userId)
                .orderByDesc(ShopProfile::getCreatedAt);
        if (type != null && !type.isBlank()) {
            q.eq(ShopProfile::getProfileType, type.trim().toUpperCase());
        }
        return shopProfileMapper.selectList(q);
    }

    public ShopProfile create(ShopCreateRequest req) {
        Long userId = UserContext.getUserId();
        String profileType = normalizeProfileType(req.getProfileType());
        if (ShopProfileType.COMPETITOR.equals(profileType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "竞品档案须上传竞品 CSV 后创建，请使用「新建竞品档案」并附带 CSV 文件");
        }
        ShopProfile shop = new ShopProfile();
        shop.setUserId(userId);
        shop.setName(req.getName().trim());
        shop.setPlatform(req.getPlatform() != null ? req.getPlatform().trim() : "other");
        shop.setProfileType(profileType);
        shop.setNote(req.getNote());
        shop.setCreatedAt(LocalDateTime.now());
        shop.setUpdatedAt(LocalDateTime.now());
        shopProfileMapper.insert(shop);
        return shop;
    }

    public ShopProfile update(Long id, ShopCreateRequest req) {
        ShopProfile shop = requireOwned(id);
        if (req.getName() != null && !req.getName().isBlank()) {
            shop.setName(req.getName().trim());
        }
        if (req.getPlatform() != null) {
            shop.setPlatform(req.getPlatform().trim());
        }
        if (req.getNote() != null) {
            shop.setNote(req.getNote());
        }
        shop.setUpdatedAt(LocalDateTime.now());
        shopProfileMapper.updateById(shop);
        return shop;
    }

    @Transactional
    public void delete(Long id) {
        ShopProfile shop = requireOwned(id);
        if (ShopProfileType.OWN.equals(shop.getProfileType()) && "我的店铺".equals(shop.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "系统默认自营店铺不可删除");
        }
        cascadeDeleteShopData(shop);
        shopProfileMapper.deleteById(shop.getId());
    }

    private void cascadeDeleteShopData(ShopProfile shop) {
        Long shopId = shop.getId();
        List<UploadedFile> files = uploadedFileMapper.selectList(
                new LambdaQueryWrapper<UploadedFile>().eq(UploadedFile::getShopId, shopId));
        if (files.isEmpty()) {
            jdbcTemplate.update("DELETE FROM workbench_signals WHERE shop_id = ?", shopId);
            return;
        }
        List<Long> fileIds = files.stream().map(UploadedFile::getId).toList();
        String inClause = fileIds.stream().map(fid -> "?").collect(java.util.stream.Collectors.joining(","));
        Object[] idArgs = fileIds.toArray();

        jdbcTemplate.update("DELETE FROM competitor_items WHERE shop_id = ?", shopId);
        jdbcTemplate.update(
                "DELETE FROM analysis_results WHERE file_id IN (" + inClause + ")", idArgs);
        jdbcTemplate.update("DELETE FROM reports WHERE file_id IN (" + inClause + ")", idArgs);
        jdbcTemplate.update("DELETE FROM orders WHERE file_id IN (" + inClause + ")", idArgs);
        jdbcTemplate.update("DELETE FROM uploaded_files WHERE shop_id = ?", shopId);
        jdbcTemplate.update("DELETE FROM workbench_signals WHERE shop_id = ?", shopId);

        for (UploadedFile file : files) {
            try {
                Path path = Path.of(file.getFilePath());
                Files.deleteIfExists(path);
            } catch (Exception e) {
                log.warn("删除店铺文件失败 shopId={} path={}: {}", shopId, file.getFilePath(), e.getMessage());
            }
        }
    }

    public ShopProfile validateForUpload(Long userId, Long shopId, String dataKind) {
        if (shopId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择店铺");
        }
        ShopProfile shop = shopProfileMapper.selectById(shopId);
        if (shop == null || !userId.equals(shop.getUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "店铺不存在或无权访问");
        }
        String kind = DataKind.normalize(dataKind);
        if (ShopProfileType.OWN.equals(shop.getProfileType()) && !DataKind.OWN_ORDERS.equals(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "自营店铺仅可上传经营订单");
        }
        if (ShopProfileType.COMPETITOR.equals(shop.getProfileType()) && !DataKind.COMPETITOR_SNAPSHOT.equals(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "竞品档案仅可上传竞品快照");
        }
        return shop;
    }

    public ShopProfile requireOwned(Long shopId) {
        ShopProfile shop = shopProfileMapper.selectById(shopId);
        if (shop == null || !UserContext.getUserId().equals(shop.getUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }

    public ShopProfile insertCompetitorShop(String name, String platform, String note) {
        Long userId = UserContext.getUserId();
        ShopProfile shop = new ShopProfile();
        shop.setUserId(userId);
        shop.setName(name.trim());
        shop.setPlatform(platform != null && !platform.isBlank() ? platform.trim() : "other");
        shop.setProfileType(ShopProfileType.COMPETITOR);
        shop.setNote(note);
        shop.setCreatedAt(LocalDateTime.now());
        shop.setUpdatedAt(LocalDateTime.now());
        shopProfileMapper.insert(shop);
        return shop;
    }

    public void validateComparePair(Long ownShopId, Long competitorShopId) {
        ShopProfile own = requireOwned(ownShopId);
        ShopProfile comp = requireOwned(competitorShopId);
        if (!ShopProfileType.OWN.equals(own.getProfileType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownShopId 须为自营店铺");
        }
        if (!ShopProfileType.COMPETITOR.equals(comp.getProfileType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "competitorShopId 须为竞品档案");
        }
    }

    private static String normalizeProfileType(String raw) {
        if (raw == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "profileType 必填");
        }
        String v = raw.trim().toUpperCase();
        if (!ShopProfileType.OWN.equals(v) && !ShopProfileType.COMPETITOR.equals(v)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "profileType 须为 OWN 或 COMPETITOR");
        }
        return v;
    }
}
