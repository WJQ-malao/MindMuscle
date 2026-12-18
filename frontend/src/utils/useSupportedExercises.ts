import { computed, ref } from 'vue'
import { exerciseAnalysisApi, type SupportedExercise } from '../api'

const fallback: SupportedExercise[] = [
  { exerciseId: null, code: 'SQUAT', name: '深蹲' },
  { exerciseId: null, code: 'PUSH_UP', name: '俯卧撑' },
  { exerciseId: null, code: 'JUMPING_JACK', name: '开合跳' },
]

export function useSupportedExercises() {
  const exerciseOptions = ref<SupportedExercise[]>([...fallback])
  const supportedExercises = computed<Record<string, string>>(() =>
    Object.fromEntries(exerciseOptions.value.map((item) => [item.code, item.name])))
  const supportedExerciseNames = computed(() => exerciseOptions.value.map((item) => item.name).join('、'))

  function exerciseName(code: string) {
    return supportedExercises.value[code] ?? code
  }

  function defaultExercise() {
    const first = exerciseOptions.value[0] ?? fallback[0]
    return { exercise: first.code, exerciseName: first.name }
  }

  function recognizedExerciseCode(result: any): string | null {
    const matchedId = result?.matchedExercise?.id
    if (matchedId) {
      const matched = exerciseOptions.value.find((item) => item.exerciseId === matchedId)
      if (matched) return matched.code
    }
    const names = [result?.name, result?.matchedExercise?.name, ...(result?.alternatives ?? [])]
      .filter(Boolean).map((name) => String(name).trim())
    const ordered = [...exerciseOptions.value].sort((a, b) => b.name.length - a.name.length)
    return ordered.find((item) => names.some((name) => name.includes(item.name)))?.code ?? null
  }

  async function loadSupportedExercises() {
    const res: any = await exerciseAnalysisApi.supported()
    if (Array.isArray(res.data) && res.data.length) exerciseOptions.value = res.data
  }

  return {
    exerciseOptions,
    supportedExercises,
    supportedExerciseNames,
    exerciseName,
    defaultExercise,
    recognizedExerciseCode,
    loadSupportedExercises,
  }
}
