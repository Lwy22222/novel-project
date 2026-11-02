import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import SearchView from '../views/SearchView.vue'
import DetailView from '../views/DetailView.vue'
import ProfileView from '../views/ProfileView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'home', component: HomeView, meta: { title: '首页' } },
    { path: '/search', name: 'search', component: SearchView, meta: { title: '找书' } },
    { path: '/book/:id', name: 'detail', component: DetailView, meta: { title: '书籍详情' } },
    { path: '/profile', name: 'profile', component: ProfileView, meta: { title: '个人中心' } },
  ],
  scrollBehavior() {
    return { top: 0 }
  },
})

router.afterEach((to) => {
  const page = to.name === 'home' ? '安静挑书' : to.meta.title
  document.title = page ? `${page} · 墨间` : '墨间'
})

export default router
