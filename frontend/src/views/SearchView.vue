<script setup>
import { ref,onMounted,computed } from 'vue'
import { fetchBooksByTag,fetchTagList } from '../api/book'
import  BookCard  from '../components/BookCard.vue'


const showAll = ref(false)
const visibleTags = computed(() => (showAll.value ? tags.value : tags.value.slice(0, 12)))


const tags = ref([])

const selectedId = ref(null)
const books = ref([])
const loading = ref(false)
const error = ref('')

async function pickTag(tag) {
  selectedId.value = tag.id
  loading.value = true
  error.value = ''
  try {
    books.value = await fetchBooksByTag(tag.id)
  } catch (err) {
    books.value = []
    error.value = err.message
  } finally {
    loading.value = false
  }
}
onMounted(async () => { 
  loading.value = true
  error.value = ''
  try{
    tags.value = await fetchTagList()
  } catch(err){
    tags.value = []
    error.value = err.message
  }finally{
    loading.value = false
  }
 })

</script>

<template>
  <main class="mx-auto w-full max-w-6xl px-6 py-16">
    <p class="text-xs tracking-[0.22em] text-muted">找书</p>
    <h1 class="mt-3 font-serif text-4xl tracking-tight">按标签找</h1>
    <p class="mt-4 text-sm text-muted">先点一个标签。</p>

    <!-- <div class="mt-8 flex flex-wrap gap-2">
      <button
        v-for="tag in tags"
        :key="tag.id"
        type="button"
        class="rounded-full px-4 py-1.5 text-sm"
        :class="selectedId === tag.id ? 'bg-ink text-paper' : 'bg-sand text-ink/80'"
        @click="pickTag(tag)"
      >
        {{ tag.name }}
      </button>
    </div> -->

    <div class="mt-8 rounded-[24px] bg-card p-5 ring-1 ring-ink/6">
  <div class="flex flex-wrap gap-2">
    <button
      v-for="tag in visibleTags"
      :key="tag.id"
      type="button"
      class="rounded-full px-3 py-1 text-xs transition"
      :class="selectedId === tag.id ? 'bg-ink text-paper' : 'text-ink/70 ring-1 ring-line hover:bg-sand'"
      @click="pickTag(tag)"
    >
      {{ tag.name }}
    </button>
  </div>
  <button
    v-if="tags.length > 12"
    type="button"
    class="mt-4 text-xs text-muted hover:text-ink"
    @click="showAll = !showAll"
  >
    {{ showAll ? '收起' : `展开全部 ${tags.length} 个标签` }}
  </button>
</div>

    <p v-if="loading" class="mt-8 text-sm text-muted">加载中…</p>
    <p v-else-if="error" class="mt-8 text-sm text-cinnabar">{{ error }}</p>
    <div v-else-if="books.length" class="mt-10 grid grid-cols-2 gap-5 sm:grid-cols-3 lg:grid-cols-4">
      <BookCard v-for="book in books" :key="book.id" :book="book" />
    </div>
    <p v-else-if="selectedId" class="mt-8 text-sm text-muted">这个标签下还没有书。</p>
  </main>
</template>