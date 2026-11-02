import { ref } from 'vue'

const visible = ref(false)
const draft = ref('')

export function useAiChat() {
  function open(text = '') {
    if (text) draft.value = text
    visible.value = true
  }

  function close() {
    visible.value = false
  }

  return { visible, draft, open, close }
}
