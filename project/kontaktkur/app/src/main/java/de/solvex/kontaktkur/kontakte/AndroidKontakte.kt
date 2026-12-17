package de.solvex.kontaktkur.kontakte

import android.Manifest
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.OperationApplicationException
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.RemoteException
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import de.solvex.kontaktkur.protokoll.AenderungenAnwenden
import de.solvex.kontaktkur.protokoll.Datenzeile
import de.solvex.kontaktkur.protokoll.Ergebnis
import de.solvex.kontaktkur.protokoll.ErgebnisStatus
import de.solvex.kontaktkur.protokoll.Fehler
import de.solvex.kontaktkur.protokoll.FehlerCode
import de.solvex.kontaktkur.protokoll.Gruppe
import de.solvex.kontaktkur.protokoll.GruppeAnlegen
import de.solvex.kontaktkur.protokoll.GruppeLoeschen
import de.solvex.kontaktkur.protokoll.GruppeUmbenennen
import de.solvex.kontaktkur.protokoll.KontakteAntwort
import de.solvex.kontaktkur.protokoll.KontakteLesen
import de.solvex.kontaktkur.protokoll.Konto
import de.solvex.kontaktkur.protokoll.Nachricht
import de.solvex.kontaktkur.protokoll.NeueDatenzeile
import de.solvex.kontaktkur.protokoll.ProtokollJson
import de.solvex.kontaktkur.protokoll.Rohkontakt
import de.solvex.kontaktkur.protokoll.RohkontaktAendern
import de.solvex.kontaktkur.protokoll.RohkontaktAnlegen
import de.solvex.kontaktkur.protokoll.RohkontaktLoeschen
import de.solvex.kontaktkur.verbindung.KontaktFehler
import de.solvex.kontaktkur.verbindung.Kontaktbestand

/**
 * Kontakte des Geräts über ContactsContract. Ein Paket wird als ein einziger Batch ohne Zwischenstände angewendet:
 * Der Kontaktspeicher führt ihn in einer Transaktion aus, schlägt eine Versionsprüfung fehl, bleibt alles unverändert.
 */
class AndroidKontakte(private val context: Context) : Kontaktbestand {
    private val resolver: ContentResolver = context.contentResolver

