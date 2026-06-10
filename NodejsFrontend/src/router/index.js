import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/authStore'

const HomeView = () => import('../views/HomeView.vue')
const LoginView = () => import('../views/LoginView.vue')
const RegisterView = () => import('../views/RegisterView.vue')
const ForgotPasswordView = () => import('../views/ForgotPasswordView.vue')
const ProfileView = () => import('../views/ProfileView.vue')
const SettingsView = () => import('../views/SettingsView.vue')
const ActorDetailView = () => import('../views/ActorDetailView.vue')
const ActorFullView = () => import('../views/ActorFullView.vue')
const MovieFullView = () => import('../views/MovieFullView.vue')
const RoleDetailView = () => import('../views/RoleDetailView.vue')
const RoleFullView = () => import('../views/RoleFullView.vue')
const MovieListView = () => import('../views/MovieListView.vue')
const PlaylistDetailView = () => import('../views/PlaylistDetailView.vue')
const UserHomeView = () => import('../views/UserHomeView.vue')
const SearchView = () => import('../views/SearchView.vue')
const MyReviewsView = () => import('../views/MyReviewsView.vue')

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/', name: 'home', component: HomeView },
    { path: '/search', name: 'search', component: SearchView },
    { path: '/login', name: 'login', component: LoginView, meta: { guestOnly: true } },
    { path: '/register', name: 'register', component: RegisterView, meta: { guestOnly: true } },
    { path: '/forgot-password', name: 'forgot', component: ForgotPasswordView },
    { path: '/profile', name: 'profile', component: ProfileView, meta: { requiresAuth: true } },
    { path: '/movie-list', name: 'movie-list', component: MovieListView, meta: { requiresAuth: true } },
    { path: '/movie-list/:id', name: 'movie-list-detail', component: PlaylistDetailView },
    { path: '/my-reviews', name: 'my-reviews', component: MyReviewsView, meta: { requiresAuth: true } },
    { path: '/settings', name: 'settings', component: SettingsView, meta: { requiresAuth: true } },
    { path: '/users/:id', name: 'user-home', component: UserHomeView },
    { path: '/actor/:id', name: 'actor', component: ActorDetailView },
    { path: '/actor-detail/:id', name: 'actor-detail', component: ActorFullView },
    { path: '/movie/:id', name: 'movie', component: MovieFullView },
    { path: '/movie-detail/:id', name: 'movie-full', component: MovieFullView },
    { path: '/role/:id', name: 'role', component: RoleDetailView },
    { path: '/role-detail/:id', name: 'role-detail', component: RoleFullView },
    { path: '/playlist/:id', name: 'playlist', component: PlaylistDetailView },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  await auth.hydrate()

  if (to.meta.requiresAuth && !auth.isLoggedIn.value) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.guestOnly && auth.isLoggedIn.value) {
    return { name: 'profile' }
  }

  return true
})

export default router
