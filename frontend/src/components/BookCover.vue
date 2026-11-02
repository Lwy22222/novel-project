<script setup>
defineProps({
  title: { type: String, required: true },
  author: { type: String, default: '' },
  category: { type: String, default: '' },
  coverUrl: { type: String, default: '' },
  from: { type: String, default: '#3A342C' },
  to: { type: String, default: '#A89888' },
  size: { type: String, default: 'lg' },
})
</script>

<template>
  <div
    class="relative overflow-hidden bg-cover bg-center"
    :style="
      coverUrl
        ? { backgroundImage: `url(${coverUrl})` }
        : { background: `linear-gradient(165deg, ${from} 0%, ${to} 100%)` }
    "
  >
    <span
      v-if="coverUrl"
      class="absolute inset-0"
      :class="size === 'lg' ? 'bg-gradient-to-t from-ink/70 via-ink/15 to-transparent' : 'bg-ink/25'"
    />

    <template v-if="size === 'lg'">
      <span v-if="!coverUrl" class="absolute inset-3 rounded-xl border border-white/20" />
      <span class="absolute top-6 left-6 text-[11px] tracking-[0.22em] text-white/70">
        {{ category }}
      </span>
      <span
        v-if="!coverUrl"
        class="pointer-events-none absolute -top-4 right-1 font-serif text-8xl leading-none text-white/12 select-none"
        aria-hidden="true"
      >
        {{ title.slice(0, 1) }}
      </span>
      <div class="absolute inset-x-6 bottom-6 text-white">
        <p class="font-serif text-[1.65rem] leading-tight">{{ title }}</p>
        <p class="mt-1 text-xs text-white/75">{{ author }}</p>
      </div>
    </template>
    <span
      v-else-if="!coverUrl"
      class="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 font-serif text-[1.65rem] text-white/90"
      aria-hidden="true"
    >
      {{ title.slice(0, 1) }}
    </span>
  </div>
</template>
