package com.ecommerce.agent.service;

import com.ecommerce.agent.config.AppProperties;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.FileUploadResponse;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.mapper.UploadedFileMapper;
import com.ecommerce.agent.shop.DataKind;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {

    private static final Set<String> ALLOWED_EXT = Set.of("csv", "xlsx");
    private static final long MAX_SIZE = 20L * 1024 * 1024;

    private final UploadedFileMapper uploadedFileMapper;
    private final AppProperties appProperties;
    private final OrderSyncService orderSyncService;
    private final CompetitorSyncService competitorSyncService;
    private final ShopProfileService shopProfileService;
    private final WorkbenchNotificationService workbenchNotificationService;

    public FileUploadResponse upload(MultipartFile file, Long shopId, String dataKind) {
        if (shopId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择店铺");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件大小不能超过 20MB");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.contains(".")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件名无效");
        }
        String ext = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 .csv 和 .xlsx 格式");
        }

        Long userId = UserContext.getUserId();
        String kind = DataKind.normalize(dataKind);
        if (DataKind.COMPETITOR_SNAPSHOT.equals(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "竞品 CSV 请在「竞品分析」模块上传，数据分析仅支持经营订单");
        }
        ShopProfile shop = shopProfileService.validateForUpload(userId, shopId, kind);

        String storedName = UUID.randomUUID() + "." + ext;
        Path uploadRoot = Path.of(appProperties.getUploadDir());
        Path userDir = uploadRoot.resolve(String.valueOf(userId));

        try {
            Files.createDirectories(userDir);
            Path target = userDir.resolve(storedName);
            file.transferTo(target.toFile());

            UploadedFile record = new UploadedFile();
            record.setUserId(userId);
            record.setShopId(shop.getId());
            record.setDataKind(kind);
            record.setOriginalName(originalName);
            record.setStoredName(storedName);
            record.setFilePath(target.toAbsolutePath().toString());
            record.setFileSize(file.getSize());
            record.setUploadedAt(LocalDateTime.now());
            uploadedFileMapper.insert(record);

            orderSyncService.syncUploadedFile(record);

            workbenchNotificationService.addNotification(
                    userId,
                    "analysis",
                    "文件上传成功",
                    originalName + " 已关联店铺「" + shop.getName() + "」",
                    "/analysis/" + record.getId());

            return new FileUploadResponse(record.getId(), originalName, record.getUploadedAt());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "文件保存失败: " + e.getMessage());
        }
    }

    /** 竞品分析模块专用：校验格式后入库 competitor_items */
    public Map<String, Object> uploadCompetitorSnapshot(MultipartFile file, Long competitorShopId) {
        Long userId = UserContext.getUserId();
        ShopProfile shop = shopProfileService.validateForUpload(
                userId, competitorShopId, DataKind.COMPETITOR_SNAPSHOT);
        FileUploadResponse uploaded = saveUploadedFile(file, userId, shop, DataKind.COMPETITOR_SNAPSHOT);
        UploadedFile record = uploadedFileMapper.selectById(uploaded.getFileId());
        Map<String, Object> sync = competitorSyncService.syncCompetitorFile(record);
        int imported = ((Number) sync.getOrDefault("imported", 0)).intValue();
        if (imported <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "竞品 CSV 无有效商品行");
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("fileId", uploaded.getFileId());
        result.put("fileName", uploaded.getFileName());
        result.put("imported", imported);
        result.put("normalized", sync.getOrDefault("normalized", true));
        result.put("warnings", sync.getOrDefault("warnings", List.of()));
        result.put("shopId", competitorShopId);
        result.put("shopName", shop.getName());
        return result;
    }

    public Map<String, Object> createCompetitorShopWithCsv(
            String name, String platform, String note, MultipartFile file) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写竞品档案名称");
        }
        Long userId = UserContext.getUserId();
        ShopProfile shop = shopProfileService.insertCompetitorShop(name, platform, note);
        FileUploadResponse uploaded = saveUploadedFile(file, userId, shop, DataKind.COMPETITOR_SNAPSHOT);
        UploadedFile record = uploadedFileMapper.selectById(uploaded.getFileId());
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("shopId", shop.getId());
        result.put("shopName", shop.getName());
        result.put("fileId", uploaded.getFileId());
        result.put("fileName", uploaded.getFileName());
        try {
            Map<String, Object> sync = competitorSyncService.syncCompetitorFile(record);
            result.put("imported", sync.getOrDefault("imported", 0));
            result.put("normalized", sync.getOrDefault("normalized", true));
            result.put("warnings", sync.getOrDefault("warnings", List.of()));
        } catch (RuntimeException ex) {
            result.put("imported", 0);
            result.put("normalized", false);
            result.put(
                    "warnings",
                    List.of("档案已创建，CSV 已保存；请在「竞品分析」页重新上传，系统将自动整理格式"));
        }
        return result;
    }

    private FileUploadResponse saveUploadedFile(
            MultipartFile file, Long userId, ShopProfile shop, String dataKind) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件大小不能超过 20MB");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.contains(".")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件名无效");
        }
        String ext = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 .csv 和 .xlsx 格式");
        }
        String storedName = UUID.randomUUID() + "." + ext;
        Path uploadRoot = Path.of(appProperties.getUploadDir());
        Path userDir = uploadRoot.resolve(String.valueOf(userId));
        try {
            Files.createDirectories(userDir);
            Path target = userDir.resolve(storedName);
            file.transferTo(target.toFile());
            UploadedFile record = new UploadedFile();
            record.setUserId(userId);
            record.setShopId(shop.getId());
            record.setDataKind(dataKind);
            record.setOriginalName(originalName);
            record.setStoredName(storedName);
            record.setFilePath(target.toAbsolutePath().toString());
            record.setFileSize(file.getSize());
            record.setUploadedAt(LocalDateTime.now());
            uploadedFileMapper.insert(record);
            return new FileUploadResponse(record.getId(), originalName, record.getUploadedAt());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "文件保存失败: " + e.getMessage());
        }
    }

    public void syncOrdersForFile(Long fileId) {
        orderSyncService.syncUploadedFile(getById(fileId));
    }

    public UploadedFile getById(Long fileId) {
        UploadedFile file = uploadedFileMapper.selectById(fileId);
        if (file == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件不存在");
        }
        Long userId = UserContext.getUserId();
        if (!file.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该文件");
        }
        return file;
    }
}
