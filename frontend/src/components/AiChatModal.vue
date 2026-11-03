<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Sparkles, X } from '@lucide/vue'
import BookCover from './BookCover.vue'
import { searchBooksByAi } from '../api/book'
import { useAiChat } from '../composables/useAiChat'

const { visible, draft, close } = useAiChat()
const inputRef = ref(null)
const asked = ref('')
const prompts = ['悬疑', '轻松', '科幻', '三体']

const results = ref([])
const loading = ref(false)
const error = ref('')

async function ask(text = draft.value) {
  const query = text.trim()
  if (!query) return

  draft.value = query
  asked.value = query
  loading.value = true
  error.value = ''
  results.value = []

  try {
    results.value = await searchBooksByAi(query)
  } catch (err) {
    error.value = err.message || '找书失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

watch(visible, async (open) => {
  if (!open) return
  asked.value = ''
  results.value = []
  error.value = ''
  await nextTick()
  inputRef.value?.focus()
})



function onKeydown(event) {
  if (event.key === 'Escape' && visible.value) close()
}

onMounted(() => document.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => document.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Teleport to="body">
    <div
      v-if="visible"
      class="fixed inset-0 z-50 flex items-end justify-center bg-ink/35 p-4 sm:items-center"
      @click.self="close"
    >
      <section
        class="w-full max-w-lg rounded-[28px] bg-card p-6 shadow-[0_24px_80px_-24px_rgb(28_25_21/0.55)] ring-1 ring-ink/8"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ai-chat-title"
      >
        <div class="flex items-start justify-between gap-4">
          <div>
            <p class="inline-flex items-center gap-1.5 text-xs tracking-[0.18em] text-muted">
              <Sparkles class="h-3.5 w-3.5" :stroke-width="1.75" />
              AI 找书
            </p>
            <h2 id="ai-chat-title" class="mt-2 font-serif text-2xl tracking-tight">
              告诉我你想读什么
            </h2>
          </div>
          <button
            type="button"
            class="grid h-9 w-9 place-items-center rounded-full text-muted hover:bg-paper hover:text-ink"
            aria-label="关闭"
            @click="close"
          >
            <X class="h-4 w-4" :stroke-width="1.75" />
          </button>
        </div>

        <form class="mt-5" @submit.prevent="ask()">
          <textarea
            ref="inputRef"
            v-model="draft"
            rows="3"
            placeholder="例如：想读一点烧脑的悬疑，不要太压抑"
            class="w-full resize-none rounded-2xl border border-line bg-paper px-4 py-3 text-sm leading-6 outline-none placeholder:text-muted/80 focus:border-ink/25"
          />
          <div class="mt-3 flex flex-wrap items-center gap-2">
            <button
              v-for="prompt in prompts"
              :key="prompt"
              type="button"
              class="rounded-full bg-paper px-3 py-1 text-xs text-muted ring-1 ring-line hover:text-ink"
              @click="ask(prompt)"
            >
              {{ prompt }}
            </button>
            <button
              type="submit"
              class="ml-auto h-10 rounded-full bg-ink px-5 text-sm text-paper hover:bg-ink/90"
            >
              帮我找
            </button>
          </div>
        </form>

        <ul v-if="results.length" class="mt-5 space-y-2">
        <li v-for="book in results" :key="book.id">
          <RouterLink
            :to="{ name: 'detail', params: { id: book.id } }"
            class="flex gap-3 rounded-2xl bg-paper p-3 transition hover:bg-sand/60"
            @click="close"
          >
            <BookCover
              class="h-16 w-12 shrink-0 rounded-lg"
              size="sm"
              :title="book.title"
              :cover-url="book.coverUrl || ''"
              :from="book.cover.from"
              :to="book.cover.to"
            />
            <div class="min-w-0">
              <p class="truncate font-serif">{{ book.title }}</p>
              <p class="text-xs text-muted">{{ book.author }} · {{ book.category }}</p>
              <p class="mt-1 line-clamp-2 text-sm leading-5 text-ink/70">{{ book.blurb }}</p>
            </div>
          </RouterLink>
        </li>
        </ul>
        <p v-else-if="asked" class="mt-5 text-sm text-muted">这句还没对上书架上的书，换个说法试试。</p>
      </section>
    </div>
  </Teleport>
</template>
