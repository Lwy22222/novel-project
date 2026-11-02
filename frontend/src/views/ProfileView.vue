<script setup>
import { session } from '../composables/useSession'
</script>

<template>
  <main class="mx-auto flex min-h-[70vh] w-full max-w-6xl flex-col justify-center px-6 py-20">
    <p class="text-xs tracking-[0.22em] text-muted">个人中心</p>
    <h1 class="mt-3 font-serif text-4xl tracking-tight md:text-5xl">
      {{ session.user ? session.user.name : '还没有登录' }}
    </h1>
    <p class="mt-5 max-w-md text-base leading-7 text-muted">
      书架、阅读记录和偏好会放在这一页。现在可以先从右上角登录，预览头像。
    </p>
    <RouterLink to="/" class="mt-8 inline-flex h-11 w-fit items-center rounded-full bg-ink px-5 text-sm text-paper">
      返回首页
    </RouterLink>
  </main>
</template>
