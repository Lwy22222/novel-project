<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Sparkles } from '@lucide/vue'
import { searchHints } from '../api/mock/books'
import { useAiChat } from '../composables/useAiChat'

const router = useRouter()
const { open } = useAiChat()
const keyword = ref('')

function onSearch() {
  const q = keyword.value.trim()
  router.push({ name: 'search', query: q ? { q } : {} })
}
</script>

<template>
  <section class="relative overflow-hidden">
    <div class="pointer-events-none absolute -right-16 top-0 h-[28rem] w-[28rem] rounded-full bg-[#e7d3c4]/80 blur-3xl" />
    <div class="pointer-events-none absolute -left-24 bottom-0 h-72 w-72 rounded-full bg-[#d5dee8]/70 blur-3xl" />

    <div class="relative mx-auto w-full max-w-6xl px-6 pt-16 pb-6 md:pt-24">
      <p class="text-sm text-muted">今晚的书架已经亮着</p>
      <h1 class="mt-4 max-w-3xl font-serif text-[2.7rem] leading-[1.18] tracking-tight md:text-6xl">
        下一本好书，<br />不必找太久。
      </h1>
      <p class="mt-5 max-w-xl text-base leading-7 text-muted">
        不知道从哪本开始，就把一句心情交给 AI。也可以直接搜书名、作者。
      </p>

      <form class="mt-8 flex max-w-3xl flex-col gap-3 sm:flex-row" @submit.prevent="onSearch">
        <label class="relative min-w-0 flex-1">
          <span class="sr-only">搜索书籍</span>
          <Search
            class="pointer-events-none absolute top-1/2 left-4 h-4 w-4 -translate-y-1/2 text-muted"
            :stroke-width="1.75"
          />
          <input
            v-model="keyword"
            type="search"
            placeholder="搜索书名、作者，或一句想读的心情"
            class="h-14 w-full rounded-2xl border border-line bg-card pr-4 pl-11 text-sm shadow-[0_1px_2px_rgb(28_25_21/0.04),0_12px_32px_-20px_rgb(28_25_21/0.35)] outline-none placeholder:text-muted/80 focus:border-ink/25"
          />
        </label>
        <button
          type="button"
          class="inline-flex h-14 shrink-0 items-center justify-center gap-2 rounded-2xl bg-ink px-6 text-sm text-paper transition hover:bg-ink/90"
          @click="open(keyword)"
        >
          <Sparkles class="h-4 w-4" :stroke-width="1.75" />
          AI 找书
        </button>
      </form>

      <div class="mt-4 flex flex-wrap items-center gap-2">
        <span class="text-xs text-muted">可以试试</span>
        <button
          v-for="hint in searchHints"
          :key="hint"
          type="button"
          class="rounded-full bg-card/80 px-3 py-1 text-xs text-muted ring-1 ring-line transition hover:text-ink"
          @click="keyword = hint"
        >
          {{ hint }}
        </button>
      </div>
    </div>
  </section>
</template>
