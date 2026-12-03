import { isPermissionDenied } from '../error-utils.js'

const MESSAGES = {
  profile: 'Dein Profil konnte nicht geladen werden. Bitte prüfe die Verbindung.',
  members: 'Gruppenmitglieder konnten nicht geladen werden. Bitte prüfe die Verbindung.',
  schedule: 'Ein Dienstplan konnte nicht geladen werden. Bitte prüfe die Verbindung.',
}

/**
 * Verbindet Profil, Gruppenmitglieder und alle Dienstpläne der Gruppe.
 * Geschlossene Sitzungen und entfernte Mitglieder dürfen nichts mehr veröffentlichen.
 *
 * Verbindungsfehler stehen in `syncError`, getrennt von Rückmeldungen auf
 * Nutzeraktionen. Jede Quelle meldet ihren eigenen Fehler; eine spätere
 * erfolgreiche Antwort derselben Quelle hebt nur diesen wieder auf.
 */
export function subscribeSchedule(source, uid, publish) {
  let active = true
  let generation = 0
  let groupId = null
  let groupKey = null
  let stopGroup = () => {}
  const errors = { profile: '', members: '', schedule: '' }
  let state = { groupId: uid, profile: null, profileLoaded: false, members: [], shifts: [], liveState: 'idle', syncError: '' }
  const update = (patch) => {
    if (!active) return
    state = { ...state, ...patch, syncError: errors.profile || errors.members || errors.schedule }
    publish(state)
  }
  // Der Schlüssel unterscheidet das Einzelkonto von einer gekoppelten Gruppe
  // mit derselben Kennung. Nimmt jemand eine Partneranfrage an, wird die eigene
  // uid zur Gruppe; die Mitglieder werden dann neu abonniert.
  const observeGroup = (nextGroup, nextKey) => {
    if (nextKey === groupKey) return
    stopGroup()
    const currentGeneration = ++generation
    groupId = nextGroup
    groupKey = nextKey
    errors.members = ''
    errors.schedule = ''
    const schedules = new Map()
    const subscriptions = new Map()
    const failedSchedules = new Set()
    const current = () => active && currentGeneration === generation
    const merge = () => update({ shifts: [...schedules.values()].flat().sort((a, b) => (a.startTimeEpoch || 0) - (b.startTimeEpoch || 0)) })
    update({ groupId, members: [], shifts: [], liveState: 'loading' })
    const dropMember = (memberId) => {
      const lease = subscriptions.get(memberId)
      subscriptions.delete(memberId)
      schedules.delete(memberId)
      failedSchedules.delete(memberId)
      lease?.stop()
    }
    const observeMember = (memberId) => {
      if (!memberId || subscriptions.has(memberId)) return
      const lease = { stop: () => {} }
      subscriptions.set(memberId, lease)
      lease.stop = source.schedule(nextGroup, memberId, (shifts, fromCache) => {
        if (!current() || subscriptions.get(memberId) !== lease) return
        schedules.set(memberId, shifts)
        failedSchedules.delete(memberId)
        errors.schedule = failedSchedules.size ? MESSAGES.schedule : ''
        update({ liveState: fromCache ? 'cache' : 'live' })
        merge()
      }, () => {
        if (!current() || subscriptions.get(memberId) !== lease) return
        failedSchedules.add(memberId)
        errors.schedule = MESSAGES.schedule
        update({ liveState: 'error' })
      })
    }
    observeMember(uid)
    const stopMembers = source.members(nextGroup, (members) => {
      if (!current()) return
      const ids = new Set([uid, ...members.map((member) => member.id)])
      subscriptions.forEach((_, memberId) => { if (!ids.has(memberId)) dropMember(memberId) })
      errors.members = ''
      update({ members })
      members.forEach((member) => observeMember(member.id))
      merge()
    }, (error) => {
      if (!current()) return
      subscriptions.forEach((_, memberId) => { if (memberId !== uid) dropMember(memberId) })
      // Ein neues Einzelkonto besitzt bis zur ersten gespeicherten Schicht noch
      // keinen Mitgliedseintrag in seiner eigenen Gruppe. Die Regeln verweigern
      // dann das Auflisten der Mitglieder; das ist kein Verbindungsfehler. Der
      // eigene Dienstplan bleibt davon unberührt verbunden.
      const personalGroupWithoutMembers = nextGroup === uid && isPermissionDenied(error)
      errors.members = personalGroupWithoutMembers ? '' : MESSAGES.members
      update({ members: [], ...(personalGroupWithoutMembers ? {} : { liveState: 'error' }) })
      merge()
    })
    stopGroup = () => {
      ++generation
      stopMembers()
      subscriptions.forEach((lease) => lease.stop())
      subscriptions.clear()
      schedules.clear()
    }
  }
  const stopProfile = source.profile(uid, (profile) => {
    if (!active) return
    errors.profile = ''
    update({ profile, profileLoaded: true })
    const linkedGroup = profile?.syncGroupId
    observeGroup(linkedGroup || uid, linkedGroup ? `gruppe:${linkedGroup}` : `einzeln:${uid}`)
  }, () => {
    if (!active) return
    stopGroup()
    groupId = null
    groupKey = null
    errors.profile = MESSAGES.profile
    errors.members = ''
    errors.schedule = ''
    update({ profile: null, profileLoaded: false, members: [], shifts: [], liveState: 'error' })
  })
  return () => {
    active = false
    ++generation
    stopProfile()
    stopGroup()
  }
}