    override fun lesen(anfrage: KontakteLesen): Nachricht {
        berechtigungPruefen(Manifest.permission.READ_CONTACTS)
        val rohkontakte = linkedMapOf<Long, RohDaten>()
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.CONTACT_ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME, RawContacts.VERSION, RawContacts.STARRED),
            "${RawContacts.DELETED}=0", null, RawContacts._ID,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                rohkontakte[id] = RohDaten(
                    id = id,
                    kontaktId = c.getLong(1).takeIf { it > 0 } ?: (Long.MAX_VALUE - id),
                    kontoTyp = c.getString(2).orEmpty(),
                    kontoName = c.getString(3).orEmpty(),
                    version = c.getLong(4),
                    favorit = c.getInt(5) != 0,
                )
            }
        }
        val spalten = arrayOf(Data._ID, Data.RAW_CONTACT_ID, Data.MIMETYPE, Data.IS_PRIMARY, Data.DATA15) + DATENSPALTEN
        resolver.query(Data.CONTENT_URI, spalten, null, null, Data._ID)?.use { c ->
            while (c.moveToNext()) {
                val roh = rohkontakte[c.getLong(1)] ?: continue
                val mimetyp = c.getString(2) ?: continue
                if (mimetyp == Photo.CONTENT_ITEM_TYPE) {
                    // Fotos werden nicht übertragen; der PC erfährt nur, dass eines vorhanden ist.
                    if (!c.isNull(4) || !c.isNull(5 + 13)) roh.fotoVorhanden = true
                    continue
                }
                val werte = linkedMapOf<String, String?>()
                for (i in DATENSPALTEN.indices) {
                    val spalte = 5 + i
                    if (c.isNull(spalte) || c.getType(spalte) == Cursor.FIELD_TYPE_BLOB) continue
                    werte[DATENSPALTEN[i]] = c.getString(spalte).take(65536)
                }
                roh.daten += Datenzeile(c.getLong(0), mimetyp, werte, c.getInt(3) != 0)
            }
        }
        val gruppen = gruppen().values.toList()
        val konten = Konten(context).alle(rohkontakte.values.map { it.kontoTyp to it.kontoName } + gruppen.map { it.kontoTyp to it.kontoName })
        return KontakteAntwort(
            anfrage.id,
            konten,
            gruppen,
            rohkontakte.values.map { Rohkontakt(it.id, it.kontaktId, it.kontoTyp, it.kontoName, it.version, it.favorit, it.fotoVorhanden, it.daten) },
        )
    }

    override fun anwenden(anfrage: AenderungenAnwenden): Nachricht {
        berechtigungPruefen(Manifest.permission.WRITE_CONTACTS)
        if (anfrage.aenderungen.size > ProtokollJson.HOECHSTE_PAKETGROESSE || anfrage.aenderungen.sumOf { it.gewicht } > ProtokollJson.HOECHSTES_PAKETGEWICHT) {
            return Fehler(FehlerCode.UNGUELTIGE_NACHRICHT, "Das Paket ist größer, als der Vertrag erlaubt.", anfrage.id)
        }
        val konten = Konten(context)
        val betroffen = anfrage.aenderungen.mapNotNull {
            when (it) {
                is RohkontaktAendern -> it.rohkontaktId to it.erwarteteVersion
                is RohkontaktLoeschen -> it.rohkontaktId to it.erwarteteVersion
                is RohkontaktAnlegen, is GruppeAnlegen, is GruppeUmbenennen, is GruppeLoeschen -> null
            }
        }
        val stand = rohStand(betroffen.map { it.first }.toSet())
        val gruppenIds = anfrage.aenderungen.mapNotNull {
            when (it) {
                is GruppeUmbenennen -> it.gruppeId
                is GruppeLoeschen -> it.gruppeId
                else -> null
            }
        }.distinct()
        val vorhandeneGruppen = if (gruppenIds.isEmpty()) emptyMap() else gruppen()

        // Vorab: Konflikte und Schreibschutz. Erst danach entsteht der Batch.
        val konflikte = betroffen.filter { (id, version) -> stand[id]?.version != version }.map { it.first }.distinct()
        val gruppenKonflikte = gruppenIds.filter { it !in vorhandeneGruppen }
        if (konflikte.isNotEmpty() || gruppenKonflikte.isNotEmpty()) {
            return Ergebnis(anfrage.id, ErgebnisStatus.KONFLIKT, konflikte = konflikte, gruppenKonflikte = gruppenKonflikte.ifEmpty { null })
        }
        if (gruppenIds.any { vorhandeneGruppen.getValue(it).systemId != null }) {
            return Fehler(FehlerCode.UNGUELTIGE_NACHRICHT, "Diese Gruppe gibt das Konto vor; nichts wurde gespeichert.", anfrage.id)
        }
        if (!mitgliedschaftenPassen(anfrage, stand)) {
            return Fehler(FehlerCode.UNGUELTIGE_NACHRICHT, "Eine Gruppe gibt es in diesem Konto nicht; nichts wurde gespeichert.", anfrage.id)
        }
        for (aenderung in anfrage.aenderungen) {
            val typ = when (aenderung) {
                is RohkontaktAnlegen -> aenderung.kontoTyp
                is RohkontaktAendern -> stand.getValue(aenderung.rohkontaktId).kontoTyp
                is RohkontaktLoeschen -> stand.getValue(aenderung.rohkontaktId).kontoTyp
                is GruppeAnlegen -> aenderung.kontoTyp
                is GruppeUmbenennen -> vorhandeneGruppen.getValue(aenderung.gruppeId).kontoTyp
                is GruppeLoeschen -> vorhandeneGruppen.getValue(aenderung.gruppeId).kontoTyp
            }
            if (!konten.beschreibbar(typ)) {
                return Fehler(FehlerCode.KONTO_NICHT_BESCHREIBBAR, "Das Konto ${konten.anzeigename(typ)} nimmt keine Änderungen an.", anfrage.id)
            }
        }

        val fotos = FotoUebernahme(resolver)
        val ops = ArrayList<ContentProviderOperation>()
        // 1. Versionen aller geänderten und gelöschten Rohkontakte zusichern; schlägt eine fehl, gilt nichts.
        for ((id, version) in betroffen.distinctBy { it.first }) {
            ops += ContentProviderOperation.newAssertQuery(ContentUris.withAppendedId(RawContacts.CONTENT_URI, id))
                .withValue(RawContacts.VERSION, version)
                .withValue(RawContacts.DELETED, 0)
                .withExpectedCount(1)
                .build()
        }
        // 2. Gruppen anlegen und umbenennen; Mitglieder neuer Gruppen kommen erst im nächsten Paket.
        val refs = linkedMapOf<String, Int>()
        for (anlegen in anfrage.aenderungen.filterIsInstance<GruppeAnlegen>()) {
            refs[anlegen.ref] = ops.size
            ops += ContentProviderOperation.newInsert(Groups.CONTENT_URI)
                .withValue(Groups.ACCOUNT_TYPE, anlegen.kontoTyp.ifEmpty { null })
                .withValue(Groups.ACCOUNT_NAME, anlegen.kontoName.ifEmpty { null })
                .withValue(Groups.TITLE, anlegen.titel)
                .withValue(Groups.GROUP_VISIBLE, 1)
                .build()
        }
        for (umbenennen in anfrage.aenderungen.filterIsInstance<GruppeUmbenennen>()) {
            ops += ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Groups.CONTENT_URI, umbenennen.gruppeId))
                .withSelection("${Groups.DELETED}=0 AND ${Groups.SYSTEM_ID} IS NULL", null)
                .withValue(Groups.TITLE, umbenennen.titel)
                .withExpectedCount(1)
                .build()
        }
        // 3. Kontakte: Anlegen vor Ändern vor Löschen, damit Fotos gelöschter Kopien noch lesbar sind.
        for (anlegen in anfrage.aenderungen.filterIsInstance<RohkontaktAnlegen>()) {
            val index = ops.size
            refs[anlegen.ref] = index
            ops += ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                .withValue(RawContacts.ACCOUNT_TYPE, anlegen.kontoTyp.ifEmpty { null })
                .withValue(RawContacts.ACCOUNT_NAME, anlegen.kontoName.ifEmpty { null })
                .withValue(RawContacts.STARRED, if (anlegen.favorit) 1 else 0)
                .build()
            for (zeile in anlegen.daten) ops += neueZeile(zeile).withValueBackReference(Data.RAW_CONTACT_ID, index).build()
            anlegen.fotoVon?.let { quelle ->
                fotos.lesen(quelle)?.let { bild ->
                    ops += ContentProviderOperation.newInsert(Data.CONTENT_URI)
                        .withValueBackReference(Data.RAW_CONTACT_ID, index)
                        .withValue(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE)
                        .withValue(Photo.PHOTO, bild)
                        .build()
                }
            }
        }
        for (aendern in anfrage.aenderungen.filterIsInstance<RohkontaktAendern>()) {
            val id = aendern.rohkontaktId
            aendern.favorit?.let {
                ops += ContentProviderOperation.newUpdate(ContentUris.withAppendedId(RawContacts.CONTENT_URI, id))
                    .withValue(RawContacts.STARRED, if (it) 1 else 0).build()
            }
            aendern.setzen?.forEach { zeile ->
                val op = ContentProviderOperation.newUpdate(Data.CONTENT_URI)
                    .withSelection("${Data._ID}=? AND ${Data.RAW_CONTACT_ID}=?", arrayOf(zeile.datenId.toString(), id.toString()))
                    .withExpectedCount(1)
                zeile.werte.forEach { (spalte, wert) -> op.withValue(spalte, wert) }
                zeile.primaer?.let { op.withValue(Data.IS_PRIMARY, if (it) 1 else 0) }
                ops += op.build()
            }
            aendern.hinzufuegen?.forEach { zeile -> ops += neueZeile(zeile).withValue(Data.RAW_CONTACT_ID, id).build() }
            aendern.entfernen?.forEach { datenId ->
                ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                    .withSelection("${Data._ID}=? AND ${Data.RAW_CONTACT_ID}=?", arrayOf(datenId.toString(), id.toString()))
                    .withExpectedCount(1)
                    .build()
            }
            aendern.fotoVon?.let { quelle ->
                fotos.lesen(quelle)?.let { bild -> ops += fotos.setzen(id, bild) }
            }
        }
        for (loeschen in anfrage.aenderungen.filterIsInstance<RohkontaktLoeschen>()) {
            // Normales Löschen: Synchronisierte Konten entfernen den Kontakt beim nächsten Abgleich auch online.
            ops += ContentProviderOperation.newDelete(ContentUris.withAppendedId(RawContacts.CONTENT_URI, loeschen.rohkontaktId)).build()
        }
        // 4. Gruppen zuletzt löschen; der Kontaktspeicher entfernt dabei auch die Mitgliedschaften.
        for (loeschen in anfrage.aenderungen.filterIsInstance<GruppeLoeschen>()) {
            ops += ContentProviderOperation.newDelete(ContentUris.withAppendedId(Groups.CONTENT_URI, loeschen.gruppeId))
                .withSelection("${Groups.DELETED}=0 AND ${Groups.SYSTEM_ID} IS NULL", null)
                .withExpectedCount(1)
                .build()
        }

        return try {
            val ergebnisse = resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            Ergebnis(
                anfrage.id,
                ErgebnisStatus.ANGEWENDET,
                neueIds = refs.mapValues { (_, index) -> ContentUris.parseId(ergebnisse[index].uri!!) },
            )
        } catch (fehler: OperationApplicationException) {
            // Zwischen Prüfung und Batch geändert, oder eine Datenzeile gehört nicht zum Rohkontakt.
            val jetzt = rohStand(betroffen.map { it.first }.toSet())
            val spaet = betroffen.filter { (id, version) -> jetzt[id]?.version != version }.map { it.first }.distinct()
            val gruppenJetzt = if (gruppenIds.isEmpty()) emptyMap() else gruppen()
            val gruppenSpaet = gruppenIds.filter { it !in gruppenJetzt }
            if (spaet.isNotEmpty() || gruppenSpaet.isNotEmpty()) {
                Ergebnis(anfrage.id, ErgebnisStatus.KONFLIKT, konflikte = spaet, gruppenKonflikte = gruppenSpaet.ifEmpty { null })
            }
            else Fehler(FehlerCode.UNGUELTIGE_NACHRICHT, "Eine Änderung passt nicht zu den Kontakten auf dem Handy; nichts wurde gespeichert.", anfrage.id)
        } catch (fehler: RemoteException) {
            Fehler(FehlerCode.INTERN, "Der Kontaktspeicher des Handys ist nicht erreichbar; nichts wurde gespeichert.", anfrage.id)
        }
    }

    /** Alle nicht gelöschten Gruppen nach Id. */
    private fun gruppen(): Map<Long, Gruppe> {
        val gruppen = linkedMapOf<Long, Gruppe>()
        resolver.query(
            Groups.CONTENT_URI,
            arrayOf(Groups._ID, Groups.ACCOUNT_TYPE, Groups.ACCOUNT_NAME, Groups.TITLE, Groups.SYSTEM_ID),
            "${Groups.DELETED}=0", null, Groups._ID,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                gruppen[id] = Gruppe(id, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getString(3).orEmpty().take(1024), c.getString(4)?.take(256))
            }
        }
        return gruppen
    }

    /** Gruppenmitgliedschaften dürfen nur auf vorhandene Gruppen desselben Kontos zeigen. */
    private fun mitgliedschaftenPassen(anfrage: AenderungenAnwenden, stand: Map<Long, RohDaten>): Boolean {
        val ziele = anfrage.aenderungen.flatMap { aenderung ->
            when (aenderung) {
                is RohkontaktAnlegen -> aenderung.daten.filter { it.mimetyp == GroupMembership.CONTENT_ITEM_TYPE }
                    .map { Triple(aenderung.kontoTyp, aenderung.kontoName, it.werte[GroupMembership.GROUP_ROW_ID]) }
                is RohkontaktAendern -> aenderung.hinzufuegen.orEmpty().filter { it.mimetyp == GroupMembership.CONTENT_ITEM_TYPE }
                    .map { stand.getValue(aenderung.rohkontaktId).let { roh -> Triple(roh.kontoTyp, roh.kontoName, it.werte[GroupMembership.GROUP_ROW_ID]) } }
                is RohkontaktLoeschen, is GruppeAnlegen, is GruppeUmbenennen, is GruppeLoeschen -> emptyList()
            }
        }
        if (ziele.isEmpty()) return true
        val gruppen = gruppen()
        return ziele.all { (typ, name, id) ->
            val gruppe = id?.toLongOrNull()?.let(gruppen::get)
            gruppe != null && gruppe.kontoTyp == typ && gruppe.kontoName == name
        }
    }

    private fun neueZeile(zeile: NeueDatenzeile): ContentProviderOperation.Builder {
        val op = ContentProviderOperation.newInsert(Data.CONTENT_URI)
            .withValue(Data.MIMETYPE, zeile.mimetyp)
            .withValue(Data.IS_PRIMARY, if (zeile.primaer) 1 else 0)
        zeile.werte.forEach { (spalte, wert) -> if (wert != null) op.withValue(spalte, wert) }
        return op
    }

    private fun rohStand(ids: Set<Long>): Map<Long, RohDaten> {
        if (ids.isEmpty()) return emptyMap()
        val stand = hashMapOf<Long, RohDaten>()
        ids.chunked(500).forEach { teil ->
            resolver.query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts._ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME, RawContacts.VERSION),
                "${RawContacts.DELETED}=0 AND ${RawContacts._ID} IN (${teil.joinToString(",")})", null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    stand[c.getLong(0)] = RohDaten(c.getLong(0), 0, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getLong(3), false)
                }
            }
        }
        return stand
    }

    private fun berechtigungPruefen(berechtigung: String) {
        if (context.checkSelfPermission(berechtigung) != PackageManager.PERMISSION_GRANTED) {
            throw KontaktFehler(FehlerCode.BERECHTIGUNG_FEHLT, "Der App fehlt der Zugriff auf die Kontakte. Bitte in der App erlauben.")
        }
    }

    private class RohDaten(
        val id: Long,
        val kontaktId: Long,
        val kontoTyp: String,
        val kontoName: String,
        val version: Long,
        val favorit: Boolean,
    ) {
        var fotoVorhanden = false
        val daten = mutableListOf<Datenzeile>()
    }

    private companion object {
        val DATENSPALTEN = arrayOf(
            Data.DATA1, Data.DATA2, Data.DATA3, Data.DATA4, Data.DATA5, Data.DATA6, Data.DATA7,
            Data.DATA8, Data.DATA9, Data.DATA10, Data.DATA11, Data.DATA12, Data.DATA13, Data.DATA14,
        )
    }
}

