import http from './http'
import { books } from './mock/books'
import { buildCategoriesFromBooks, normalizeBookListItem, pageRecords } from './mappers/book'

export function fetchBookList(params) {
  return http.get('/books', { params })
}


export function fetchTagList(name = '') {
  return http.get('/tags', { params: { name } })
}

export async function searchBooksByAi(query) {
  const list = await http.get('/ai/knowledge-books', {
    params: { q: query },
  })
  const rows = Array.isArray(list) ? list : []
  return rows.map(normalizeBookListItem)
}


export function fetchBookDetail(id) {
  return http.get(`/books/${id}`)
}

export function voteBookTag(bookId, tagId) {
  return http.post(`/books/${bookId}/tags/${tagId}`)
}

export function fetchBookInteractions(bookId, params) {
  return http.get(`/books/${bookId}/interactions`, { params })
}

export function addBookInteraction(data){
  return http.post('/books/interactions',data)
}

export async function fetchBooksByTag(tagId, page = 1, size = 10) {
  const data = await http.get(`/tags/${tagId}/books`, {
    params: { current: page, size },
  })
  return pageRecords(data).map(normalizeBookListItem)
}

/** 多标签检索：对接 main-service POST /search */
export async function searchBooksByTags(
  { includeTagIds = [], excludeTagIds = [], matchMode = 'ALL' },
  page = 1,
  size = 12,
) {
  const data = await http.post(
    '/search',
    { includeTagIds, excludeTagIds, matchMode },
    { params: { page, size } },
  )
  return {
    books: pageRecords(data).map(normalizeBookListItem),
    total: data?.total ?? 0,
  }
}


/** 首页数据：对接 main-service GET /books（一次取回，再拆成热门与分类） */
export async function fetchHomeData() {
  const page = await fetchBookList({ page: 1, size: 30 })
  const list = pageRecords(page).map(normalizeBookListItem)
  return {
    hotBooks: list.slice(0, 8),
    categories: buildCategoriesFromBooks(list),
  }
}

export async function fetchHotBooks() {
  const { hotBooks } = await fetchHomeData()
  return hotBooks
}

export async function fetchCategories() {
  const { categories } = await fetchHomeData()
  return categories
}


export function suggestBooks(keyword) {
  const query = keyword.trim()
  if (!query) return []
  return books
    .filter((book) => {
      const fields = [book.title, book.author, book.category, book.blurb, ...book.tags]
      return fields.some((field) => field.includes(query) || query.includes(field))
    })
    .slice(0, 3)
}
