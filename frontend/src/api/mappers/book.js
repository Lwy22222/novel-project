const COVER_TONES = [
  ['#172033', '#4E6E8C'],
  ['#6A3B2C', '#C9A888'],
  ['#1B1A22', '#514C63'],
  ['#1C2922', '#61725A'],
  ['#6E4C2C', '#D2B48A'],
  ['#7C311C', '#E2A56E'],
  ['#5A4934', '#C4B59C'],
  ['#8D5B4B', '#E7C8B4'],
  ['#243044', '#8496AA'],
  ['#3A2E24', '#B48C6C'],
]

const CATEGORY_META = [
  { id: 'scifi', name: '科幻', description: '把远方的星空，读成近处的人心。' },
  { id: 'fantasy', name: '玄幻', description: '力量只是门票，世界才是要看的风景。' },
  { id: 'urban', name: '都市', description: '灯火最亮的地方，故事往往最普通，也最难。' },
  { id: 'mystery', name: '悬疑', description: '真相通常不在灯下，而在灯关掉之后。' },
  { id: 'history', name: '历史', description: '朝代是布景，人仍是那些会犹豫的人。' },
  { id: 'romance', name: '言情', description: '喜欢这件事，最好慢一点被说出来。' },
  { id: 'literature', name: '文学', description: '把日子写得很慢，读的人就会停一下。' },
  { id: 'heal', name: '治愈', description: '先把心放下来，再决定要不要往下翻。' },
]

function looksLikeUrl(value) {
  if (!value || typeof value !== 'string') return false
  const text = value.trim()
  return /^https?:\/\//i.test(text) || /^\/\S+\.(jpg|jpeg|png|webp|gif|svg)(\?|$)/i.test(text)
}

function coverTone(seed) {
  const text = String(seed || '书')
  let hash = 0
  for (let i = 0; i < text.length; i += 1) {
    hash = (hash * 31 + text.charCodeAt(i)) >>> 0
  }
  const [from, to] = COVER_TONES[hash % COVER_TONES.length]
  return { from, to }
}

function pickCoverAndBlurb(raw) {
  const fieldA = typeof raw.description === 'string' ? raw.description.trim() : ''
  const fieldB = typeof raw.coverUrl === 'string' ? raw.coverUrl.trim() : ''

  // main-service 列表接口当前把 coverUrl / description 写反了，这里两边都认一下
  if (looksLikeUrl(fieldA) && !looksLikeUrl(fieldB)) {
    return { coverUrl: fieldA, blurb: fieldB }
  }
  if (looksLikeUrl(fieldB)) {
    return { coverUrl: fieldB, blurb: fieldA }
  }
  return { coverUrl: fieldB, blurb: fieldA || fieldB }
}

function matchCategoryMeta(name) {
  return CATEGORY_META.find((item) => item.name === name)
}

/** 把后端 BookListVO 转成首页卡片结构 */
export function normalizeBookListItem(raw) {
  const tags = Array.isArray(raw.tagList)
    ? raw.tagList.filter(Boolean)
    : Array.isArray(raw.tags)
      ? raw.tags.filter(Boolean)
      : []
  const { coverUrl, blurb } = pickCoverAndBlurb(raw)
  const title = raw.title || '未命名'
  const category = tags[0] || '未分类'
  const tone = coverTone(title)

  return {
    id: raw.bookid ?? raw.id,
    title,
    author: raw.author || '佚名',
    category,
    tags,
    blurb: blurb || '这本书还没有简介。',
    rating: typeof raw.avgScore === 'number' ? Number(raw.avgScore) : null,
    coverUrl: coverUrl || '',
    cover: tone,
  }
}

export function pageRecords(page) {
  if (!page) return []
  if (Array.isArray(page)) return page
  if (Array.isArray(page.records)) return page.records
  return []
}

/** 按标签归类；没有标签时退回「近期上架」 */
export function buildCategoriesFromBooks(books) {
  const buckets = new Map()

  for (const book of books) {
    const names = book.tags.length ? book.tags : []
    if (!names.length) continue
    for (const name of names) {
      if (!buckets.has(name)) buckets.set(name, [])
      const list = buckets.get(name)
      if (list.length < 4 && !list.some((item) => item.id === book.id)) {
        list.push(book)
      }
    }
  }

  const preferred = CATEGORY_META.map((meta) => {
    const list = buckets.get(meta.name) || []
    if (!list.length) return null
    return {
      id: meta.id,
      name: meta.name,
      description: meta.description,
      books: list.slice(0, 4),
    }
  }).filter(Boolean)

  if (preferred.length) return preferred

  const extras = [...buckets.entries()]
    .filter(([name]) => !matchCategoryMeta(name))
    .map(([name, list]) => ({
      id: `tag-${name}`,
      name,
      description: `和「${name}」有关的几本。`,
      books: list.slice(0, 4),
    }))
    .filter((item) => item.books.length)

  if (extras.length) return extras

  if (!books.length) return []

  return [
    {
      id: 'recent',
      name: '近期上架',
      description: '书架上最近能读到的几本。',
      books: books.slice(0, 8),
    },
  ]
}
