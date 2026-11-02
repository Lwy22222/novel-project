<script setup>
import { Star } from '@lucide/vue'
import BookCover from './BookCover.vue'

defineProps({
  book: { type: Object, required: true },
})
</script>

<template>
  <RouterLink
    :to="{ name: 'detail', params: { id: book.id } }"
    class="flex h-full flex-col rounded-[28px] bg-card p-3 ring-1 ring-ink/6 shadow-[0_1px_2px_rgb(28_25_21/0.04),0_18px_40px_-28px_rgb(28_25_21/0.45)] transition duration-300 hover:-translate-y-1 hover:shadow-[0_1px_2px_rgb(28_25_21/0.05),0_24px_48px_-24px_rgb(28_25_21/0.38)]"
  >
    <BookCover
      class="aspect-[3/4] rounded-[22px]"
      size="lg"
      :title="book.title"
      :author="book.author"
      :category="book.category"
      :cover-url="book.coverUrl"
      :from="book.cover.from"
      :to="book.cover.to"
    />

    <div class="flex flex-1 flex-col px-2 pt-4 pb-2">
      <h3 class="font-serif text-xl leading-snug tracking-tight">{{ book.title }}</h3>
      <p class="mt-1 text-sm text-muted">{{ book.author }}</p>

      <div v-if="book.category || book.tags?.length" class="mt-3 flex flex-wrap gap-1.5">
        <span
          v-if="book.category && book.category !== '未分类'"
          class="rounded-full bg-sand px-2.5 py-0.5 text-[11px] text-ink/80"
        >
          {{ book.category }}
        </span>
        <span
          v-for="tag in book.tags.filter((item) => item !== book.category).slice(0, 3)"
          :key="tag"
          class="rounded-full px-2.5 py-0.5 text-[11px] text-muted ring-1 ring-line"
        >
          {{ tag }}
        </span>
      </div>

      <p class="mt-3 line-clamp-2 text-sm leading-6 text-ink/75">{{ book.blurb }}</p>

      <p class="mt-auto flex items-center gap-1 pt-4 text-sm text-cinnabar">
        <Star class="h-3.5 w-3.5 fill-current" :stroke-width="1.5" />
        <template v-if="book.rating != null">
          <span class="font-medium tabular-nums">{{ Number(book.rating).toFixed(1) }}</span>
          <span class="text-xs text-cinnabar/70">分</span>
        </template>
        <span v-else class="text-xs text-cinnabar/70">暂无评分</span>
      </p>
    </div>
  </RouterLink>


</template>
