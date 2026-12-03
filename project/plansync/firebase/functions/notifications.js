const { onDocumentWritten } = require('firebase-functions/v2/firestore')
const logger = require('firebase-functions/logger')
const { getFirestore, FieldValue } = require('firebase-admin/firestore')
const { getMessaging } = require('firebase-admin/messaging')
const { monthTitle, shiftNotificationLabel } = require('./schichten')
const db = getFirestore()
const messaging = getMessaging()
const NOTIFICATION_COOLDOWN_MS = 5 * 60 * 1000

async function getPartnerTokens(groupId, actorUid) {
  const members = await db.collection('groups').doc(groupId).collection('members').get()
  const targetUids = members.docs.map((doc) => doc.id).filter((uid) => uid !== actorUid)
  if (targetUids.length === 0) return { tokens: [], ownersByToken: new Map() }

  const snapshots = await Promise.all(targetUids.map((uid) => db.collection('users').doc(uid).get()))
  const ownersByToken = new Map()
  const tokens = snapshots
    .map((snapshot) => ({ uid: snapshot.id, token: snapshot.get('fcmToken') }))
    .filter((entry) => typeof entry.token === 'string' && entry.token.length > 0)
  tokens.forEach((entry) => ownersByToken.set(entry.token, entry.uid))
  return { tokens: tokens.map((entry) => entry.token), ownersByToken }
}

async function clearInvalidTokens(tokens, ownersByToken, responses) {
  const invalidCodes = new Set([
    'messaging/invalid-registration-token',
    'messaging/registration-token-not-registered',
  ])
  const writes = responses
    .map((result, index) => ({ result, token: tokens[index] }))
    .filter(({ result }) => result.error && invalidCodes.has(result.error.code))
    .map(({ token }) => {
      const uid = ownersByToken.get(token)
      if (!uid) return null
      return db.collection('users').doc(uid).set({
        fcmToken: FieldValue.delete(),
        fcmTokenInvalidatedAt: FieldValue.serverTimestamp(),
      }, { merge: true })
    })
    .filter(Boolean)
  await Promise.all(writes)
}

async function shouldSendNotification(groupId, actorUid, batchId) {
  const stateRef = db.collection('groups').doc(groupId).collection('notification_state').doc(actorUid)
  const batchRef = batchId ? db.collection('notification_batches').doc(batchId) : null
  const now = Date.now()

  return db.runTransaction(async (transaction) => {
    if (batchRef) {
      const batchSnapshot = await transaction.get(batchRef)
      if (batchSnapshot.exists) return false
      transaction.set(batchRef, {
        groupId,
        actorUid,
        createdAt: FieldValue.serverTimestamp(),
      })
    }

    const stateSnapshot = await transaction.get(stateRef)
    const lastSentAt = stateSnapshot.exists ? stateSnapshot.get('lastSentAtMillis') || 0 : 0
    if (now - lastSentAt < NOTIFICATION_COOLDOWN_MS) {
      transaction.set(stateRef, {
        lastSuppressedAt: FieldValue.serverTimestamp(),
        suppressedCount: FieldValue.increment(1),
      }, { merge: true })
      return false
    }

    transaction.set(stateRef, {
      lastSentAt: FieldValue.serverTimestamp(),
      lastSentAtMillis: now,
      suppressedCount: 0,
    }, { merge: true })
    return true
  })
}

exports.notifyPartnerOnScheduleChange = onDocumentWritten(
  'groups/{groupId}/members/{actorUid}/schedule/{date}',
  async (event) => {
    const { groupId, actorUid, date } = event.params
    const after = event.data.after.exists ? event.data.after.data() : null
    const before = event.data.before.exists ? event.data.before.data() : null
    const shift = after || before

    if (!shift || groupId === actorUid) return

    const { tokens, ownersByToken } = await getPartnerTokens(groupId, actorUid)
    if (tokens.length === 0) return

    const batchId = after?.notificationBatchId || before?.notificationBatchId || null
    const sendNow = await shouldSendNotification(groupId, actorUid, batchId)
    if (!sendNow) return

    const actorName = shift.userName || 'Dein Partner'
    const actionText = !before && after
      ? 'Schichten angelegt'
      : before && after
        ? 'hat Schichten geändert'
        : 'hat Schichten gelöscht'
    const monthText = monthTitle(date)
    const typeText = after?.type ? ` (${shiftNotificationLabel(after)})` : ''

    try {
      const result = await messaging.sendEachForMulticast({
        tokens,
        notification: {
          title: 'PlanSync',
          body: `${actorName}: ${actionText} für ${monthText}${typeText}.`,
        },
        android: {
          collapseKey: `schedule-${groupId}-${actorUid}`,
          notification: {
            tag: `schedule-${groupId}-${actorUid}`,
            channelId: 'plansync_notifications',
          },
        },
        data: {
          groupId,
          actorUid,
          date,
          type: after?.type || before?.type || '',
        },
      })
      await clearInvalidTokens(tokens, ownersByToken, result.responses)
    } catch (error) {
      logger.error('Dienstplan-Benachrichtigung konnte nicht gesendet werden.', error)
    }
  },
)
