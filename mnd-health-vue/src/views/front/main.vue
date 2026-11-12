<template>
  <div>
    <div class="container">
      <header>
        <!-- first div -->
        <div class="logo-container">
          <img src="../../assets/front/index/logo.png" class="logo" />
          <div>
            <h3>美年大健康</h3>
            <p>www.mnhealth.com</p>
          </div>
        </div>
        <!-- second div -->
        <div class="search-container">
          <div class="search-box">
            <el-input
              v-model="header.keyword"
              size="large"
              maxlength="50"
              placeholder="请输入套餐名或编号"
              class="keyword-input"
              clearable
            >
              <template #append>
                <el-button @click="searchGoods" type="primary" size="large">搜索</el-button>
              </template>
            </el-input>
          </div>
          <div>
            <el-tag
              v-for="tag in header.tags"
              :key="tag.lable"
              :type="tag.type"
              effect="light"
              class="tag"
              @click="tagHandle(tag.lable)"
              round
            >
              {{ tag.lable }}
            </el-tag>
          </div>
        </div>
        <!-- thrid div -->
        <div class="actions-container">
          <el-button
            type="primary"
            size="large"
            v-if="dialog.status == 'logout'"
            @click="showDialog"
          >
            登录/注册
          </el-button>
          <div
            class="btn"
            v-if="dialog.status == 'login'"
            @click="router.push({ name: 'FrontMine' })"
          >
            <el-icon><User /></el-icon>
            <span>个人中心</span>
          </div>
          <div class="btn" v-if="dialog.status == 'login'" @click="logout">
            <el-icon><SwitchButton /></el-icon>
            <span>退出系统</span>
          </div>
        </div>
      </header>
    </div>

    <!-- 二级路由出口：必须在 .container 内，否则二级页面会按浏览器全宽渲染 -->
    <div class="main-content container">
      <RouterView :key="route.fullPath" />
    </div>

    <footer>
      <!-- gray area -->
      <div class="about-us-container">
        <ul class="list">
          <li class="item">
            <img src="../../assets/front/index/d1.svg" />
            <div>
              <h3>全国连锁</h3>
              <p>覆盖全国主要城市的专业体检网络，随时随地享受便捷服务</p>
            </div>
          </li>
          <li class="item">
            <img src="../../assets/front/index/d2.svg" />
            <div>
              <h3>智能管理</h3>
              <p>数字化健康档案系统,为您提供个性化的健康管理方案</p>
            </div>
          </li>
          <li class="item">
            <img src="../../assets/front/index/d3.svg" />
            <div>
              <h3>权威专家</h3>
              <p>由三甲医院资深医师组成的专业团队,确保检查结果准确可靠</p>
            </div>
          </li>
          <li class="item">
            <img src="../../assets/front/index/d4.svg" />
            <div>
              <h3>贴心服务</h3>
              <p>一对一健康顾问,报告专业解读,后续健康指导全程陪伴</p>
            </div>
          </li>
        </ul>
      </div>
      <!-- blue area  -->
      <!-- 蓝色区域 -->
      <div class="contact-us-container">
        <ul class="list">
          <!-- 美年大健康和电话 -->
          <li class="left">
            <!-- 美年大健康图片 -->
            <img src="../../assets/front/index/service.png" />
            <!-- 电话 -->
            <p class="tel">400-6666-8888</p>
          </li>
          <!-- 了解美年 -->
          <li>
            <ul class="link-list">
              <li><a href="">了解美年</a></li>
              <li><a href="">公司概况</a></li>
              <li><a href="">成长轨迹</a></li>
              <li><a href="">健康生态体系</a></li>
              <li><a href="">价值理念</a></li>
            </ul>
          </li>
          <!-- 健康资讯 -->
          <li>
            <ul class="link-list">
              <li><a href="">健康资讯</a></li>
              <li><a href="">最新动态</a></li>
              <li><a href="">媒体聚焦</a></li>
              <li><a href="">党建风采</a></li>
            </ul>
          </li>
          <!-- 服务支持 -->
          <li>
            <ul class="link-list">
              <li><a href="">服务支持</a></li>
              <li><a href="">常见问题</a></li>
              <li><a href="">在线预约</a></li>
              <li><a href="">报告查询</a></li>
              <li><a href="">服务条款</a></li>
            </ul>
          </li>
          <!-- 合作共赢 -->
          <li>
            <ul class="link-list">
              <li><a href="">合作共赢</a></li>
              <li><a href="">合作伙伴</a></li>
              <li><a href="">加入我们</a></li>
            </ul>
          </li>
          <!-- 公众号二维码和下载体检app的二维码 -->
          <li class="right">
            <div class="erCode">
              <p>微信公众号</p>
              <img src="../../assets/front/index/erCode-1.png" />
            </div>
            <div class="erCode">
              <p>下载体检APP</p>
              <img src="../../assets/front/index/erCode-2.png" />
            </div>
          </li>
        </ul>
      </div>
    </footer>
    <el-dialog v-model="dialog.visible" title="手机快速登录" width="400" class="dialog">
      <el-row>
        <el-col :span="24">
          <el-input
            v-model="dialog.phone"
            placeholder="输入手机号快捷登录"
            size="large"
            maxlength="11"
            clearable
          >
            <template #prepend>
              <el-icon><Iphone /></el-icon>
            </template>
          </el-input>
        </el-col>
      </el-row>
      <el-row :gutter="10">
        <el-col :span="16">
          <el-input
            v-model="dialog.code"
            placeholder="输入短信验证码"
            size="large"
            maxlength="6"
            clearable
          >
            <template #prepend>
              <el-icon><Message /></el-icon>
            </template>
          </el-input>
        </el-col>
        <el-col :span="8">
          <el-button
            size="large"
            class="receive-btn"
            type="primary"
            plain
            @click="sendSmsCode"
            :disabled="dialog.disabled"
          >
            {{ dialog.btnContent }}
          </el-button>
        </el-col>
      </el-row>
      <el-button type="primary" class="login-btn" size="large" @click="login"> 登录系统 </el-button>
    </el-dialog>
  </div>
