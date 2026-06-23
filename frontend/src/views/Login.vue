<template>
  <div class="login-page">
    <section class="hero">
      <div class="hero-logo">ZK</div>
      <h1>振坤 AI 能效体检系统</h1>
      <p>建档、导数、分析、诊断、画像、报告、项目建议的一体化试点平台</p>
    </section>
    <section class="login-card">
      <h2>系统登录</h2>
      <p>静态演示账号可直接登录</p>
      <el-form @submit.prevent>
        <el-form-item>
          <el-input v-model="username" size="large" placeholder="用户名" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="password" size="large" type="password" placeholder="密码" show-password />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="remember">记住登录状态</el-checkbox>
        </el-form-item>
        <el-button type="primary" size="large" class="login-button" :loading="loading" @click="submit">登录系统</el-button>
      </el-form>
      <div class="demo-users">
        <span>管理员：admin / 123456</span>
        <span>工程师：engineer / 123456</span>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const username = ref('admin')
const password = ref('123456')
const remember = ref(true)
const loading = ref(false)
const router = useRouter()
const user = useUserStore()

const submit = async () => {
  loading.value = true
  await user.login(username.value, password.value)
  loading.value = false
  router.push('/dashboard')
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.15fr 0.85fr;
  background: #f5f8fc;
}

.hero {
  position: relative;
  overflow: hidden;
  padding: 78px 84px;
  color: #fff;
  background:
    linear-gradient(90deg, rgb(5 19 45 / 80%), rgb(5 25 58 / 46%)),
    url("../../前端图片/login.png") center / cover no-repeat;
}

.hero-logo {
  width: 46px;
  height: 46px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #0b64d8;
  font-weight: 800;
}

h1 {
  margin: 70px 0 16px;
  font-size: 42px;
  letter-spacing: 0;
}

.hero p {
  max-width: 560px;
  color: #bdd3f1;
  font-size: 16px;
  line-height: 1.8;
}

.login-card {
  align-self: center;
  width: min(420px, calc(100% - 60px));
  margin: 0 auto;
  padding: 38px;
  border: 1px solid var(--zk-border);
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 22px 60px rgb(8 45 99 / 10%);
}

.login-card h2 {
  margin: 0;
  font-size: 26px;
}

.login-card p {
  margin: 8px 0 28px;
  color: var(--zk-muted);
}

.login-button {
  width: 100%;
}

.demo-users {
  display: grid;
  gap: 8px;
  margin-top: 24px;
  color: var(--zk-muted);
  font-size: 12px;
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .hero {
    display: none;
  }
}
</style>
