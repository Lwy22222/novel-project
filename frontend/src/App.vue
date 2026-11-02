<script setup>
import AppHeader from './components/AppHeader.vue'
import AiChatModal from './components/AiChatModal.vue'
</script>

<template>
  <div class="min-h-screen bg-paper text-ink">
    <AppHeader />
    <RouterView />
    <AiChatModal />
  </div>
</template>
