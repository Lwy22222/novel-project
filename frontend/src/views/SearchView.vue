<script setup>
import { ref, computed, onMounted } from 'vue'
import { fetchTagList, searchBooksByTags } from '../api/book'
import BookCard from '../components/BookCard.vue'

const PAGE_SIZE = 12
const MATCH_MODES = [
  { value: 'ALL', label: '全部满足' },
  { value: 'ANY', label: '任一满足' },
]

const tags = ref([])
const tagKeyword = ref('')
const showGuide = ref(true)
const filteredTags = computed(() => {
  const keyword = tagKeyword.value.trim().toLowerCase()
  if (!keyword) return tags.value
  return tags.value.filter((tag) => tag.name.toLowerCase().includes(keyword))
})
const tagNameById = computed(() => new Map(tags.value.map((tag) => [tag.id, tag.name])))

const includeIds = ref([])
const excludeIds = ref([])
const matchMode = ref('ALL')
const hasCondition = computed(() => includeIds.value.length > 0 || excludeIds.value.length > 0)
const includeTags = computed(() => includeIds.value.map((id) => ({ id, name: tagNameById.value.get(id) })))
const excludeTags = computed(() => excludeIds.value.map((id) => ({ id, name: tagNameById.value.get(id) })))

const books = ref([])
const page = ref(1)
const total = ref(0)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))

const loading = ref(false)
const error = ref('')

function tagState(id) {
  if (includeIds.value.includes(id)) return 'include'
  if (excludeIds.value.includes(id)) return 'exclude'
  return 'none'
}

function tagClass(id) {
  const state = tagState(id)
  if (state === 'include') return 'bg-ink text-paper'
  if (state === 'exclude') return 'bg-cinnabar/10 text-cinnabar line-through ring-1 ring-cinnabar/40'
  return 'text-ink/70 ring-1 ring-line hover:bg-sand'
}

function tagTitle(id) {
  const state = tagState(id)
  if (state === 'include') return '已包含，再点一下改为排除'
  if (state === 'exclude') return '已排除，再点一下取消'
  return '点一下：只看带这个标签的书'
}

function toggleTag(tag) {
  const state = tagState(tag.id)
  if (state === 'none') {
    includeIds.value = [...includeIds.value, tag.id]
  } else if (state === 'include') {
    includeIds.value = includeIds.value.filter((id) => id !== tag.id)
    excludeIds.value = [...excludeIds.value, tag.id]
  } else {
    excludeIds.value = excludeIds.value.filter((id) => id !== tag.id)
  }
  search(1)
}

function setMatchMode(mode) {
  if (matchMode.value === mode) return
  matchMode.value = mode
  search(1)
}

function clearAll() {
  includeIds.value = []
  excludeIds.value = []
  search(1)
}

let requestSeq = 0

