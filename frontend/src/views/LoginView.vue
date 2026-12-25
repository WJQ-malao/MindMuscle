<template>
  <div class="login-page" :class="{ 'splash-on': splash.show }">
    <!-- 漂浮装饰 -->
    <div class="shape s1" /><div class="shape s2" /><div class="shape s3" />
    <div class="float-card fc1" /><div class="float-card fc2" />

    <!-- 左侧品牌视觉（splash 出现时隐藏，避免过渡页淡出时透出登录表单） -->
    <aside v-show="!splash.show" class="brand">
      <div class="brand-head">
        <div class="app-icon">🏋️</div>
        <span class="brand-name">MindMuscle</span>
      </div>
      <div class="brand-body">
        <h1>智能健身<br />科学训练</h1>
        <p>RAG 知识库 + AI 教练 + 数据看板<br />你的个性化健身伙伴</p>
        <ul class="brand-points">
          <li><b>AI 教练</b>基于知识库的流式对话，一句话生成训练计划</li>
          <li><b>数据看板</b>体重趋势、肌群分布、打卡热力图一目了然</li>
          <li><b>训练计划</b>按周管理，逐组打卡，容量自动统计</li>
        </ul>
      </div>
      <div class="brand-foot">MindMuscle · 基于 SpringBoot 与 RAG 的个性化健身系统</div>
    </aside>

    <!-- 右侧登录卡片（splash 出现时隐藏） -->
    <main v-show="!splash.show" class="panel">
      <div class="card">
        <h2 class="card-title">欢迎来到 MindMuscle</h2>
        <p class="card-sub">{{ isRegister ? '创建账号，开始你的健身之旅' : '登录以继续使用' }}</p>

        <div class="tabs">
          <button class="tab" :class="{ active: !isRegister }" @click="isRegister = false; step = 1">登录</button>
          <button class="tab" :class="{ active: isRegister }" @click="isRegister = true; step = 1">注册</button>
          <span class="tab-ink" :style="isRegister ? 'transform: translateX(100%)' : 'transform: translateX(0)'" />
        </div>

        <el-steps v-if="isRegister" :active="step - 1" align-center finish-status="success" class="steps">
          <el-step title="账号信息" />
          <el-step title="身体数据" />
        </el-steps>

        <el-form :model="form" size="large" @keyup.enter="onSubmit">
          <template v-if="!isRegister || step === 1">
            <el-form-item>
              <el-input v-model="form.username" placeholder="用户名" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="form.password" type="password" placeholder="密码" show-password />
            </el-form-item>
            <template v-if="isRegister">
              <el-form-item>
                <el-input v-model="form.confirmPassword" type="password" placeholder="确认密码" show-password />
              </el-form-item>
              <el-form-item>
                <el-input v-model="form.nickname" placeholder="昵称（可选）" />
              </el-form-item>
            </template>
          </template>
          <template v-else>
            <el-form-item>
              <el-input-number v-model="form.heightCm" :min="100" :max="230" placeholder="身高 cm" style="width: 100%" />
            </el-form-item>
            <el-form-item>
              <el-input-number v-model="form.weightKg" :min="20" :max="300" :precision="1" placeholder="体重 kg" style="width: 100%" />
            </el-form-item>
            <el-form-item>
              <el-input-number v-model="form.bodyFat" :min="1" :max="60" :precision="1" placeholder="体脂率 %（可选）" style="width: 100%" />
            </el-form-item>
          </template>

          <el-button v-if="isRegister && step === 2" style="width: 100%; margin-bottom: 10px" @click="step = 1">
            上一步
          </el-button>
          <el-button class="submit" type="primary" style="width: 100%" :loading="loading" @click="onSubmit">
            {{ submitText }}
          </el-button>
        </el-form>
      </div>
      <div class="panel-foot">欢迎页过渡 · 登录成功后将进入系统</div>
    </main>

    <footer v-show="!splash.show" class="login-icp">
      <a href="https://beian.miit.gov.cn/" target="_blank" rel="noopener">粤ICP备2026213331号-1</a>
      <a href="https://beian.mps.gov.cn/#/query/webSearch?code=44152102000215" rel="noreferrer" target="_blank">粤公网安备44152102000215号</a>
    </footer>

    <!-- 登录成功欢迎过渡页（科技风：深空底 + 网格 + 三环流转能量核，停留 ~2 秒后渐变进入系统） -->
    <transition name="splash">
      <div v-if="splash.show" class="splash" :class="{ leaving: splash.leaving }">
        <div class="grid" />
        <div class="orb o1" /><div class="orb o2" /><div class="orb o3" />
        <div class="splash-inner">
          <div class="tech-logo">
            <span class="ring r1" />
            <span class="ring r2" />
            <span class="ring r3" />
            <span class="core">
              <svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="#fff"
                   stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                <path d="M4 9v6M7.5 6.5v11M16.5 6.5v11M20 9v6M7.5 12h9" />
              </svg>
            </span>
          </div>
          <div class="splash-title">{{ splashText }}</div>
          <div class="splash-name">{{ splash.nickname }}</div>
          <div class="splash-bar"><i /></div>
          <div class="splash-tip">正在进入系统…</div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi, metricApi } from '../api'

