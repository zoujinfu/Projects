import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
// 全局拦截器：统一处理登录状态失效（业务码 401）
import { setupRequestInterceptor } from './utils/request'
import { minioUrl } from './utils/minio'
// 配置WebSocket
import VueNativeSockModule from "vue-native-websocket-vue3";
const VueNativeSock = (VueNativeSockModule as any).default;
// 新增内容：导入SVG依赖库，可以在页面上显示SVG图片
import 'virtual:svg-icons-register';

// 注册全局拦截器（各页面直接使用 axios 默认实例，所以在这里注册就能全局生效）
setupRequestInterceptor()

// 后端只开了 HTTPS（自签证书），WebSocket 也必须用 wss://：
// 用 ws:// 去打 TLS 端口时 Tomcat 直接回 400，连接永远建不起来，付款推送自然收不到。
// 页面由 Vite 开发服务器（http://localhost:5173）托管时后端在 8080；由 Spring Boot 托管时与页面同源。
const backendHost = location.port === '5173' ? `${location.hostname}:8080` : location.host
const WS_URL = `wss://${backendHost}/api/websocket/push/message`

const app = createApp(App)
app.use(router)
app.use(ElementPlus, { locale: zhCn })
// 插件必须在 mount 之前 use，否则组件 onMounted 里拿不到 $socket
app.use(VueNativeSock, WS_URL, {
  //收发消息自动按照json格式解析和序列化
  format: "json",
  // 如果WebSocket连接长时间不收发请求，会被服务端切断连接，下面的设置可以自动重连
  reconnection: true,
});
app.provide("minioUrl", minioUrl);
app.mount('#app')