</template>

<script lang="ts" setup>
import { isCode, isPhone, stringIsEmpty } from '@/utils/validate'
import { Iphone, Message, SwitchButton, User } from '@element-plus/icons-vue'
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { reactive } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import router from '../../router/index'

const route = useRoute()

interface DialogState {
  visible: boolean
  phone: string
  code: string
  disabled: boolean
  btnContent: string
  num: number
  status: 'login' | 'logout' | 'register'
  timer: number | undefined
}

const dialog = reactive<DialogState>({
  visible: false,
  phone: '',
  code: '',
  disabled: false,
  btnContent: '获取验证码',
  num: 0,
  status: 'logout',
  timer: undefined,
})

interface CustomerInfo {
  customerName: null | string
  gender: null | string
  phone: null | string
  photoUrl: undefined | string
  registerTime: null | string
  count: number
  number: number
  amount: number
}

const data: CustomerInfo = reactive({
  customerName: null,
  gender: null,
  phone: null,
  photoUrl: undefined,
  registerTime: null,
  count: 0,
  number: 0,
  amount: 0,
})

const loadCustomerInfo = async () => {
  const token = localStorage.getItem('token')
  if (!token) {
    return
  }
  try {
    const response = await axios.get('/api/front/customer/summary', {
      headers: { satoken: token },
    })
    const result = response.data.data
    Object.assign(data, {
      customerName: result.customerName || '为填写',
      gender: result.gender || '为填写',
      phone: result.phone || '为填写',
      photoUrl: result.photoUrl || '为填写',
      registerTime: result.registerTime || '为填写',
      count: result.totalCount || 0,
      number: result.totalQuantity || 0,
      amount: result.totalAmount || 0,
    })
  } catch (error) {
    console.error('加载用户信息失败:', error)
  }
}

const dataRule = reactive({
  phone: [{ required: true, pattern: '^1[1-9]\d{9}$', message: '手机号码错误' }],
})

