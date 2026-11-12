<template>
  <div class="page">
    <div class="panel">
      <div class="left">
        <img src="../../assets/login/logo.png" class="logo" />
        <img src="../../assets/login/big.png" class="big" />
      </div>
      <div class="right">
        <div class="title-container">
          <h2>美年大健康体检系统</h2>
          <span>v1.0</span>
        </div>
        <div>
          <div class="row">
            <el-input
              v-model="loginInfo.username"
              placeholder="请输入用户名"
              :prefix-icon="User"
              size="large"
              clearable
            ></el-input>
          </div>
          <div class="row">
            <el-input
              v-model="loginInfo.password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              size="large"
              clearable
              show-password
              type="password"
            ></el-input>
          </div>
          <div class="row">
            <el-button type="primary" class="btn" size="large" @click="login">登录系统</el-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script lang="ts" setup>
import { Lock, User } from '@element-plus/icons-vue'
import { getCurrentInstance, reactive } from 'vue'

const { proxy } = getCurrentInstance()!

//login info
const loginInfo = reactive({
  username: '',
  password: '',
})

import router from '@/router'
import { isPassword, isUsername } from '@/utils/validate'
import axios from 'axios'
import { ElMessage } from 'element-plus'

async function login() {
  const username = loginInfo.username
  const password = loginInfo.password
  if (!isUsername(username)) {
    // check username format
    ElMessage({
      type: 'error',
      message: '请输入正确的用户名',
      duration: 1200,
    })
  } else if (!isPassword(password)) {
    // check password format
    ElMessage({
      type: 'error',
      message: '请输入正确的密码',
      duration: 1200,
    })
  } else {
    try {
      const response = await axios.post('/api/mis/user/login', {
        username,
        password,
      })
      const result = response.data
      if (result.code === 200) {
        const token = result.data.token
        const permissions = JSON.stringify(result.data.permissions)
        localStorage.setItem('token', token)
        localStorage.setItem('permissions', permissions)
        router.push({ name: 'MisHome' })
      } else {
        ElMessage({
          type: 'error',
          message: result.msg || ' 登录失败 ',
          duration: 1200,
        })
      }
    } catch {
      ElMessage.error('网络异常,请稍候再试')
    }
  }
  return
}
</script>

<style lang="less" scoped>
@import url('login.less');
</style>
