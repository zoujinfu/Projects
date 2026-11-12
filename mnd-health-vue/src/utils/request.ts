import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

/**
 * 全局请求/响应拦截器
 *
 * 作用：后端返回业务码 401（未登录 / token 失效 / 被踢下线）时，
 * 统一清理本地登录状态并跳回登录页，避免每个页面各写一遍判断。
 *
 * 注意：后端约定是 HTTP 状态码 200 + 响应体里的 code 表示业务结果，
 * 所以这里判断的是 response.data.code，而不是 response.status。
 */

// 后端业务码：401 表示未登录 / token 失效
const CODE_UNAUTHORIZED = 401

// 登录接口本身也会返回 401（用户名或密码错误），不能当成"登录过期"处理
const LOGIN_URL = '/mis/user/login'

// 并发请求同时失效时，只提示并跳转一次
let handlingUnauthorized = false

/**
 * 登录状态失效的统一处理：清 localStorage + 提示 + 跳登录页
 */
function handleUnauthorized() {
    if (handlingUnauthorized) {
        return
    }
    handlingUnauthorized = true
    // 2 秒内不再重复处理（页面初始化时常常是多个请求一起失败）
    setTimeout(() => {
        handlingUnauthorized = false
    }, 2000)

    localStorage.removeItem('token')
    localStorage.removeItem('permissions')

    ElMessage({
        type: 'warning',
        message: '登录状态已失效，请重新登录',
        duration: 1500,
    })

    // 用 replace 而不是 push：这是被动跳转，不该留在浏览器历史里，
    // 否则用户重新登录后按"后退"又会回到那个已经被踢下线的页面
    if (router.currentRoute.value.name !== 'MisLogin') {
        router.replace({ name: 'MisLogin' })
    }
}

export function setupRequestInterceptor() {
    axios.interceptors.response.use(
        (response) => {
            const result = response.data
            const url = response.config?.url || ''

            if (
                result &&
                typeof result === 'object' &&
                result.code === CODE_UNAUTHORIZED &&
                !url.includes(LOGIN_URL)
            ) {
                handleUnauthorized()
            }

            return response
        },
        (error) => {
            // 兜底：如果将来有网关/代理直接返回 HTTP 401，也按登录失效处理
            if (error?.response?.status === CODE_UNAUTHORIZED) {
                handleUnauthorized()
            }
            return Promise.reject(error)
        },
    )
}
