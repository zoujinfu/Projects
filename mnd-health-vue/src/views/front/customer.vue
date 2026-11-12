<template>
  <div class="customer-container">
    <el-menu :default-active="active" class="menu" @select="selectHandle">
      <el-menu-item index="FrontMine">
        <el-icon>
          <User />
        </el-icon>
        <span>账户信息</span>
      </el-menu-item>
      <el-menu-item index="FrontOrderList">
        <el-icon>
          <Tickets />
        </el-icon>
        <span>我的订单</span>
      </el-menu-item>
      <el-menu-item index="FrontAppointmentList">
        <el-icon>
          <Files />
        </el-icon>
        <span>体检预约</span>
      </el-menu-item>
      <el-menu-item index="FrontCustomerIm">
        <el-icon>
          <Collection />
        </el-icon>
        <span>客服咨询</span>
      </el-menu-item>
    </el-menu>
    <div class="content">
      <!-- 三级路由出口 -->
      <RouterView />
    </div>
  </div>
</template>

<script lang="ts" setup>
import { ref } from 'vue'
import router from '../../router/index'

// 响应式对象决定哪个菜单被激活（值对应菜单项的 index，即路由 name）。
let active = ref(String(router.currentRoute.value.name ?? ''))

function selectHandle(index: string) {
  router.push({ name: index })
}
</script>

<style lang="less" scoped>
@import url('customer.less');
</style>