const sendSmsCode = async () => {
  const phone = dialog.phone

  if (stringIsEmpty(phone)) {
    ElMessage.error({
      message: '请输入手机号',
      duration: 1200,
    })
    return
  }

  if (!isPhone(phone)) {
    ElMessage.error({
      message: '请输入正确的手机号',
      duration: 1200,
    })
    return
  }

  if (dialog.disabled) {
    return
  }

  try {
    const response = await axios.post('/api/front/customer/sms-codes', {
      phone,
    })
    const result = response.data
    const msg = response.data.msg

    if (result.code === 200) {
      ElMessage.success({
        message: msg,
        duration: 1200,
      })
      let remaining = 60

      dialog.disabled = true
      dialog.btnContent = `${remaining}秒后重新获取`

      if (dialog.timer) {
        clearInterval(dialog.timer)
      }

      dialog.timer = setInterval(() => {
        remaining--
        if (remaining > 0) {
          dialog.btnContent = `${remaining}秒后重新获取`
        } else {
          dialog.disabled = false
          dialog.btnContent = '获取短信验证码'
          clearInterval(dialog.timer)
          dialog.timer = undefined
        }
      }, 1000)
    } else {
      ElMessage.error({
        message: msg || '短信发送失败,请稍候在试',
        duration: 1200,
      })
    }
  } catch (error) {
    ElMessage.error({
      message: '网络异常,请稍后重试',
      duration: 1200,
    })
  }
}

const login = async () => {
  const { phone, code } = dialog

  if (stringIsEmpty(phone)) {
    ElMessage.error({
      message: '请输入手机号',
      duration: 1200,
    })
    return
  }
  if (!isPhone(phone)) {
    ElMessage.error({
      message: '请输入正确的手机号',
      duration: 1200,
    })
    return
  }
  if (stringIsEmpty(code)) {
    ElMessage.error({
      message: '请输入验证码',
      duration: 1200,
    })
    return
  }

  if (!isCode(code)) {
    ElMessage.error({
      message: '请输入正确的验证码',
      duration: 1200,
    })
    return
  }

  try {
    const { data } = await axios.post('/api/front/customer/login', {
      phone,
      code,
    })

    const { code: statusCode, msg, data: responseData } = data

    if (statusCode === 200 && responseData?.result) {
      Object.assign(dialog, {
        phone: null,
        code: null,
        visible: false,
        status: 'login',
      })
      localStorage.setItem('token', responseData.token)
      ElMessage.success({ message: msg || '登录成功', duration: 1200 })
    } else {
      ElMessage.error({ message: msg || '登录失败', duration: 1200 })
    }
  } catch (error) {
    console.error('登录请求失败:', error)
    ElMessage.error({ message: '网络异常,请稍后重试', duration: 1200 })
  }
}

const checkLogin = async () => {
  const token = localStorage.getItem('token')

  if (!token) {
    dialog.status = 'logout'
    return
  }

  try {
    const response = await axios.get('/api/front/customer/auth/status', {
      headers: { satoken: token },
    })
    const respData = response.data
    const isLogin = respData.data?.result ?? false
    dialog.status = isLogin ? 'login' : 'logout'
  } catch (error) {
    console.error('检查登录状态失败:', error)
    ElMessage.error({ message: '网络异常,请稍后重试', duration: 1200 })
    localStorage.removeItem('token')
  }
}

checkLogin()

const closeDialog = () => {
  dialog.visible = false
}
// 显示登录弹窗
const showDialog = () => {
  dialog.visible = true
}
const logout = async () => {
  try {
    const token = localStorage.getItem('token')

    if (!token) {
      dialog.status = 'logout'
      router.push({ name: 'FrontIndex' })
      return
    }

    await axios.delete('/api/front/customer/auth/session', {
      headers: { satoken: token },
    })
    localStorage.removeItem('token')
    dialog.status = 'logout'
    router.push({ name: 'FrontIndex' })
    ElMessage.success({ message: '退出成功', duration: 1200 })
  } catch (error) {
    ElMessage.error({ message: '网络异常,请稍后重试', duration: 1200 })
  }
}

const searchGoods = () => {
  // 直接路由跳转
  router.push({
    name: 'FrontGoodsList',
    query: {
      keyword: header.keyword,
      _: new Date().getTime(), // 提交时间戳，避免走缓存。
    },
  })
}

// 将标签中的内容设置到搜索框中。
const tagHandle = (tagLabel: string) => {
  header.keyword = tagLabel
}

const header = reactive({
  keyword: '',
  tags: [
    {
      lable: '青少年体检',
      type: 'info',
    },
    {
      lable: '婚前体检',
      type: 'info',
    },
    {
      lable: '精英体检',
      type: 'info',
    },
  ] as const,
})

// 初始化搜索框：以地址栏中的 keyword 为准
header.keyword = router.currentRoute.value.query.keyword as string
</script>

<style lang="less" scoped>
@import url('main.less');
</style>
