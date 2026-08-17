<template>
  <div class="login-page">
    <section class="hero">
      <div class="hero-logo">能效</div>
      <h1>振坤AI能效体检与智能诊断咨询系统</h1>
      <p>建档、导数、分析、诊断、画像、报告、项目建议的一体化业务平台</p>
    </section>
    <section class="login-card">
      <h2>{{ activeTab === 'login' ? '系统登录' : '账号注册' }}</h2>
      <p>{{ activeTab === 'login' ? '请输入账号和密码登录系统' : '填写基础信息后即可进入系统' }}</p>
      <el-tabs v-model="activeTab" stretch>
        <el-tab-pane label="登录" name="login">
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
            <el-form-item class="agreement-item">
              <div class="agreement-line">
                <el-checkbox v-model="loginAgreement">我已阅读并同意</el-checkbox>
                <el-link type="primary" :href="legalDocumentUrl" target="_blank">《用户服务协议》</el-link>
                <span>和</span>
                <el-link type="primary" :href="legalDocumentUrl" target="_blank">《隐私政策》</el-link>
              </div>
            </el-form-item>
            <el-button type="primary" size="large" class="login-button" :loading="loading" @click="submit">登录系统</el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form @submit.prevent>
            <el-form-item>
              <el-input v-model="registerForm.realName" size="large" placeholder="姓名" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="registerForm.username" size="large" placeholder="用户名" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="registerForm.password" size="large" type="password" placeholder="密码" show-password />
            </el-form-item>
            <el-form-item>
              <el-input v-model="registerForm.confirmPassword" size="large" type="password" placeholder="确认密码" show-password />
            </el-form-item>
            <el-form-item>
              <el-select v-model="registerForm.role" size="large" placeholder="角色">
                <el-option label="系统管理员" value="系统管理员" />
                <el-option label="项目经理" value="项目经理" />
                <el-option label="能效工程师" value="能效工程师" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-input v-model="registerForm.phone" size="large" placeholder="手机号" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="registerForm.email" size="large" placeholder="邮箱" />
            </el-form-item>
            <el-form-item class="agreement-item">
              <div class="agreement-line">
                <el-checkbox v-model="registerAgreement">我已阅读并同意</el-checkbox>
                <el-link type="primary" :href="legalDocumentUrl" target="_blank">《用户服务协议》</el-link>
                <span>和</span>
                <el-link type="primary" :href="legalDocumentUrl" target="_blank">《隐私政策》</el-link>
              </div>
            </el-form-item>
            <el-button type="primary" size="large" class="login-button" :loading="registering" @click="submitRegister">注册并进入系统</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const activeTab = ref('login')
const username = ref('')
const password = ref('')
const remember = ref(true)
const loginAgreement = ref(false)
const registerAgreement = ref(false)
const loading = ref(false)
const registering = ref(false)
const legalDocumentUrl = encodeURI('/documents/振坤AI能效体检与智能诊断咨询系统用户协议及隐私政策.docx')
const registerForm = ref({
  realName: '',
  username: '',
  password: '',
  confirmPassword: '',
  role: '能效工程师',
  phone: '',
  email: ''
})
const router = useRouter()
const user = useUserStore()

const submit = async () => {
  if (!loginAgreement.value) {
    ElMessage.warning('请先阅读并同意《用户服务协议》和《隐私政策》')
    return
  }
  try {
    loading.value = true
    await user.login(username.value, password.value)
    router.push('/dashboard')
  } catch {
    ElMessage.error('账号或密码错误')
  } finally {
    loading.value = false
  }
}

const submitRegister = async () => {
  if (!registerAgreement.value) {
    ElMessage.warning('请先阅读并同意《用户服务协议》和《隐私政策》')
    return
  }
  if (!registerForm.value.username.trim()) {
    ElMessage.warning('请填写用户名')
    return
  }
  if (!registerForm.value.password) {
    ElMessage.warning('请填写密码')
    return
  }
  if (registerForm.value.password !== registerForm.value.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  try {
    registering.value = true
    await user.register(registerForm.value)
    ElMessage.success('注册成功')
    router.push('/dashboard')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '注册失败')
  } finally {
    registering.value = false
  }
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

.login-card :deep(.el-tabs__header) {
  margin-bottom: 22px;
}

.login-card :deep(.el-select) {
  width: 100%;
}

.login-button {
  width: 100%;
}

.agreement-item {
  margin-bottom: 18px;
}

.agreement-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  column-gap: 2px;
  color: var(--zk-muted);
  line-height: 22px;
}

.agreement-line :deep(.el-checkbox) {
  margin-right: 2px;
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
