import { ref } from 'vue'
import { calendarApi, type CalendarMarks } from '../api'

type MarkKind = 'training' | 'diet'

function pad(n: number): string {
  return String(n).padStart(2, '0')
}

function iso(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function useDateMarks(kind: MarkKind) {
  const markedDates = ref<Set<string>>(new Set())

  async function loadMonth(value: Date | string): Promise<void> {
    const base = typeof value === 'string' ? new Date(`${value}T00:00:00`) : value
    if (Number.isNaN(base.getTime())) return
    const start = new Date(base.getFullYear(), base.getMonth(), 1)
    const end = new Date(base.getFullYear(), base.getMonth() + 1, 0)
    try {
      const res: any = await calendarApi.marks(iso(start), iso(end))
      const marks: CalendarMarks = res.data
      markedDates.value = new Set(kind === 'training' ? marks.trainingDates : marks.dietDates)
    } catch {
      markedDates.value = new Set()
    }
  }

  function cellClassName(date: Date): string {
    return markedDates.value.has(iso(date)) ? 'mm-marked-date' : ''
  }

  function onPanelChange(date: Date): void {
    loadMonth(date)
  }

  return { loadMonth, cellClassName, onPanelChange }
}
