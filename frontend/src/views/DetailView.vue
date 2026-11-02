<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { fetchBookDetail, voteBookTag, fetchBookInteractions,addBookInteraction} from '../api/book'
import BookCover from '../components/BookCover.vue'
import { session } from '../composables/useSession'


const route = useRoute()
const book = ref(null)
const loading = ref(true)
const error = ref('')

//　comment ralated paraments of read list comment
const comments = ref([])
const commentsLoading = ref(true)
const commentsError = ref('')

// add the comment paraments
const commentText = ref('')
const readingStatus = ref(1)   // defalut「readed」
const isRecommended = ref(1)   // defalut「recommended」
const submitting = ref(false)



async function loadBook(){
  try {
    book.value = await fetchBookDetail(route.params.id)
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadComments() {
  commentsLoading.value = true
  commentsError.value = ''
  try {
    const page = await fetchBookInteractions(route.params.id, { page: 1, size: 10 })
    comments.value = page.records || []
  } catch (err) {
    commentsError.value = err.message
  } finally {
    commentsLoading.value = false
  }
}

async function onVote(tag) {
  if (!session.token) {
    alert('请先登录再投票')
    return
  }
  try {
    await voteBookTag(book.value.id, tag.id)
    await loadBook()
  } catch (err) {
    alert(err.message)
  }
}

async function submitComment() {
  if (!session.token) {
    alert('请先登录再評価')
    return
  }
  const text = commentText.value.trim()
  if (!text || submitting.value) return
  submitting.value = true
  try {
    await addBookInteraction({
      bookId: book.value.id,
      readingStatus: readingStatus.value,
      isRecommended: isRecommended.value,
      oneSentenceComment: text,
    })
    commentText.value = ''
    await loadComments()
  } catch (err) {
    alert(err.message)
  }finally{
    submitting.value = false
  }
}


onMounted(() => {
  loadBook()
  loadComments()
})

</script>

<template>

  <main class="mx-auto flex min-h-[70vh] w-full max-w-6xl flex-col justify-center px-6 py-20">
    <p v-if="loading" class="text-xs tracking-[0.22em] text-muted">正在加载…</p>
    <p v-else-if="error" class="text-xs tracking-[0.22em] text-muted">{{ error }}</p>
    <template v-else-if="book">
      <div class="flex gap-8"> 
        <BookCover
        class="h-80 w-56 rounded-2xl"
        :title="book.title"
        :author="book.author"
        :cover-url="book.coverUrl"
      />
      <div>
          <h1 class="mt-3 font-serif text-4xl tracking-tight md:text-5xl">{{ book.title }}</h1>
          <p class="mt-3 text-sm text-muted">{{ book.author }}</p>
          <p class="mt-5 max-w-xl text-base leading-7">{{ book.description }}</p>
          <p class="mt-5 max-w-xl text-base leading-7">评分：{{ book.avgScore ?? '暂无' }}，浏览 {{ book.viewCount }} 次</p>
          <p class="mt-2 text-sm text-muted">
            {{ book.ratingCount ?? 0 }} 人评过 · 推荐 {{ book.recommendCount ?? 0 }}
          </p>
          <p class="mt-2 text-sm text-muted">
            {{ book.finishStatue === 1 ? '已完结' : '连载中' }}
          </p>
          <a
            v-if="book.sourceUrl"
            :href="book.sourceUrl"
            target="_blank"
            class="mt-2 inline-block text-sm text-cinnabar"
          >
            查看原址
          </a>
            <div class="mt-5 flex flex-wrap gap-2">
              <button v-for="tag in book.tagList" :key="tag.id" class="rounded-full bg-sand px-3 py-1 text-sm text-ink/80"
              @click="onVote(tag)"
              >{{ tag.name }}
              <span class="text-muted">{{ (tag.rate * 100).toFixed(1) }}%</span>
              </button>
            </div>
          </div>
        </div>
    </template>
    <section class="mt-12">
      <h2 class="font-serif text-2xl">读者点评</h2>
      <p v-if="commentsLoading">正在加载评论…</p>
      <p v-else-if="commentsError">{{ commentsError }}</p>
      <p v-else-if="!comments.length">还没有人点评，来写第一句吧。</p>
      <ul v-else class="mt-4 space-y-3">
        <li
          v-for="item in comments"
          :key="item.id"
          class="rounded-2xl bg-card p-4 ring-1 ring-ink/6"
        >
          <p class="text-sm text-muted">
            {{ item.userName }}
            · {{ item.readingStatus === 1 ? '已读' : '弃文' }}
            · {{ item.isRecommended === 1 ? '推荐' : '不推荐' }}
          </p>
          <p class="mt-2">{{ item.oneSentenceComment || '（没有写点评）' }}</p>
        </li>
      </ul>
      <form class="mt-4 space-y-3" @submit.prevent="submitComment">
        <textarea
          v-model="commentText"
          rows="3"
          maxlength="150"
          placeholder="一句话点评这本书…"
          class="w-full rounded-2xl border border-line bg-paper px-4 py-3 text-sm outline-none"
        />
        <div class="flex flex-wrap items-center gap-3 text-sm">
          <label>
            <input v-model.number="readingStatus" type="radio" :value="1" />
            已读
          </label>
          <label>
            <input v-model.number="readingStatus" type="radio" :value="0" />
            弃文
          </label>
          <label>
            <input v-model.number="isRecommended" type="radio" :value="1" />
            推荐
          </label>
          <label>
            <input v-model.number="isRecommended" type="radio" :value="0" />
            不推荐
          </label>
          <button
            type="submit"
            class="ml-auto h-10 rounded-full bg-ink px-5 text-sm text-paper disabled:opacity-60"
            :disabled="submitting"
          >
            {{ submitting ? '提交中…' : '发表' }}
          </button>
        </div>
    </form>
    </section>
    <RouterLink to="/" class="mt-8 inline-flex h-11 w-fit items-center rounded-full bg-ink px-5 text-sm text-paper">返回首页</RouterLink>
  </main>
</template>