const router = useRouter()
const isRegister = ref(false)
const step = ref(1)
const loading = ref(false)
const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  heightCm: 170 as number | undefined,
  weightKg: undefined as number | undefined,
  bodyFat: undefined as number | undefined,
})

/** 欢迎过渡页状态 */
const splash = reactive({ show: false, leaving: false, nickname: '' })
const splashText = computed(() => (isRegister.value ? '注册成功' : '登录成功'))

watch(() => splash.show, (show) => {
  const color = show ? '#060a1c' : ''
  document.documentElement.style.backgroundColor = color
  document.body.style.backgroundColor = color
})

onBeforeUnmount(() => {
  document.documentElement.style.backgroundColor = ''
  document.body.style.backgroundColor = ''
})

const submitText = computed(() => {
  if (!isRegister.value) return '登 录'
  return step.value === 1 ? '下一步' : '完成注册'
})

async function onSubmit() {
  if (!isRegister.value) {
    if (!form.username || !form.password) {
      ElMessage.warning('请输入用户名和密码')
      return
    }
    await doLogin()
    return
  }
  if (step.value === 1) {
    if (!form.username || !form.password) {
      ElMessage.warning('请输入用户名和密码')
      return
    }
    if (form.confirmPassword !== form.password) {
      ElMessage.warning('两次输入的密码不一致')
      return
    }
    step.value = 2
    return
  }
  if (!form.weightKg) {
    ElMessage.warning('请填写体重')
    return
  }
  await doRegister()
}

