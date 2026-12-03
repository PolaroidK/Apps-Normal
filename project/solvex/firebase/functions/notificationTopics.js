// Dieses Topic bestand bereits in früheren App-Versionen. Es bleibt bewusst
// für neue Katalogeinträge erhalten, damit auch noch nicht aktualisierte
// Store-Clients weiterhin über neue Apps informiert werden.
const NEW_APP_TOPIC = "app_updates";

/**
 * FCM-Themen dürfen keine beliebigen Paketnamen enthalten. Die Base64url-
 * Codierung ist verlustfrei, topicsicher und wird identisch in der Android-App
 * erzeugt. Ein Topic beschreibt nur die Relevanz einer Update-Meldung – es ist
 * keine Zugriffsgrenze für eingeschränkte Apps.
 */
const updateTopicFor = (packageName) => {
  const normalized = String(packageName || "").trim();
  if (!normalized) return null;
  return `app_update_${Buffer.from(normalized, "utf8").toString("base64url")}`;
};

module.exports = { NEW_APP_TOPIC, updateTopicFor };
