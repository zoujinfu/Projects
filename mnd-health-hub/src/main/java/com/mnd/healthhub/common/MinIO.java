package com.mnd.healthhub.common;

import com.mnd.healthhub.exception.HisException;
import io.minio.*;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Base64;

@Component
@Slf4j
public class MinIO {
    @Value("${minio.endpoint}")
    private String endpoint;

    @Value("${minio.access-key}")
    private String accessKey;

    @Value("${minio.secret-key}")
    private String secretKey;

    @Value("${minio.bucket}")
    private String bucket;

    private MinioClient client;

    @PostConstruct
    public void init() {
        this.client = new MinioClient.Builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }

    /**
     * 上传图片到MinIO对象存储
     *
     * @param path 文件在MinIO中的存储路径（包含文件名）
     * @param file Spring MultipartFile文件对象
     * @throws HisException 当文件上传失败时抛出业务异常
     */
    public void uploadImage(String path, MultipartFile file) {
        // 参数校验
        if (path == null || path.trim().isEmpty()) {
            throw new HisException("文件路径不能为空");
        }
        if (file == null || file.isEmpty()) {
            throw new HisException("上传文件不能为空");
        }

        try (InputStream inputStream = file.getInputStream()) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket) // 指定存储桶
                    .object(path) // 指定存储的对象名：包括完整路径+文件名
                    // 指定文件内容（输入流）、文件大小、分片大小
                    .stream(inputStream, file.getSize(), 5 * 1024 * 1024)
                    // contentType 告诉浏览器如何解析和渲染该文件
                    .contentType("image/jpeg")
                    .build());
            log.debug("文件上传成功: {}", path);
        } catch (Exception e) {
            log.error("文件上传失败: {}", path, e);
            throw new HisException("文件上传失败");
        }
    }

    /**
     * 上传Excel文件到MinIO对象存储
     *
     * @param path 文件存储路径（包含文件名）
     * @param file 上传的Excel文件
     * @throws HisException 上传失败时抛出
     */
    public void uploadExcel(String path, MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            // 根据文件扩展名设置MIME类型
            String filename = file.getOriginalFilename();
            String mime = filename != null && filename.endsWith(".xlsx")
                    ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    : "application/vnd.ms-excel";

            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(path)
                    .stream(inputStream, file.getSize(), 20 * 1024 * 1024)
                    .contentType(mime)
                    .build());

            log.info("Excel文件上传成功: path={}, size={}KB", path, file.getSize() / 1024);

        } catch (Exception e) {
            log.error("Excel文件上传失败: path={}", path, e);
            throw new HisException("Excel文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 判断对象是否存在。
     *
     * <p>用于下载前的前置校验：文件不存在时应返回 404，
     * 而不是等到写响应体时才抛异常（那时响应头已经提交，前端会拿到坏响应）。</p>
     */
    public boolean exists(String path) {
        if (path == null || path.trim().isEmpty()) {
            return false;
        }
        try {
            client.statObject(StatObjectArgs.builder()
                    .bucket(bucket)
                    .object(path.trim())
                    .build());
            return true;
        } catch (Exception e) {
            log.debug("对象不存在或无法访问: path={}, reason={}", path, e.getMessage());
            return false;
        }
    }

    public InputStream downloadFile(String path) {
        if (path == null || path.trim().isEmpty()){
            throw new HisException("文件路径不能为空");
        }
        try {
            GetObjectArgs args = GetObjectArgs.builder()
                    .bucket(bucket)
                    .object(path.trim())
                    .build();
            return client.getObject(args);
        } catch (Exception e) {
            log.error("文件下载失败: path={}", path, e);
            throw new HisException("文件下载失败: " + e.getMessage());
        }
    }

    /**
     * 从MinIO对象存储中删除指定路径的文件
     *
     * @param path 文件在MinIO中的存储路径（对象键），如 "user/avatar/12345.jpg"
     * @throws HisException 当参数非法或文件删除失败时抛出业务异常
     */
    public void deleteFile(String path) {
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(path.trim())
                    .build());
            log.info("文件删除成功: {}", path);
        } catch (Exception e) {
            log.error("文件删除失败，文件路径：{}", path, e);
            throw new HisException("文件删除失败：" + e.getMessage());
        }
    }

    /**
     * 上传Base64图片到MinIO服务器
     *
     * @param path        图片在MinIO上的存储路径
     * @param base64Image Base64编码的图片字符串（支持带或不带Data URI前缀）
     */
    public void uploadImage(String path, String base64Image) {
        try {
            // 1. 清理Base64数据：移除Data URI前缀
            base64Image = base64Image.replace("data:image/jpeg;base64,", "");
            base64Image = base64Image.replace("data:image/png;base64,", "");
            // 移除可能存在的换行符和空白字符
            base64Image = base64Image.replaceAll("\\s+", "");

            // 2. 将Base64字符串解码为字节数组
            byte[] decode = Base64.getDecoder().decode(base64Image);

            // 3. 将字节数组包装为输入流，供MinIO客户端读取
            try (ByteArrayInputStream in = new ByteArrayInputStream(decode)) {
                // 使用MinIO客户端上传对象到存储桶
                this.client.putObject(PutObjectArgs.builder()
                        .bucket(bucket) // 指定存储桶名称
                        .object(path) // 指定对象存储路径
                        .stream(in, decode.length, 5 * 1024 * 1024) // 设置输入流、文件大小、分片大小（5MB）
                        .contentType("image/jpeg") // 设置内容类型为JPEG格式
                        .build());
            }

            // 记录调试日志，确认文件保存成功
            log.debug("向 {} 保存了文件，大小：{}KB", path, decode.length / 1024);

        } catch (IllegalArgumentException e) {
            // Base64解码失败
            log.error("Base64图片数据格式错误，路径：{}", path, e);
            throw new HisException("图片数据格式错误：" + e.getMessage());
        } catch (Exception e) {
            // 其他异常（如MinIO服务异常）
            log.error("保存文件失败，路径：{}", path, e);
            throw new HisException("保存文件失败：" + e.getMessage());
        }
    }

    public void uploadWord(String path, InputStream in) {

        long startTime = System.currentTimeMillis();
        log.info("开始上传Word文件: {}", path);
        String mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

        try (in) {
            this.client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(path).stream(in, in.available(), 50 * 1024 * 1024).contentType(mime)
                    .build());

            log.info("word文件上传成功,路径:{},耗时:{}", path, System.currentTimeMillis() - startTime);
        } catch (Exception e) {
            log.error("word文件上传失败,路径:{}", path, e);
            throw new HisException("word文件上传失败：" + e.getMessage());
        }
    }
}