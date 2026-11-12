package com.mnd.healthhub.common;

import cn.hutool.core.util.StrUtil;
import com.mnd.healthhub.exception.HisException;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.iai.v20200303.IaiClient;
import com.tencentcloudapi.iai.v20200303.models.CompareFaceRequest;
import com.tencentcloudapi.iai.v20200303.models.CompareFaceResponse;
import com.tencentcloudapi.iai.v20200303.models.CreatePersonRequest;
import com.tencentcloudapi.iai.v20200303.models.CreatePersonResponse;
import com.tencentcloudapi.iai.v20200303.models.DetectLiveFaceAccurateRequest;
import com.tencentcloudapi.iai.v20200303.models.DetectLiveFaceAccurateResponse;
import com.tencentcloudapi.iai.v20200303.models.GetPersonBaseInfoRequest;
import com.tencentcloudapi.iai.v20200303.models.GetPersonBaseInfoResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 腾讯云人脸识别工具类：人脸比对 + 静态活体检测 + 人员库同步。
 *
 * <p>用于体检签到时核验「现场拍摄的照片」与「身份证芯片照」是否为同一活人。</p>
 */
@Component
@Slf4j
public class FaceAuthUtil {

    // 腾讯云API密钥配置（密钥不进仓库：环境变量注入，或写在 config/application-local.yaml）
    @Value("${tencent.cloud.secretId:}")
    private String secretId;

    @Value("${tencent.cloud.secretKey:}")
    private String secretKey;

    @Value("${tencent.cloud.face.groupId}")
    private String groupId;

    @Value("${tencent.cloud.face.region}")
    private String region;

    /** 人脸比对相似度阈值：官方文档建议 70，这里按教程口径取 50 */
    private static final float COMPARE_THRESHOLD = 50f;

    /** 活体检测分数阈值 */
    private static final float LIVE_THRESHOLD = 40f;

    /** 人员不存在时的业务错误码（属正常情况，需要走创建流程而不是报错） */
    private static final String PERSON_NOT_EXIST = "InvalidParameterValue.PersonIdNotExist";

    /**
     * 「用户照片不合格」类错误码 → 给现场人员看的提示语。
     *
     * <p>这类错误是现场可自愈的（重拍一张就行），必须以 400 业务异常返回，
     * 否则前端只能收到 500「系统错误」，现场人员无从判断该重拍还是找技术。</p>
     */
    private static final Map<String, String> PHOTO_ERROR_HINTS = Map.of(
            "InvalidParameterValue.NoFaceInPhoto", "照片中未检测到人脸，请让体检人正对镜头重新拍摄",
            "FailedOperation.ImageResolutionTooSmall", "照片分辨率过低（短边需不小于 64 像素），请重新拍摄",
            "FailedOperation.ImageSizeTooLarge", "照片体积过大，请压缩后重新拍摄",
            "InvalidParameterValue.ImageSizeTooBig", "照片体积过大，请压缩后重新拍摄",
            "InvalidParameterValue.ImageDownloadError", "照片读取失败，请重新拍摄",
            // 实测腾讯云返回的是 FailedOperation.ImageDecodeFailed（旧值写成 InvalidParameterValue 前缀，导致从未命中）
            "FailedOperation.ImageDecodeFailed", "照片格式无法识别，请使用 JPG/PNG 格式重新拍摄",
            "InvalidParameterValue.ImageDecodeFailed", "照片格式无法识别，请使用 JPG/PNG 格式重新拍摄",
            "InvalidParameterValue.ImageEmpty", "照片内容为空，请重新拍摄"
    );

    /**
     * 把腾讯云 SDK 异常翻译成带正确 HTTP 语义的业务异常。
     *
     * <p>照片不合格类（{@link #PHOTO_ERROR_HINTS}）→ 400，前端可提示用户重拍；
     * 其余（鉴权失败、服务不可用、限流等）→ 500，属需要排查的系统故障。</p>
     */
    private HisException toBizException(TencentCloudSDKException e, String fallbackMessage) {
        String hint = PHOTO_ERROR_HINTS.get(e.getErrorCode());
        if (hint != null) {
            log.warn("照片质量不合格：{} - {}", e.getErrorCode(), e.getMessage());
            return new HisException(hint, 400);
        }
        return new HisException(fallbackMessage);
    }

