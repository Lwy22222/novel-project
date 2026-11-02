<script setup>
import BookCover from './BookCover.vue'

defineProps({
  categories: { type: Array, required: true },
})
</script>

<template>
  <section class="mx-auto w-full max-w-6xl px-6 pt-2 pb-20">
    <div class="mb-8">
      <p class="text-xs tracking-[0.22em] text-muted">顺着口味往下翻</p>
      <h2 class="mt-2 font-serif text-3xl tracking-tight md:text-4xl">分类浏览</h2>
    </div>

    <div class="space-y-5">
      <article
        v-for="category in categories"
        :key="category.id"
        class="rounded-[28px] bg-card p-6 ring-1 ring-ink/6 shadow-[0_1px_2px_rgb(28_25_21/0.03)] md:p-8"
      >
        <div class="mb-5 flex items-end justify-between gap-6">
          <div>
            <h3 class="font-serif text-3xl tracking-tight">{{ category.name }}</h3>
            <p class="mt-2 text-sm leading-6 text-muted">{{ category.description }}</p>
          </div>
          <p class="shrink-0 pb-1 text-xs text-muted">{{ category.books.length }} 本代表作</p>
        </div>

        <ul class="grid gap-3 sm:grid-cols-2">
          <li
            v-for="book in category.books"
            :key="book.id"
            class="flex gap-3.5 rounded-2xl bg-paper/70 p-3 ring-1 ring-line/80"
          >
            <BookCover
              class="h-20 w-14 shrink-0 rounded-lg"
              size="sm"
              :title="book.title"
              :cover-url="book.coverUrl"
              :from="book.cover.from"
              :to="book.cover.to"
            />
            <div class="min-w-0 py-0.5">
              <p class="truncate font-serif text-base leading-snug">{{ book.title }}</p>
              <p class="mt-0.5 text-xs text-muted">{{ book.author }}</p>
              <p class="mt-1.5 line-clamp-2 text-sm leading-5 text-ink/70">{{ book.blurb }}</p>
            </div>
          </li>
        </ul>
      </article>
    </div>
  </section>
</template>
