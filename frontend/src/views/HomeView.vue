<script setup>
import { onMounted, ref } from 'vue'
import { ChevronRight } from '@lucide/vue'
import HeroBanner from '../components/HeroBanner.vue'
import BookCard from '../components/BookCard.vue'
import CategorySection from '../components/CategorySection.vue'
import { fetchHomeData } from '../api/book'

const hotBooks = ref([])
const categories = ref([])
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchHomeData()
    hotBooks.value = data.hotBooks
    categories.value = data.categories
  } catch (err) {
    error.value = err?.message || '首页数据加载失败，请确认后端已启动在 8080。'
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main>
    <HeroBanner />

    <section class="mx-auto w-full max-w-6xl px-6 py-14 md:py-16">
      <div class="mb-8 flex items-end justify-between gap-4">
        <div>
          <p class="text-xs tracking-[0.22em] text-muted">本周大家在读</p>
          <h2 class="mt-2 font-serif text-3xl tracking-tight md:text-4xl">热门推荐</h2>
        </div>
        <RouterLink
          :to="{ name: 'search' }"
          class="inline-flex items-center gap-0.5 text-sm text-muted transition hover:text-ink"
        >
          查看全部
          <ChevronRight class="h-4 w-4" :stroke-width="1.75" />
        </RouterLink>
      </div>

      <p v-if="loading" class="rounded-[24px] bg-card px-5 py-8 text-sm text-muted ring-1 ring-ink/6">
        正在从书架取书…
      </p>
      <p
        v-else-if="error"
        class="rounded-[24px] bg-card px-5 py-8 text-sm text-cinnabar ring-1 ring-cinnabar/20"
      >
        {{ error }}
      </p>
      <p
        v-else-if="!hotBooks.length"
        class="rounded-[24px] bg-card px-5 py-8 text-sm text-muted ring-1 ring-ink/6"
      >
        书架还是空的。先在后端上传几本书，再回来看。
      </p>
      <div v-else class="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        <BookCard v-for="book in hotBooks" :key="book.id" :book="book" />
      </div>
    </section>

    <CategorySection v-if="!loading && !error && categories.length" :categories="categories" />

    <footer class="border-t border-line">
      <div class="mx-auto flex w-full max-w-6xl items-center justify-between px-6 py-8 text-xs text-muted">
        <span class="font-serif text-sm text-ink">墨间</span>
        <span>把挑书的时间，留给阅读</span>
      </div>
    </footer>
  </main>
</template>