    /**
     * 人脸识别+活体验证综合验证
     * 验证流程：人脸比对 → 活体检测 → 同步人员库
     *
     * @param name    体检人姓名
     * @param pid     身份证号码
     * @param sex     性别
     * @param photo_1 身份证照片(base64)
     * @param photo_2 现场拍摄照片(base64)
     * @return true-验证通过，false-验证失败
     */
    public boolean verifyFaceModel(String name, String pid, String sex,
                                   String photo_1, String photo_2) {
        if (StrUtil.isBlank(secretId) || StrUtil.isBlank(secretKey)) {
            log.error("未配置腾讯云人脸识别密钥：请设置环境变量 TENCENT_CLOUD_SECRET_ID / TENCENT_CLOUD_SECRET_KEY，或写入 config/application-local.yaml");
            throw new HisException("人脸识别服务未配置密钥");
        }

        // 1. 初始化腾讯云客户端
        Credential cred = new Credential(secretId, secretKey);
        IaiClient client = new IaiClient(cred, region);

        // 2. 人脸比对：验证两张照片是否为同一人
        CompareFaceRequest compareRequest = new CompareFaceRequest();
        compareRequest.setImageA(photo_1);  // 身份证照片
        compareRequest.setImageB(photo_2);  // 现场照片

        CompareFaceResponse compareResponse;
        try {
            compareResponse = client.CompareFace(compareRequest);
        } catch (TencentCloudSDKException e) {
            log.error("人脸比对失败 - 姓名: {}, 身份证: {}", name, pid, e);
            throw toBizException(e, "人脸比对失败");
        }

        // 3. 判断相似度（阈值50分）
        Float score = compareResponse.getScore();
        log.info("人脸比对分数: {} - 姓名: {}, 身份证: {}", score, name, pid);

        if (score == null || score < COMPARE_THRESHOLD) {
            log.warn("人脸比对分数过低: {} - 姓名: {}, 身份证: {}", score, name, pid);
            return false;
        }

        // 4. 活体检测：防止照片攻击
        DetectLiveFaceAccurateRequest detectLiveFaceAccurateRequest = new DetectLiveFaceAccurateRequest();
        detectLiveFaceAccurateRequest.setImage(photo_2);

        DetectLiveFaceAccurateResponse detectLiveFaceAccurateResponse;
        try {
            detectLiveFaceAccurateResponse = client.DetectLiveFaceAccurate(detectLiveFaceAccurateRequest);
        } catch (TencentCloudSDKException e) {
            log.error("活体检测失败，姓名：{}，身份证：{}", name, pid, e);
            throw toBizException(e, "活体检测失败");
        }
        Float scoreDetect = detectLiveFaceAccurateResponse.getScore();
        if (scoreDetect == null || scoreDetect < LIVE_THRESHOLD) {
            log.warn("活体检测分数太低，姓名：{}，身份证：{}", name, pid);
            return false;
        }

        // 5. 活体验证通过后，同步人员库
        syncPersonToLibrary(client, name, pid, sex, photo_1);

        return true;
    }

    /**
     * 同步人员到腾讯云人员库
     * 逻辑：查询是否存在 → 不存在则创建
     *
     * <p>录入人员库是为将来的「进店提醒」做准备：老客户进门时被摄像头识别，
     * 系统即可提示工作人员其身份与历史体检记录。</p>
     */
    private void syncPersonToLibrary(IaiClient client, String name, String pid, String sex, String photo_1) {
        // 5.1 查询人员库中是否存在该体检人
        GetPersonBaseInfoRequest queryRequest = new GetPersonBaseInfoRequest();
        queryRequest.setPersonId(pid);

        GetPersonBaseInfoResponse queryResponse = null;
        try {
            queryResponse = client.GetPersonBaseInfo(queryRequest);
        } catch (TencentCloudSDKException e) {
            // 人员不存在是正常情况，其他错误才需处理
            if (!PERSON_NOT_EXIST.equals(e.getErrorCode())) {
                log.error("查询人员库失败 - 身份证: {}", pid, e);
                throw new HisException("查询人员库失败");
            }
        }

        // 5.2 如果人员不存在，创建新人员记录
        if (queryResponse == null || StrUtil.isBlank(queryResponse.getPersonName())) {
            CreatePersonRequest createRequest = new CreatePersonRequest();
            createRequest.setGroupId(groupId);
            createRequest.setPersonId(pid);
            createRequest.setPersonName(name);
            createRequest.setImage(photo_1);
            createRequest.setGender("男".equals(sex) ? 1L : 2L);
            createRequest.setQualityControl(4L);        // 最高质量控制
            createRequest.setUniquePersonControl(4L);   // 最高去重控制

            try {
                CreatePersonResponse createResponse = client.CreatePerson(createRequest);
                if (StrUtil.isBlank(createResponse.getFaceId())) {
                    log.error("添加人员到库失败 - FaceId为空 - 身份证: {}", pid);
                    throw new HisException("添加体检人到人员库失败");
                }
                log.info("人员添加成功 - 姓名: {}, 身份证: {}", name, pid);
            } catch (TencentCloudSDKException e) {
                log.error("添加人员到库失败 - 姓名: {}, 身份证: {}", name, pid, e);
                throw new HisException("添加体检人到人员库失败");
            }
        } else {
            log.debug("人员已存在于人员库 - 姓名: {}, 身份证: {}", name, pid);
        }
    }
}