/**
 * Kontotypen des Geräts: Anzeigename und ob Kontaktkur dort schreiben darf. Beschreibbar sind Gerät und SIM sowie
 * Konten, deren Kontakt-Synchronisierung Änderungen hochlädt; Konten von Apps wie WhatsApp sind schreibgeschützt.
 */
class Konten(private val context: Context) {
    private val adapter = ContentResolver.getSyncAdapterTypes().filter { it.authority == ContactsContract.AUTHORITY }
    private val authentifizierer = AccountManager.get(context).authenticatorTypes.associateBy { it.type }

    fun beschreibbar(typ: String): Boolean =
        typ.isEmpty() || typ in LOKAL || adapter.any { it.accountType == typ && it.supportsUploading() }

    fun anzeigename(typ: String): String = BEKANNT[typ] ?: authentifizierer[typ]?.let { beschreibung ->
        runCatching { context.packageManager.getResourcesForApplication(beschreibung.packageName).getString(beschreibung.labelId) }.getOrNull()
    } ?: typ

    /** Alle Konten mit Kontakten sowie alle Kontakt-Konten des Geräts, auch wenn sie noch leer sind (mögliche Ziele). */
    fun alle(mitKontakten: List<Pair<String, String>>): List<Konto> {
        val schluessel = linkedSetOf<Pair<String, String>>()
        schluessel += mitKontakten
        val verwaltung = AccountManager.get(context)
        for (typ in adapter.filter { it.supportsUploading() && it.isUserVisible }.map { it.accountType }.distinct()) {
            runCatching { verwaltung.getAccountsByType(typ) }.getOrDefault(emptyArray()).forEach { schluessel += it.type to it.name }
        }
        return schluessel.map { (typ, name) -> Konto(typ, name, anzeigename(typ), beschreibbar(typ)) }
    }

