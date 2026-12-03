const nodemailer = require("nodemailer");

const SENDER = "solvex@mail.de";
const MAX_APK_BYTES = 20 * 1024 * 1024;

// Anhänge ausschließlich aus dem eigenen öffentlichen APK-Ordner beziehen.
// Weder fremde URLs abrufen noch eine Wear-APK aus dem Eintrag auswählen.
const loadPhoneApk = async (bucket, release) => {
  const url = new URL(release.apkUrl);
  const match = /^\/v0\/b\/([^/]+)\/o\/([^/]+)$/.exec(url.pathname);
  if (url.protocol !== "https:" || url.hostname !== "firebasestorage.googleapis.com" ||
      !match || decodeURIComponent(match[1]) !== bucket.name) {
    throw new Error("invalid-apk-source");
  }
  const path = decodeURIComponent(match[2]);
  if (!/^apks\/[^/]+\.apk$/i.test(path)) throw new Error("invalid-apk-path");
  const [metadata] = await bucket.file(path).getMetadata();
  const size = Number(metadata.size);
  if (!Number.isFinite(size) || size <= 0 || size > MAX_APK_BYTES) {
    throw new Error("apk-too-large-or-empty");
  }
  // Die geprüfte Generation herunterladen, auch wenn zeitgleich ein Update erfolgt.
  const [content] = await bucket.file(path, { generation: metadata.generation }).download();
  if (content.length !== size) throw new Error("apk-size-mismatch");
  return content;
};

const sendInvitationMail = async ({ bucket, release, email, displayName, invitationUrl, password },
  createTransport = nodemailer.createTransport) => {
  if (!password) throw new Error("smtp-not-configured");
  const content = await loadPhoneApk(bucket, release);
  const transport = createTransport({
    host: "smtp.mail.de",
    port: 465,
    secure: true,
    auth: { user: SENDER, pass: password },
    connectionTimeout: 10000,
    greetingTimeout: 10000,
    socketTimeout: 30000,
    disableFileAccess: true,
    disableUrlAccess: true,
  });
  try {
    const result = await transport.sendMail({
      from: { name: "Solvex", address: SENDER },
      to: email,
      subject: "Deine Einladung zu Solvex",
      text: [
        displayName ? `Hallo ${displayName},` : "Hallo,",
        "du wurdest zu Solvex eingeladen. Lege über diesen Link dein Passwort fest:",
        invitationUrl,
        "Die Handy-App liegt als solvex.apk im Anhang. Installiere sie auf deinem Android-Handy und melde dich mit deiner E-Mail-Adresse und dem gewählten Passwort an.",
        `Falls dein Mailprogramm den Anhang ausblendet, findest du die App auch nach der Registrierung oder hier: ${release.apkUrl}`,
        "Viele Grüße\nSolvex",
      ].join("\n\n"),
      attachments: [{ filename: "solvex.apk", content, contentType: "application/vnd.android.package-archive" }],
    });
    if (!result.accepted?.includes(email)) throw new Error("recipient-not-accepted");
  } finally {
    transport.close();
  }
};

module.exports = { sendInvitationMail };
