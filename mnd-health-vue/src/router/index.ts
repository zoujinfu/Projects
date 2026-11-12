import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  // 路由模式：history模式，非hash模式
  history: createWebHistory(),
  // 配置具体的路由
  routes: [
    // 一级路由
    // 业务端
    {
      path: '/front',
      name: 'Front',
      component: () => import('@/views/front/main.vue'),
      children: [
        // 二级路由
        {
          path: 'index', // 不要以 / 开头
          name: 'FrontIndex',
          component: () => import('@/views/front/index.vue'),
        },
        {
          path: 'goods/:id',
          name: 'FrontGoods',
          component: () => import('@/views/front/goods.vue'),
        },
        {
          path: 'goods_list',
          name: 'FrontGoodsList',
          component: () => import('@/views/front/goods_list.vue'),
        },
        {
          path: 'goods_snapshot/:id/:mode',
          name: 'FrontGoodsSnapshot',
          component: () => import('@/views/front/goods_snapshot.vue'),
        },
        {
          path: 'customer',
          name: 'FrontCustomer',
          component: () => import('@/views/front/customer.vue'),

          children: [
            {
              path: 'mine',
              name: 'FrontMine',
              component: () => import('@/views/front/mine.vue'),
            },
            {
              path: 'order_list',
              name: 'FrontOrderList',
              component: () => import('@/views/front/order_list.vue'),
            },
            {
              path: 'appointment_list',
              name: 'FrontAppointmentList',
              component: () => import('@/views/front/appointment_list.vue'),
            },
            {
              path: 'customer_im',
              name: 'FrontCustomerIM',
              component: () => import('@/views/front/customer_im.vue'),
            },
          ],
        },
      ],
    },
    // mis端
    {
      path: '/mis',
      name: 'Mis',
      component: () => import('@/views/mis/main.vue'),
      children: [
        {
          path: 'home',
          name: 'MisHome',
          component: () => import('@/views/mis/home.vue'),
          meta: {
            title: '首页',
          },
        },
        {
          path: 'dept',
          name: 'MisDept',
          component: () => import('@/views/mis/dept.vue'),
          meta: {
            title: '部门管理',
            isTab: true,
          },
        },
        {
          path: 'role',
          name: 'MisRole',
          component: () => import('@/views/mis/role.vue'),
          meta: {
            title: '角色管理',
            isTab: true,
          },
        },
        {
          path: 'user',
          name: 'MisUser',
          component: () => import('@/views/mis/user.vue'),
          meta: {
            title: '用户管理',
            isTab: true,
          },
        },
        {
          path: 'goods',
          name: 'MisGoods',
          component: () => import('@/views/mis/goods.vue'),
          meta: {
            title: '体验套餐',
            isTab: true,
          },
        },
        {
          path: 'order',
          name: 'MisOrder',
          component: () => import('@/views/mis/order.vue'),
          meta: {
            title: '订单管理',
            isTab: true,
          },
        },
        {
          path: 'rule',
          name: 'MisRule',
          component: () => import('@/views/mis/rule.vue'),
          meta: {
            title: '促销规则',
            isTab: true,
          },
        },
        {
          path: 'customer_im',
          name: 'MisCustomerIm',
          component: () => import('@/views/mis/customer_im.vue'),
          meta: {
            title: '客服IM',
            isTab: true,
          },
        },
        {
          path: 'appointment',
          name: 'MisAppointment',
          component: () => import('@/views/mis/appointment.vue'),
          meta: {
            title: '体检预约',
            isTab: true,
          },
        },
        {
          path: 'customer_checkin',
          name: 'MisCustomerCheckin',
          component: () => import('@/views/mis/customer_checkin.vue'),
          meta: {
            title: '体检签到',
            isTab: true,
          },
        },
        {
          path: 'doctor_checkup',
          name: 'MisCheckup',
          component: () => import('@/views/mis/doctor_checkup.vue'),
          meta: {
            title: '医生检查',
            isTab: true,
          },
        },
        {
          path: 'flow_regulation',
          name: 'MisFlowRegulation',
          component: () => import('@/views/mis/flow_regulation.vue'),
          meta: {
            title: '人员限流',
            isTab: true,
          },
        },
        {
          path: 'checkup_report',
          name: 'MisCheckupReport',
          component: () => import('@/views/mis/checkup_report.vue'),
          meta: {
            title: '体检报告',
            isTab: true,
          },
        },
      ],
    },
    // mis端登录页面
    {
      path: '/mis/login',
      name: 'MisLogin',
      component: () => import('@/views/mis/login.vue'),
    },
    // 404
    {
      path: '/404',
      name: '404',
      component: () => import('@/views/404.vue'),
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/404',
    },
  ],
})

// router.beforeEach 在每次路由跳转前执行，用于权限控制、登录验证等全局路由守卫。
// to：要跳转到的目标路由对象
// from：当前离开的路由对象
router.beforeEach((to, from) => {
  const token = localStorage.getItem('token')
  const permissions = localStorage.getItem('permissions') || ''
  const isLoggedIn = !!token && !!permissions
  const path = to.path

  // 白名单：直接放行
  if (path === '/mis/login' || path === '/front/index') {
    return true
  }

  // MIS 端（除了登录页，其他都要登录）
  if (path.startsWith('/mis')) {
    if (isLoggedIn) {
      return true
    } else {
      return { path: '/mis/login' }
    }
  }

  // 业务端：客户详情、用户中心和商品快照需要登录（其他都不需要登录）
  // 注意：业务端客户登录只写入 token（不写 permissions，permissions 是 MIS 端专用），
  // 所以这里不能用 isLoggedIn 判断，否则已登录的客户会被弹回首页。
  if (path.startsWith('/front/customer') || path.startsWith('/front/goods_snapshot')) {
    if (token) {
      return true
    } else {
      return { path: '/front/index' }
    }
  }

  // 其他页面：放行
  return true
})

// 默认导出
export default router
