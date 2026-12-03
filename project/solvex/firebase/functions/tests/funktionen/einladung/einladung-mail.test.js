const { test } = require("node:test");
const assert = require("node:assert/strict");
const { sendInvitationMail } = require("../../../invitationMail");

const apk = Buffer.from("PK\u0003\u0004phone-apk");
const release = {
  apkUrl: "https://firebasestorage.googleapis.com/v0/b/solvex.test/o/apks%2Fphone.apk?alt=media",
  wearApkUrl: "https://example.test/watch.apk",
};
const makeBucket = (size = apk.length) => ({
  name: "solvex.test",
  file(path, options) {
    assert.equal(path, "apks/phone.apk");
    return {
      getMetadata: async () => [{ size, generation: "123" }],
      download: async () => {
        assert.equal(options.generation, "123");
        return [apk];
      },
    };
  },
});
const message = () => ({
  bucket: makeBucket(), release, email: "invited@example.test", displayName: "Test",
  invitationUrl: "https://example.test/einladung/id#token=test", password: "test-only",
});

test("Einladung enthält Link und echte Handy-APK mit festem Dateinamen", async () => {
  let closed = false;
  await sendInvitationMail(message(), (config) => {
    assert.equal(config.host, "smtp.mail.de");
    assert.equal(config.port, 465);
    assert.equal(config.secure, true);
    return {
      sendMail: async (mail) => {
        assert.equal(mail.to, "invited@example.test");
        assert.equal(mail.from.address, "solvex@mail.de");
        assert.ok(mail.text.includes(message().invitationUrl));
        assert.ok(!mail.text.includes(release.wearApkUrl));
        assert.equal(mail.attachments.length, 1);
        assert.equal(mail.attachments[0].filename, "solvex.apk");
        assert.deepEqual(mail.attachments[0].content, apk);
        return { accepted: [mail.to] };
      },
      close: () => { closed = true; },
    };
  });
  assert.ok(closed);
});

test("SMTP-Ablehnung wird nicht als Erfolg gewertet und Verbindung geschlossen", async () => {
  let closed = false;
  await assert.rejects(sendInvitationMail(message(), () => ({
    sendMail: async () => ({ accepted: [] }),
    close: () => { closed = true; },
  })), /recipient-not-accepted/);
  assert.ok(closed);
});

test("fehlendes Passwort, zu große APK und fremde oder geschützte Quellen werden abgewiesen", async () => {
  const noTransport = () => { assert.fail("Kein SMTP-Aufruf erwartet"); };
  await assert.rejects(sendInvitationMail({ ...message(), password: "" }, noTransport), /smtp-not-configured/);
  await assert.rejects(sendInvitationMail({ ...message(), bucket: makeBucket(21 * 1024 * 1024) }, noTransport), /apk-too-large/);
  for (const apkUrl of [
    "http://localhost/apks/phone.apk",
    release.apkUrl.replace("solvex.test", "foreign.test"),
    release.apkUrl.replace("apks%2Fphone.apk", "restricted%2Fsecret%2Fphone.apk"),
  ]) {
    await assert.rejects(sendInvitationMail({ ...message(), release: { apkUrl } }, noTransport), /invalid-apk/);
  }
});

test("Downloadfehler verhindern den Versand einer Mail ohne APK", async () => {
  const bucket = makeBucket();
  bucket.file = () => ({ getMetadata: async () => { throw new Error("missing-apk"); } });
  await assert.rejects(sendInvitationMail({ ...message(), bucket }, () => {
    assert.fail("Kein Versand ohne APK");
  }), /missing-apk/);
});
