<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { LogOut, Menu, Sparkles, X } from '@lucide/vue'
import { login as loginApi, logout as logoutApi, signUp as signUpApi } from '../api/user'
import { session } from '../composables/useSession'
import { useAiChat } from '../composables/useAiChat'

const route = useRoute()
const { open: openAi } = useAiChat()
const links = [
  { label: '首页', to: '/' },
  { label: '找书', to: '/search' },
  { label: '个人中心', to: '/profile' },
]

const menuOpen = ref(false)
const accountOpen = ref(false)
const scrolled = ref(false)
const root = ref(null)
const nameInput = ref(null)
const userName = ref('')
const password = ref('')
const loginError = ref('')
const loggingIn = ref(false)
const mode = ref('login')   // 'login' 表示登录，'register' 表示注册

function onScroll() {
  scrolled.value = window.scrollY > 8
}

function onPointerDown(event) {
  if (!root.value?.contains(event.target)) {
    accountOpen.value = false
    menuOpen.value = false
  }
}

onMounted(() => {
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
  document.addEventListener('pointerdown', onPointerDown)
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  document.removeEventListener('pointerdown', onPointerDown)
})

async function toggleAccount() {
  accountOpen.value = !accountOpen.value
  menuOpen.value = false
  loginError.value = ''
  if (accountOpen.value && !session.user) {
    await nextTick()
    nameInput.value?.focus()
  }
}

async function submitRegister() {
  const name = userName.value.trim()
  const pwd = password.value
  if (!name || !pwd || loggingIn.value) return

  loggingIn.value = true
  loginError.value = ''
  try {
    const data = await signUpApi(name, pwd)
    session.setAuth(data.token, data.userInfo)
    userName.value = ''
    password.value = ''
    accountOpen.value = false
    alert('注册成功！你的登录名是：' + data.userInfo.userName + '，请记住它')
  } catch (err) {
    loginError.value = err.message || '注册失败！！！'
  } finally {
    loggingIn.value = false
  }
}

async function submitLogin() {
  const name = userName.value.trim()
  const pwd = password.value
  if (!name || !pwd || loggingIn.value) return

  loggingIn.value = true
  loginError.value = ''
  try {
    const data = await loginApi(name, pwd)
    session.setAuth(data.token, data.userInfo)
    userName.value = ''
    password.value = ''
    accountOpen.value = false
  } catch (err) {
    loginError.value = err.message || '用户名或密码不正确'
  } finally {
    loggingIn.value = false
  }
}

async function logout() {
  try {
    if (session.token) await logoutApi()
  } catch {
    /* 本地仍退出 */
  }
  session.clear()
  accountOpen.value = false
}

function openFinder() {
  menuOpen.value = false
  accountOpen.value = false
  openAi()
}

function isActive(path) {
  if (path === '/') return route.path === '/'
  return route.path === path
}
</script>

