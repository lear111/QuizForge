<script setup lang="ts">
import { computed, ref, watch } from 'vue'

const props = defineProps<{
  mode: 'register' | 'login'
  username: string
  busy: boolean
  errors: Record<string, string>
  message: string
  notice: string
}>()
const emit = defineEmits<{
  'update:username': [value: string]
  submit: [password: string, confirmPassword: string]
}>()
const username = computed({
  get: () => props.username,
  set: (value) => emit('update:username', value),
})
const password = ref('')
const confirmPassword = ref('')
const showPassword = ref(false)

watch(
  () => props.mode,
  () => {
    password.value = ''
    confirmPassword.value = ''
    showPassword.value = false
  },
)

function submit() {
  emit('submit', password.value, confirmPassword.value)
}
</script>

<template>
  <section class="auth-panel" aria-labelledby="auth-title">
    <h1 id="auth-title">
      {{ mode === 'register' ? '创建账号' : '登录 QuizForge' }}
    </h1>
    <p v-if="notice" class="message notice" role="status">{{ notice }}</p>
    <p v-if="message" class="message error" role="alert">{{ message }}</p>

    <form novalidate @submit.prevent="submit">
      <div class="field">
        <label for="username">用户名</label>
        <input
          id="username"
          v-model="username"
          name="username"
          autocomplete="username"
          autocapitalize="none"
          :spellcheck="false"
          :disabled="busy"
          :aria-invalid="Boolean(errors.username)"
          :aria-describedby="errors.username ? 'username-error' : undefined"
          required
        />
        <p v-if="errors.username" id="username-error" class="field-error">
          {{ errors.username }}
        </p>
      </div>

      <div class="field">
        <label for="password">密码</label>
        <div class="password-line">
          <input
            id="password"
            v-model="password"
            name="password"
            :type="showPassword ? 'text' : 'password'"
            :autocomplete="
              mode === 'register' ? 'new-password' : 'current-password'
            "
            :disabled="busy"
            :aria-invalid="Boolean(errors.password)"
            :aria-describedby="errors.password ? 'password-error' : undefined"
            required
          />
          <button
            type="button"
            class="secondary"
            :disabled="busy"
            @click="showPassword = !showPassword"
          >
            {{ showPassword ? '隐藏密码' : '显示密码' }}
          </button>
        </div>
        <p v-if="errors.password" id="password-error" class="field-error">
          {{ errors.password }}
        </p>
      </div>

      <div v-if="mode === 'register'" class="field">
        <label for="confirm-password">确认密码</label>
        <input
          id="confirm-password"
          v-model="confirmPassword"
          name="confirmPassword"
          :type="showPassword ? 'text' : 'password'"
          autocomplete="new-password"
          :disabled="busy"
          :aria-invalid="Boolean(errors.confirmPassword)"
          :aria-describedby="
            errors.confirmPassword ? 'confirm-password-error' : undefined
          "
          required
        />
        <p
          v-if="errors.confirmPassword"
          id="confirm-password-error"
          class="field-error"
        >
          {{ errors.confirmPassword }}
        </p>
      </div>

      <button type="submit" class="primary" :disabled="busy">
        {{ busy ? '处理中…' : mode === 'register' ? '注册' : '登录' }}
      </button>
    </form>
    <p class="switch">
      <RouterLink :to="mode === 'register' ? '/login' : '/register'">
        {{ mode === 'register' ? '已有账号？去登录' : '没有账号？去注册' }}
      </RouterLink>
    </p>
  </section>
</template>
