// Ein gemeinsamer Admin-Kontext; Endpunkte und Benachrichtigungen besitzen eigene Verantwortlichkeiten.
const { initializeApp } = require('firebase-admin/app')
initializeApp()
module.exports = { ...require('./notifications'), ...require('./wear-pairing') }