    private companion object {
        val LOKAL = setOf(
            "vnd.sec.contact.phone", "vnd.sec.contact.sim", "vnd.sec.contact.sim2",
            "com.android.localphone", "com.android.sim", "com.google.android.apps.contacts.local",
        )
        val BEKANNT = mapOf(
            "" to "Gerät",
            "vnd.sec.contact.phone" to "Gerät",
            "com.android.localphone" to "Gerät",
            "com.google.android.apps.contacts.local" to "Gerät",
            "vnd.sec.contact.sim" to "SIM",
            "vnd.sec.contact.sim2" to "SIM 2",
            "com.android.sim" to "SIM",
            "com.google" to "Google",
            "com.samsung.android.coreapps" to "Samsung-Konto",
            "com.osp.app.signin" to "Samsung-Konto",
            "com.whatsapp" to "WhatsApp",
            "com.whatsapp.w4b" to "WhatsApp Business",
            "org.telegram.messenger" to "Telegram",
            "org.thoughtcrime.securesms" to "Signal",
        )
    }
}

/**
 * Liest das Foto eines Rohkontakts für die Übernahme in einen anderen. Bevorzugt wird das große Foto; liegt das
 * Paket damit über der Grenze einer Binder-Übertragung, nimmt sie das Vorschaubild.
 */