<template>
  <header
    ref="root"
    class="sticky top-0 z-40 border-b border-transparent bg-paper/80 backdrop-blur-xl transition"
    :class="scrolled ? 'border-line shadow-[0_10px_30px_-24px_rgb(28_25_21/0.45)]' : ''"
  >
    <div class="mx-auto flex h-16 w-full max-w-6xl items-center justify-between gap-4 px-6">
      <RouterLink to="/" class="flex shrink-0 items-center gap-2.5" @click="menuOpen = false">
        <span class="grid h-9 w-9 place-items-center rounded-xl bg-ink font-serif text-sm text-paper">墨</span>
        <span class="font-serif text-lg tracking-wide">墨间</span>
      </RouterLink>

      <nav class="hidden items-center gap-8 md:flex" aria-label="主导航">
        <RouterLink
          v-for="item in links"
          :key="item.to"
          :to="item.to"
          class="relative text-sm transition hover:text-ink"
          :class="isActive(item.to) ? 'text-ink' : 'text-muted'"
        >
          {{ item.label }}
          <span
            v-if="isActive(item.to)"
            class="absolute -bottom-2 left-1/2 h-px w-4 -translate-x-1/2 bg-ink"
          />
        </RouterLink>
      </nav>

      <div class="flex items-center gap-2">
        <button
          type="button"
          class="hidden h-9 items-center gap-1.5 rounded-full bg-sand px-3.5 text-sm text-ink sm:inline-flex"
          @click="openFinder"
        >
          <Sparkles class="h-3.5 w-3.5" :stroke-width="1.75" />
          AI 找书
        </button>

        <div class="relative">
          <button
            v-if="!session.user"
            type="button"
            class="h-9 rounded-full px-4 text-sm ring-1 ring-ink/15 transition hover:bg-ink hover:text-paper"
            :aria-expanded="accountOpen"
            @click="toggleAccount"
          >
            登录
          </button>
          <button
            v-else
            type="button"
            class="grid h-9 w-9 place-items-center rounded-full bg-ink text-sm text-paper"
            :aria-expanded="accountOpen"
            :aria-label="`${session.user.name}的账户`"
            @click="toggleAccount"
          >
            {{ session.user.initial }}
          </button>

          <div
            v-if="accountOpen"
            class="absolute right-0 z-10 mt-3 w-[min(20rem,calc(100vw-2rem))] rounded-3xl bg-card p-4 shadow-[0_18px_50px_-24px_rgb(28_25_21/0.45)] ring-1 ring-ink/8"
          >
            <form v-if="!session.user" class="space-y-3" @submit.prevent="mode === 'login' ? submitLogin() : submitRegister()">
              <div>
                <p class="font-serif text-lg">{{ mode === 'login' ? '登录墨间' : '注册墨间' }}</p>
                <p class="mt-1 text-xs leading-5 text-muted">{{ mode === 'login' ? '使用注册时的登录名和密码。' : '注册后会生成登录名，请记住它。' }}</p>
              </div>
              <input
                ref="nameInput"
                v-model="userName"
                type="text"
                required
                :placeholder="mode === 'login' ? '登录名' : '昵称'"
                autocomplete="username"
                class="h-11 w-full rounded-xl border border-line bg-paper px-3 text-sm outline-none focus:border-ink/25"
              />
              <input
                v-model="password"
                type="password"
                required
                placeholder="密码"
                autocomplete="current-password"
                class="h-11 w-full rounded-xl border border-line bg-paper px-3 text-sm outline-none focus:border-ink/25"
              />
              <p v-if="loginError" class="text-xs leading-5 text-cinnabar">{{ loginError }}</p>
              <button
                type="submit"
                class="h-11 w-full rounded-xl bg-ink text-sm text-paper hover:bg-ink/90 disabled:opacity-60"
                :disabled="loggingIn"
              >
                {{ mode === login ? '登录': '注册'}}
              </button>
              <button type="button" class="w-full text-xs text-muted" @click="mode = mode === 'login' ? 'register' : 'login'; loginError = ''">
                  {{ mode === 'login' ? '没有账号？去注册' : '已有账号？去登录' }}
              </button>
            </form>
            <div v-else class="space-y-1">
              <p class="px-2 py-1.5 font-serif text-base">{{ session.user.name }}</p>
              <button
                type="button"
                class="flex w-full items-center gap-2 rounded-xl px-2 py-2 text-left text-sm text-ink/80 hover:bg-paper"
                @click="logout"
              >
                <LogOut class="h-4 w-4" :stroke-width="1.75" />
                退出
              </button>
            </div>
          </div>
        </div>

        <button
          type="button"
          class="grid h-9 w-9 place-items-center rounded-full text-ink md:hidden"
          :aria-label="menuOpen ? '关闭菜单' : '打开菜单'"
          :aria-expanded="menuOpen"
          @click="menuOpen = !menuOpen; accountOpen = false"
        >
          <X v-if="menuOpen" class="h-5 w-5" :stroke-width="1.75" />
          <Menu v-else class="h-5 w-5" :stroke-width="1.75" />
        </button>
      </div>
    </div>

    <nav v-if="menuOpen" class="border-t border-line px-6 py-3 md:hidden" aria-label="移动端导航">
      <RouterLink
        v-for="item in links"
        :key="item.to"
        :to="item.to"
        class="block rounded-xl px-2 py-2.5 text-sm"
        :class="isActive(item.to) ? 'bg-sand text-ink' : 'text-muted'"
        @click="menuOpen = false"
      >
        {{ item.label }}
      </RouterLink>
      <button
        type="button"
        class="mt-1 flex w-full items-center gap-2 rounded-xl px-2 py-2.5 text-sm text-ink"
        @click="openFinder"
      >
        <Sparkles class="h-4 w-4" :stroke-width="1.75" />
        AI 找书
      </button>
    </nav>
  </header>
</template>