async function search(targetPage) {
  const seq = ++requestSeq
  if (!hasCondition.value) {
    books.value = []
    total.value = 0
    page.value = 1
    loading.value = false
    error.value = ''
    return
  }

  loading.value = true
  error.value = ''
  try {
    const result = await searchBooksByTags(
      {
        includeTagIds: includeIds.value,
        excludeTagIds: excludeIds.value,
        matchMode: matchMode.value,
      },
      targetPage,
      PAGE_SIZE,
    )
    if (seq !== requestSeq) return
    books.value = result.books
    total.value = result.total
    page.value = targetPage
  } catch (err) {
    if (seq !== requestSeq) return
    books.value = []
    total.value = 0
    error.value = err.message
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function goPage(target) {
  if (target < 1 || target > totalPages.value || target === page.value) return
  search(target)
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

onMounted(async () => {
  try {
    tags.value = await fetchTagList()
  } catch (err) {
    tags.value = []
    error.value = err.message
  }
})
</script>

<template>
  <main class="mx-auto w-full max-w-6xl px-6 py-16">
    <p class="text-xs tracking-[0.22em] text-muted">找书</p>
    <h1 class="mt-3 font-serif text-4xl tracking-tight">按标签找</h1>
    <p class="mt-4 text-sm text-muted">
      可以同时选多个标签，想看的点一下，不想看的点两下。
      <button type="button" class="ml-2 text-ink/70 underline underline-offset-4 hover:text-ink" @click="showGuide = !showGuide">
        {{ showGuide ? '收起说明' : '怎么用？' }}
      </button>
    </p>

    <section v-if="showGuide" class="mt-6 rounded-[24px] bg-sand/60 p-5 text-sm leading-7 text-ink/80">
      <p class="font-medium text-ink">标签的三种状态</p>
      <ul class="mt-3 space-y-3">
        <li class="flex flex-wrap items-center gap-3">
          <span class="rounded-full px-3 py-1 text-xs text-ink/70 ring-1 ring-line">未选</span>
          <span>默认状态，不参与筛选。</span>
        </li>
        <li class="flex flex-wrap items-center gap-3">
          <span class="rounded-full bg-ink px-3 py-1 text-xs text-paper">包含</span>
          <span><b>点一下</b>：只看带这个标签的书。比如点「玄幻」，结果里每本书都有「玄幻」标签。</span>
        </li>
        <li class="flex flex-wrap items-center gap-3">
          <span class="rounded-full bg-cinnabar/10 px-3 py-1 text-xs text-cinnabar line-through ring-1 ring-cinnabar/40">排除</span>
          <span><b>再点一下</b>（共两下）：带这个标签的书一律不要。比如排除「虐文」，结果里不会出现任何「虐文」。</span>
        </li>
        <li class="flex flex-wrap items-center gap-3">
          <span class="rounded-full px-3 py-1 text-xs text-ink/70 ring-1 ring-line">未选</span>
          <span><b>点第三下</b>：取消，回到未选状态。</span>
        </li>
      </ul>
      <p class="mt-4 font-medium text-ink">同时包含多个标签时</p>
      <p class="mt-1">
        <b>全部满足</b>：书必须同时带有所有选中的标签，选得越多结果越少。
        <b>任一满足</b>：只要带有其中一个标签就算，选得越多结果越多。
        排除的标签在两种模式下都生效。
      </p>
      <p class="mt-4 text-xs text-muted">例：包含「玄幻」「穿越」+ 全部满足 + 排除「虐文」 = 既是玄幻又是穿越、并且不虐的书。</p>
    </section>

    <div class="mt-8 rounded-[24px] bg-card p-5 ring-1 ring-ink/6">
      <div v-if="hasCondition" class="mb-4 space-y-3 border-b border-line pb-4 text-xs">
        <div v-if="includeTags.length" class="flex flex-wrap items-center gap-2">
          <span class="text-ink/80">包含：</span>
          <button
            v-for="tag in includeTags"
            :key="tag.id"
            type="button"
            class="rounded-full px-3 py-1 transition"
            :class="tagClass(tag.id)"
            :title="tagTitle(tag.id)"
            @click="toggleTag(tag)"
          >
            {{ tag.name }}
          </button>
        </div>
        <div v-if="excludeTags.length" class="flex flex-wrap items-center gap-2">
          <span class="text-ink/80">排除：</span>
          <button
            v-for="tag in excludeTags"
            :key="tag.id"
            type="button"
            class="rounded-full px-3 py-1 transition"
            :class="tagClass(tag.id)"
            :title="tagTitle(tag.id)"
            @click="toggleTag(tag)"
          >
            {{ tag.name }}
          </button>
        </div>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div v-if="includeIds.length > 1" class="inline-flex rounded-full p-0.5 ring-1 ring-line">
            <button
              v-for="mode in MATCH_MODES"
              :key="mode.value"
              type="button"
              class="rounded-full px-3 py-1 transition"
              :class="matchMode === mode.value ? 'bg-ink text-paper' : 'text-ink/70'"
              @click="setMatchMode(mode.value)"
            >
              {{ mode.label }}
            </button>
          </div>
          <button type="button" class="ml-auto text-muted hover:text-ink" @click="clearAll">清空条件</button>
        </div>
      </div>

      <div class="relative">
        <input
          v-model="tagKeyword"
          type="search"
          placeholder="搜索标签，比如：玄幻、穿越、甜宠"
          class="w-full rounded-full bg-paper px-4 py-2 pr-10 text-sm ring-1 ring-line outline-none placeholder:text-muted focus:ring-ink/40"
        />
        <button
          v-if="tagKeyword"
          type="button"
          class="absolute right-3 top-1/2 -translate-y-1/2 text-muted hover:text-ink"
          aria-label="清空搜索"
          @click="tagKeyword = ''"
        >
          ×
        </button>
      </div>
      <p class="mt-3 text-xs text-muted">
        {{ tagKeyword.trim() ? `找到 ${filteredTags.length} 个标签` : `共 ${tags.length} 个标签` }}
      </p>

      <div v-if="filteredTags.length" class="mt-3 flex max-h-56 flex-wrap gap-2 overflow-y-auto">
        <button
          v-for="tag in filteredTags"
          :key="tag.id"
          type="button"
          class="rounded-full px-3 py-1 text-xs transition"
          :class="tagClass(tag.id)"
          :title="tagTitle(tag.id)"
          @click="toggleTag(tag)"
        >
          {{ tag.name }}
        </button>
      </div>
      <p v-else-if="tagKeyword.trim()" class="mt-3 text-xs text-muted">
        没有找到包含「{{ tagKeyword.trim() }}」的标签，换个关键词试试。
      </p>
    </div>

    <p v-if="loading" class="mt-8 text-sm text-muted">加载中…</p>
    <p v-else-if="error" class="mt-8 text-sm text-cinnabar">{{ error }}</p>
    <template v-else-if="books.length">
      <p class="mt-8 text-xs text-muted">共 {{ total }} 本</p>
      <div class="mt-4 grid grid-cols-2 gap-5 sm:grid-cols-3 lg:grid-cols-4">
        <BookCard v-for="book in books" :key="book.id" :book="book" />
      </div>
      <div v-if="totalPages > 1" class="mt-10 flex items-center justify-center gap-4 text-sm">
        <button
          type="button"
          class="rounded-full px-4 py-1.5 ring-1 ring-line disabled:opacity-40"
          :disabled="page <= 1"
          @click="goPage(page - 1)"
        >
          上一页
        </button>
        <span class="text-muted">{{ page }} / {{ totalPages }}</span>
        <button
          type="button"
          class="rounded-full px-4 py-1.5 ring-1 ring-line disabled:opacity-40"
          :disabled="page >= totalPages"
          @click="goPage(page + 1)"
        >
          下一页
        </button>
      </div>
    </template>
    <p v-else-if="hasCondition" class="mt-8 text-sm text-muted">没有符合条件的书，试试减少包含的标签，或改成「任一满足」。</p>
    <p v-else class="mt-8 text-sm text-muted">先点几个标签试试。</p>
  </main>
</template>
