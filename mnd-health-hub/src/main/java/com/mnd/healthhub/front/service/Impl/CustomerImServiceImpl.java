package com.mnd.healthhub.front.service.Impl;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.db.mapper.CrmCustomerImMapper;
import com.mnd.healthhub.db.mapper.CrmCustomerMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.service.CustomerImService;
import com.tencentyun.TLSSigAPIv2;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class CustomerImServiceImpl implements CustomerImService {

    @Value("${tencent.im.sdkAppId}")
    private Long sdkAppId;

    @Value("${tencent.im.secretKey}")
    private String secretKey;

    @Value("${tencent.im.managerId}")
    private String managerId;

    @Value("${tencent.im.customerServiceId}")
    private String customerServiceId;

    @Resource
    private CrmCustomerMapper crmCustomerMapper;

    @Resource
    private CrmCustomerImMapper crmCustomerImMapper;

    private static final String BASE_URL = "https://console.tim.qq.com/";
    private static final int USER_SIG_EXPIRE = 180 * 86400; // 180天
    private static final String ACCOUNT_IMPORTED = "Imported";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createAccount(int customerId) {
        // 1. 从大健康系统中查询客户的信息
        Map<String, Object> customer = crmCustomerMapper.selectById(customerId);
        if (customer == null) {
            throw new HisException("客户信息不存在");
        }
        String phone = MapUtil.getStr(customer, "phone");
        String photoUrl = MapUtil.getStr(customer, "photoUrl");

        // 2. 生成客户IM账号，格式：customer_客户ID
        String account = "customer_" + customerId;
        String nickname = "客户_" + phone;

        // 3. 初始化腾讯IM签名生成器
        TLSSigAPIv2 api = new TLSSigAPIv2(sdkAppId, secretKey);

        // 4. 生成客户账号签名，有效期180天。客户拿着这个签名，就能直接进入腾讯IM聊天
        String userSigForCustomer = api.genUserSig(account, USER_SIG_EXPIRE);

        // 5. 保存返回的结果（最终result是需要返回给前端项目的）
        Map<String, Object> result = new HashMap<>();
        result.put("sdkAppId", sdkAppId);
        result.put("account", account);
        result.put("userSig", userSigForCustomer);

        // 6. 再生成管理员账号签名，用于后续API调用
        String adminSig = api.genUserSig(managerId, USER_SIG_EXPIRE);

        // 7. 查询客户IM账号是否存在
        boolean accountExists = checkAccountExists(account, adminSig);

        // 8. 如果客户IM账号不存在，则创建
        boolean isNewAccount = false;
        if (!accountExists) {
            createImAccount(account, nickname, photoUrl, adminSig);
            isNewAccount = true;
        }

        // 9. 给新的客户IM账号添加客服好友
        if (isNewAccount) {
            addFriend(account, adminSig);
        }

        // 10. 记录登录时间（没有记录就插入，有记录则更新最后登录时间）
        int rows = crmCustomerImMapper.insertOrUpdate(customerId);
        if (rows == 0) {
            log.error("创建客户IM账号登录记录失败，客户账号ID：{}", customerId);
            throw new HisException("创建客户IM账号登录记录失败，客户账号ID：" + customerId);
        }

        // 11. 发送欢迎语
        sendWelcomeMessage(account);

        return result;
    }

    /**
     * 检查IM账号是否存在
     */
    private boolean checkAccountExists(String account, String adminSig) {
        String url = buildUrl("v4/im_open_login_svc/account_check", adminSig);

        // 构建请求体：检查指定账号
        JSONObject requestBody = new JSONObject();
        requestBody.set("CheckItem",
                Collections.singletonList(Collections.singletonMap("UserID", account)));

        String response = HttpUtil.post(url, requestBody.toString());
        JSONObject result = JSONUtil.parseObj(response);

        Integer errorCode = result.getInt("ErrorCode");
        String errorInfo = result.getStr("ErrorInfo");

        if (errorCode != 0) {
            log.error("查询客户IM账号失败：{}", errorInfo);
            throw new HisException("客服系统异常");
        }

        JSONArray resultItems = result.getJSONArray("ResultItem");
        JSONObject item = resultItems.getJSONObject(0);
        String accountStatus = item.getStr("AccountStatus");

        return ACCOUNT_IMPORTED.equals(accountStatus);
    }

    /**
     * 创建IM账号
     */
    private void createImAccount(String account, String nickname, String photoUrl, String adminSig) {
        String url = buildUrl("v4/im_open_login_svc/account_import", adminSig);

        JSONObject requestBody = new JSONObject();
        requestBody.set("UserID", account);
        requestBody.set("Nick", nickname);
        if (photoUrl != null) {
            requestBody.set("FaceUrl", photoUrl);
        }

        String response = HttpUtil.post(url, requestBody.toString());
        JSONObject result = JSONUtil.parseObj(response);

        Integer errorCode = result.getInt("ErrorCode");
        String errorInfo = result.getStr("ErrorInfo");

        if (errorCode != 0) {
            log.error("创建客户IM账号失败：{}", errorInfo);
            throw new HisException("客服系统异常");
        }
    }

    /**
     * 给客户IM账号添加客服好友
     */
    private void addFriend(String account, String adminSig) {
        // 构建添加好友的REST API URL，使用管理员身份调用腾讯IM添加好友接口
        String url = buildUrl("v4/sns/friend_add", adminSig);

        // 构建添加好友的请求体JSON对象
        JSONObject friendItem = new JSONObject();
        friendItem.set("To_Account", customerServiceId); // 设置要添加的好友账号（客服账号）
        friendItem.set("AddSource", "AddSource_Type_Web"); // 设置好友来源为Web端

        JSONObject requestBody = new JSONObject();
        requestBody.set("From_Account", account); // 设置发起好友请求的客户账号
        requestBody.set("AddFriendItem", Collections.singletonList(friendItem));

        // 发送HTTP POST请求执行添加好友操作
        String response = HttpUtil.post(url, requestBody.toString());
        JSONObject result = JSONUtil.parseObj(response);

        // 检查API调用是否成功
        Integer errorCode = result.getInt("ErrorCode");
        String errorInfo = result.getStr("ErrorInfo");

        if (errorCode != 0) {
            log.error("添加客服IM好友失败：{}", errorInfo);
            throw new HisException("客服系统异常");
        }

        // 解析添加好友的具体结果
        JSONArray resultItems = result.getJSONArray("ResultItem");
        JSONObject item = resultItems.getJSONObject(0);

        // 获取单个好友添加操作的结果代码和信息
        Integer resultCode = item.getInt("ResultCode");
        String resultInfo = item.getStr("ResultInfo");

        // 检查具体的好友添加操作是否成功
        if (resultCode != 0) {
            log.error("添加客服IM好友失败：{}", resultInfo);
            throw new HisException("客服系统异常");
        }
    }

    /**
     * 发送欢迎语
     */
    private void sendWelcomeMessage(String account) {
        // 生成客服账号签名
        TLSSigAPIv2 api = new TLSSigAPIv2(sdkAppId, secretKey);
        String customerServiceSig = api.genUserSig(customerServiceId, USER_SIG_EXPIRE);

        // 构建发送消息的REST API URL，使用客服身份调用腾讯IM发送消息接口
        String url = buildUrlForService(customerServiceSig);

        // 构建发送消息的请求体JSON对象
        JSONObject requestBody = new JSONObject();
        requestBody.set("SyncOtherMachine", 2); // 欢迎词消息不同步至发送方
        requestBody.set("To_Account", account);
        requestBody.set("MsgLifeTime", 120); // 消息保存两分钟
        requestBody.set("MsgRandom", RandomUtil.randomInt(1, 99999999)); // 用于消息去重

        // 构建消息体
        JSONObject msgContent = new JSONObject();
        msgContent.set("Text", "您好，有什么可以帮您吗？");

        JSONObject msgBodyItem = new JSONObject();
        msgBodyItem.set("MsgType", "TIMTextElem"); // 文本消息
        msgBodyItem.set("MsgContent", msgContent);

        requestBody.set("MsgBody", Collections.singletonList(msgBodyItem));

        // 发送HTTP POST请求执行发送消息操作
        String response = HttpUtil.post(url, requestBody.toString());
        JSONObject result = JSONUtil.parseObj(response);

        Integer errorCode = result.getInt("ErrorCode");
        String errorInfo = result.getStr("ErrorInfo");

        if (errorCode != 0) {
            log.error("发送欢迎词失败：{}", errorInfo);
            throw new HisException("客服系统异常");
        }
    }

    /**
     * 构建腾讯IM REST API URL（管理员身份）
     */
    private String buildUrl(String apiPath, String userSig) {
        return BASE_URL + apiPath
                + "?sdkappid=" + sdkAppId
                + "&identifier=" + managerId
                + "&usersig=" + userSig
                + "&random=" + RandomUtil.randomInt(1, 99999999)
                + "&contenttype=json";
    }

    /**
     * 构建腾讯IM REST API URL（使用客服身份）
     */
    private String buildUrlForService(String userSig) {
        return BASE_URL + "v4/openim/sendmsg?sdkappid=" + sdkAppId
                + "&identifier=" + customerServiceId
                + "&usersig=" + userSig
                + "&random=" + RandomUtil.randomInt(1, 99999999)
                + "&contenttype=json";
    }
}