async function doLogin() {
  loading.value = true
  try {
    const res: any = await authApi.login({ username: form.username, password: form.password })
    saveSession(res.data)
    enterSplash(res.data.nickname)
  } catch {
    // 错误提示已由拦截器统一弹出
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  loading.value = true
  try {
    const res: any = await authApi.register({
      username: form.username,
      password: form.password,
      nickname: form.nickname,
      heightCm: form.heightCm,
    })
    saveSession(res.data)
    try {
      await metricApi.add({
        weightKg: form.weightKg!,
        bodyFat: form.bodyFat,
        recordDate: new Date().toISOString().slice(0, 10),
      })
    } catch {
      // 体重记录失败不阻塞注册流程
    }
    enterSplash(res.data.nickname)
  } catch {
    // 错误提示已由拦截器统一弹出
  } finally {
    loading.value = false
  }
}

/** 欢迎过渡页：停留约 1.6s → 渐变淡出 0.4s → 进入系统 */
function enterSplash(nickname: string) {
  splash.nickname = nickname || form.username
  splash.show = true
  splash.leaving = false
  setTimeout(() => {
    splash.leaving = true
  }, 1600)
  setTimeout(() => {
    const isAdmin = localStorage.getItem('role') === 'ADMIN'
    router.push(isMobile() ? (isAdmin ? '/m/admin' : '/m/home') : '/')
  }, 2050)
}

function saveSession(data: any) {
  localStorage.setItem('token', data.token)
  localStorage.setItem('nickname', data.nickname)
  localStorage.setItem('username', data.username)
  localStorage.setItem('role', data.role)
  localStorage.setItem('roles', JSON.stringify(data.roles ?? []))
  if (data.avatar) localStorage.setItem('avatar', data.avatar)
}

function isMobile() {
  return window.innerWidth < 768 || /Android|iPhone|Mobile/i.test(navigator.userAgent)
}
</script>

<style scoped>
/* 欢迎过渡期间隐藏底层一切内容，防止淡出时透出登录页 */
.login-page.splash-on .shape,
.login-page.splash-on .float-card {
  visibility: hidden;
}

/* ===== 页面基底：浅色高级感 + 漂浮几何 ===== */
.login-page {
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  position: relative;
  overflow: hidden;
  background: #f4f6fb;
}
.shape {
  position: absolute; border-radius: 50%; filter: blur(70px); opacity: 0.55; pointer-events: none;
}
.s1 { width: 420px; height: 420px; background: #cfdcff; top: -120px; left: -120px; animation: drift 14s ease-in-out infinite; }
.s2 { width: 320px; height: 320px; background: #e4d6ff; bottom: -100px; left: 38%; animation: drift 11s ease-in-out infinite reverse; }
.s3 { width: 260px; height: 260px; background: #d2f0ff; top: 10%; right: -80px; animation: drift 16s ease-in-out infinite; }
.float-card {
  position: absolute; border-radius: 22px; pointer-events: none;
  background: linear-gradient(135deg, #4f7cff, #a55cf0); opacity: 0.10;
}
.fc1 { width: 110px; height: 110px; left: 34%; top: 14%; transform: rotate(18deg); animation: bob 9s ease-in-out infinite; }
.fc2 { width: 70px; height: 70px; left: 6%; bottom: 12%; transform: rotate(-12deg); animation: bob 12s ease-in-out infinite reverse; }
@keyframes drift {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(30px, -24px); }
}
@keyframes bob {
  0%, 100% { transform: rotate(18deg) translateY(0); }
  50% { transform: rotate(18deg) translateY(-16px); }
}

/* ===== 左侧品牌视觉 ===== */
.brand {
  flex: 1.15;
  position: relative; z-index: 1;
  padding: 44px 40px 28px 56px;
  display: flex; flex-direction: column;
}
.brand-head { display: flex; align-items: center; gap: 12px; }
.app-icon {
  width: 44px; height: 44px; border-radius: 12px;
  background: linear-gradient(135deg, #4f7cff, #9456e8);
  display: flex; align-items: center; justify-content: center;
  font-size: 24px; box-shadow: 0 8px 20px rgba(94, 108, 240, 0.35);
}
.brand-name { font-size: 20px; font-weight: 700; color: #1f2329; letter-spacing: 0.4px; }
.brand-body { margin-top: 12vh; }
.brand-body h1 {
  font-size: 40px; line-height: 1.25; margin: 0 0 14px;
  color: #1f2329; letter-spacing: 2px; font-weight: 800;
}
.brand-body p { font-size: 14px; color: #6b7280; line-height: 1.8; margin: 0 0 34px; }
.brand-points { list-style: none; margin: 0; padding: 0; }
.brand-points li {
  font-size: 13px; color: #6b7280; margin-bottom: 14px;
  padding: 10px 16px; background: rgba(255, 255, 255, 0.7);
  border: 1px solid rgba(255, 255, 255, 0.9);
  border-radius: 12px; backdrop-filter: blur(6px);
  max-width: 380px;
}
.brand-points b { color: #1f2329; margin-right: 10px; }
.brand-foot { margin-top: auto; font-size: 12px; color: #a0a6b3; }

/* ===== 右侧卡片 ===== */
.panel {
  flex: 1; position: relative; z-index: 1;
  display: flex; flex-direction: column;
  align-items: center; justify-content: center;
  padding: 24px;
}
.card {
  width: 400px; max-width: 100%;
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 24px 64px rgba(31, 45, 61, 0.10);
  padding: 34px 34px 28px;
}
.card-title { text-align: center; margin: 0 0 6px; font-size: 22px; color: #1f2329; }
.card-sub { text-align: center; color: #8a8f99; font-size: 13px; margin: 0 0 22px; }

/* 分段选项卡 */
.tabs {
  position: relative; display: flex;
  background: #f2f4f9; border-radius: 12px; padding: 4px;
  margin-bottom: 22px;
}
.tab {
  flex: 1; position: relative; z-index: 1;
  border: none; background: transparent; cursor: pointer;
  padding: 9px 0; font-size: 14px; color: #6b7280; border-radius: 9px;
  transition: color 0.25s;
}
.tab.active { color: #1f2329; font-weight: 600; }
.tab-ink {
  position: absolute; top: 4px; bottom: 4px; left: 4px; width: calc(50% - 4px);
  background: #fff; border-radius: 9px;
  box-shadow: 0 2px 8px rgba(31, 45, 61, 0.08);
  transition: transform 0.28s ease;
}
.steps { margin-bottom: 20px; }

/* 填充式输入框（高级感） */
.card :deep(.el-input__wrapper) {
  background: #f5f6fa;
  box-shadow: none;
  border-radius: 10px;
  padding: 2px 14px;
}
.card :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 2px rgba(79, 124, 255, 0.18);
  background: #fff;
}
.submit {
  height: 44px; font-size: 15px; letter-spacing: 6px;
  border: none; border-radius: 10px; margin-top: 4px;
  background: linear-gradient(90deg, #4f7cff, #9456e8);
  box-shadow: 0 8px 20px rgba(94, 108, 240, 0.32);
  transition: transform 0.15s ease, opacity 0.2s;
}
.submit:hover { opacity: 0.93; transform: translateY(-1px); }
.panel-foot { margin-top: 18px; font-size: 12px; color: #b0b5bf; }
.login-icp {
  position: absolute; left: 0; right: 0; bottom: 10px; z-index: 2;
  display: flex; flex-wrap: wrap; justify-content: center; gap: 16px;
  font-size: 12px; color: #909399; pointer-events: none;
}
.login-icp a { color: inherit; text-decoration: none; pointer-events: auto; }
.login-icp a:hover { color: #409eff; text-decoration: underline; }

/* ===== 欢迎过渡页（科技风） ===== */
.splash {
  position: fixed; inset: 0; z-index: 3000;
  min-height: 100vh; min-height: 100dvh;
  display: flex; align-items: center; justify-content: center;
  background:
    radial-gradient(ellipse 80% 60% at 20% 10%, rgba(79, 124, 255, 0.18), transparent 60%),
    radial-gradient(ellipse 70% 55% at 85% 85%, rgba(148, 86, 232, 0.16), transparent 60%),
    #060a1c;
  background-color: #060a1c;
  transition: opacity 0.4s ease;
  overflow: hidden;
}
.splash.leaving { opacity: 0; }

/* 透视网格地面 */
.grid {
  position: absolute; inset: 0; pointer-events: none;
  background-image:
    linear-gradient(rgba(126, 168, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(126, 168, 255, 0.07) 1px, transparent 1px);
  background-size: 44px 44px;
  -webkit-mask-image: radial-gradient(ellipse at center, #000 25%, transparent 78%);
  mask-image: radial-gradient(ellipse at center, #000 25%, transparent 78%);
  animation: gridflow 6s linear infinite;
}
@keyframes gridflow {
  from { background-position: 0 0, 0 0; }
  to { background-position: 44px 44px, 44px 44px; }
}

/* 漂浮能量光晕 */
.orb { position: absolute; border-radius: 50%; filter: blur(70px); mix-blend-mode: screen; pointer-events: none; }
.o1 { width: 340px; height: 340px; background: rgba(56, 120, 255, 0.35); top: -80px; left: -60px; animation: orbdrift 9s ease-in-out infinite; }
.o2 { width: 280px; height: 280px; background: rgba(148, 86, 232, 0.30); bottom: -60px; right: -40px; animation: orbdrift 11s ease-in-out infinite reverse; }
.o3 { width: 200px; height: 200px; background: rgba(0, 220, 255, 0.22); top: 55%; left: 60%; animation: orbdrift 13s ease-in-out infinite; }
@keyframes orbdrift {
  0%, 100% { transform: translate(0, 0) scale(1); }
  50% { transform: translate(36px, -28px) scale(1.12); }
}

.splash-inner { text-align: center; color: #fff; animation: pop 0.45s ease both; }

/* 三环流转能量核 */
.tech-logo { position: relative; width: 118px; height: 118px; margin: 0 auto 30px; }
.ring {
  position: absolute; border-radius: 50%;
  /* 用 mask 削出细环，conic 渐变形成流转弧光 */
  -webkit-mask: radial-gradient(farthest-side, transparent calc(100% - 3px), #000 calc(100% - 2px));
  mask: radial-gradient(farthest-side, transparent calc(100% - 3px), #000 calc(100% - 2px));
}
.r1 {
  inset: 0;
  background: conic-gradient(from 0deg, transparent 0deg, transparent 240deg, #4f9cff 310deg, #9ef3ff 345deg, transparent 360deg);
  animation: spin 1.6s linear infinite;
}
.r2 {
  inset: 11px;
  background: conic-gradient(from 180deg, transparent 0deg, transparent 220deg, #a06bff 300deg, #ff9ef0 340deg, transparent 360deg);
  animation: spin 2.4s linear infinite reverse;
}
.r3 {
  inset: 22px;
  background: conic-gradient(from 90deg, transparent 0deg, transparent 200deg, #22e6ff 290deg, #baffff 340deg, transparent 360deg);
  animation: spin 3.2s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.core {
  position: absolute; inset: 36px; border-radius: 50%;
  background: radial-gradient(circle at 32% 30%, rgba(158, 243, 255, 0.85), #4f7cff 58%, #9456e8);
  box-shadow: 0 0 28px rgba(79, 156, 255, 0.75), 0 0 80px rgba(79, 156, 255, 0.35), inset 0 0 14px rgba(255, 255, 255, 0.45);
  display: flex; align-items: center; justify-content: center;
  font-size: 24px; font-weight: 800; letter-spacing: 1px;
  animation: corepulse 1.8s ease-in-out infinite;
}
@keyframes corepulse {
  0%, 100% { box-shadow: 0 0 24px rgba(79, 156, 255, 0.65), 0 0 70px rgba(79, 156, 255, 0.3), inset 0 0 14px rgba(255, 255, 255, 0.45); }
  50% { box-shadow: 0 0 38px rgba(126, 240, 255, 0.9), 0 0 110px rgba(79, 156, 255, 0.45), inset 0 0 18px rgba(255, 255, 255, 0.65); }
}

.splash-title {
  font-size: 21px; font-weight: 700; letter-spacing: 6px;
  text-shadow: 0 0 18px rgba(126, 240, 255, 0.55);
}
.splash-name { font-size: 14px; opacity: 0.75; margin-top: 10px; letter-spacing: 2px; }
.splash-bar {
  width: 220px; height: 3px; margin: 30px auto 12px;
  background: rgba(255, 255, 255, 0.12); border-radius: 4px; overflow: hidden;
}
.splash-bar i {
  display: block; height: 100%; width: 0; border-radius: 4px;
  background: linear-gradient(90deg, #22e6ff, #4f9cff, #a06bff, #22e6ff);
  background-size: 200% 100%;
  animation: fill 1.55s linear forwards, shimmer 1.1s linear infinite;
  box-shadow: 0 0 10px rgba(79, 156, 255, 0.8);
}
@keyframes fill { to { width: 100%; } }
@keyframes shimmer { from { background-position: 0% 0; } to { background-position: -200% 0; } }
.splash-tip { font-size: 12px; opacity: 0.6; letter-spacing: 3px; }
@keyframes pop {
  from { opacity: 0; transform: translateY(14px) scale(0.97); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}

/* 窄屏：隐藏左侧，保留浅色底与漂浮装饰 */
@media (max-width: 900px) {
  .brand { display: none; }
  /* 纵向flex中 百分比max-width 计算有兼容坑，窄屏改为撑满+上限的稳妥写法 */
  .panel { align-items: stretch; padding: 16px; }
  .card { width: 100%; max-width: 400px; margin: 0 auto; box-sizing: border-box; }
  .panel-foot { display: none; }
  .card :deep(.el-form-item) { width: 100%; }
  .card :deep(.el-input) { width: 100%; }
  .card :deep(.el-input__wrapper) { min-height: 44px; box-sizing: border-box; }
  .card :deep(.el-input__inner) { font-size: 16px; }
  .card :deep(.el-input-number) { font-size: 16px; }
}
</style>