private class FotoUebernahme(private val resolver: ContentResolver) {
    private var summe = 0

    fun lesen(rohkontaktId: Long): ByteArray? {
        resolver.query(
            Data.CONTENT_URI, arrayOf(Photo.PHOTO_FILE_ID, Photo.PHOTO),
            "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?", arrayOf(rohkontaktId.toString(), Photo.CONTENT_ITEM_TYPE), null,
        )?.use { c ->
            if (!c.moveToFirst()) return null
            val gross = if (c.isNull(0)) null else runCatching {
                resolver.openInputStream(ContentUris.withAppendedId(ContactsContract.DisplayPhoto.CONTENT_URI, c.getLong(0)))?.use { it.readBytes() }
            }.getOrNull()
            val klein = if (c.isNull(1)) null else c.getBlob(1)
            val bild = gross?.takeIf { it.size <= GROSS_HOECHSTENS && summe + it.size <= PAKET_HOECHSTENS } ?: klein
            if (bild != null) summe += bild.size
            return bild
        }
        return null
    }

    /** Setzt das Foto eines vorhandenen Rohkontakts: vorhandene Fotozeile ersetzen, sonst anlegen. */
    fun setzen(rohkontaktId: Long, bild: ByteArray): ContentProviderOperation {
        val vorhanden = resolver.query(
            Data.CONTENT_URI, arrayOf(Data._ID),
            "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?", arrayOf(rohkontaktId.toString(), Photo.CONTENT_ITEM_TYPE), null,
        )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        return if (vorhanden != null) {
            ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Data.CONTENT_URI, vorhanden)).withValue(Photo.PHOTO, bild).build()
        } else {
            ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValue(Data.RAW_CONTACT_ID, rohkontaktId)
                .withValue(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE)
                .withValue(Photo.PHOTO, bild)
                .build()
        }
    }

    private companion object {
        const val GROSS_HOECHSTENS = 256 * 1024
        const val PAKET_HOECHSTENS = 600 * 1024
    }
}
