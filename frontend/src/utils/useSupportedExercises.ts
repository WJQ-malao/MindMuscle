import { computed, ref } from 'vue'
import { exerciseAnalysisApi, exerciseApi, type Exercise, type SupportedExercise } from '../api'

const fallback: SupportedExercise[] = [
  { exerciseId: null, code: 'SQUAT', name: '深蹲', enabled: true },
  { exerciseId: null, code: 'PUSH_UP', name: '俯卧撑', enabled: true },
  { exerciseId: null, code: 'JUMPING_JACK', name: '开合跳', enabled: true },
]

export function useSupportedExercises() {
  const exerciseOptions = ref<SupportedExercise[]>([...fallback])
  const enabledExerciseOptions = computed(() => exerciseOptions.value.filter((item) => item.enabled !== false))
  const supportedExercises = computed<Record<string, string>>(() =>
    Object.fromEntries(exerciseOptions.value.map((item) => [item.code, item.name])))
  const supportedExerciseNames = computed(() => enabledExerciseOptions.value.map((item) => item.name).join('、'))

  function exerciseName(code: string) {
    return supportedExercises.value[code] ?? code
  }

  function recognizedExerciseCode(result: any): string | null {
    const matchedId = result?.matchedExercise?.id
    if (matchedId) {
      const matched = enabledExerciseOptions.value.find((item) => item.exerciseId === matchedId)
      if (matched) return matched.code
    }
    const names = [result?.name, result?.matchedExercise?.name, ...(result?.alternatives ?? [])]
      .filter(Boolean).map((name) => String(name).trim())
    const ordered = [...enabledExerciseOptions.value].sort((a, b) => b.name.length - a.name.length)
    return ordered.find((item) => names.some((name) => name.includes(item.name)))?.code ?? null
  }

  async function loadSupportedExercises() {
    const [supportedRes, libraryRes]: [any, any] = await Promise.all([
      exerciseAnalysisApi.supported(), exerciseApi.list(),
    ])
    if (!Array.isArray(supportedRes.data) || !supportedRes.data.length) return
    const enabled = supportedRes.data as SupportedExercise[]
    const enabledById = new Map(enabled.filter((item) => item.exerciseId != null).map((item) => [item.exerciseId, item]))
    const library = (Array.isArray(libraryRes.data) ? libraryRes.data : []) as Exercise[]
    const libraryIds = new Set(library.map((item) => item.id))
    exerciseOptions.value = [
      ...library.map((item) => {
        const config = enabledById.get(item.id)
        return {
          exerciseId: item.id,
          code: config?.code ?? `EXERCISE_${item.id}`,
          name: item.name,
          recommendedView: config?.recommendedView,
          enabled: Boolean(config),
          muscleGroup: item.muscleGroup,
        }
      }),
      ...enabled.filter((item) => item.exerciseId == null || !libraryIds.has(item.exerciseId))
        .map((item) => ({ ...item, enabled: true })),
    ]
  }

  return {
    exerciseOptions,
    supportedExercises,
    supportedExerciseNames,
    exerciseName,
    recognizedExerciseCode,
    loadSupportedExercises,
  }
}
