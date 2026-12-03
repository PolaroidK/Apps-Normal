const { test } = require('node:test');
const assert = require('node:assert/strict');
const net = require('node:net');
const nodemailer = require('nodemailer');
const { sendInvitationMail } = require('../../../invitationMail');

const withSmtp = async (rejectRecipient, check) => {
  let message = '';
  const sockets = new Set();
  const server = net.createServer(socket => {
    sockets.add(socket);
    socket.on('close', () => sockets.delete(socket));
    socket.write('220 localhost Solvex-Test\r\n');
    let buffer = '';
    let dataMode = false;
    socket.on('data', chunk => {
      buffer += chunk.toString();
      let end;
      while ((end = buffer.indexOf('\r\n')) !== -1) {
        const line = buffer.slice(0, end);
        buffer = buffer.slice(end + 2);
        if (dataMode) {
          if (line === '.') { dataMode = false; socket.write('250 Nachricht lokal angenommen\r\n'); }
          else message += line.replace(/^\.\./, '.') + '\r\n';
        } else if (/^EHLO|^HELO/.test(line)) socket.write('250 localhost\r\n');
        else if (/^RCPT/.test(line)) socket.write(rejectRecipient ? '550 Empfänger abgelehnt\r\n' : '250 OK\r\n');
        else if (line === 'DATA') { dataMode = true; socket.write('354 Daten senden\r\n'); }
        else if (line === 'QUIT') { socket.end('221 Ende\r\n'); }
        else socket.write('250 OK\r\n');
      }
    });
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  try {
    await check(config => nodemailer.createTransport({ ...config, host: '127.0.0.1', port: server.address().port, secure: false, ignoreTLS: true, auth: undefined }), () => message);
  } finally {
    for (const socket of sockets) socket.destroy();
    await new Promise(resolve => server.close(resolve));
  }
};

const apk = Buffer.from('PK\x03\x04echter-Anhang');
const input = {
  bucket: { name: 'test.local', file: () => ({ getMetadata: async () => [{ size: apk.length, generation: '1' }], download: async () => [apk] }) },
  release: { apkUrl: 'https://firebasestorage.googleapis.com/v0/b/test.local/o/apks%2Fphone.apk?alt=media' },
  email: 'eingeladen@example.test', displayName: 'Jörg', password: 'nur-test', invitationUrl: 'https://example.test/einladung/test#token=lokal',
};

test('Nodemailer 10 sendet Einladung und unveränderte APK über echten lokalen SMTP-Dialog', async () => {
  await withSmtp(false, async (transport, message) => {
    await sendInvitationMail(input, transport);
    assert.match(message(), /filename=solvex\.apk/);
    assert.match(message(), /application\/vnd\.android\.package-archive/);
    assert.ok(message().includes(apk.toString('base64')));
    assert.match(message(), /eingeladen@example\.test/);
  });
});

test('Eine echte SMTP-Ablehnung wird auch mit dem aktualisierten Mailer als Fehler gemeldet', async () => {
  await withSmtp(true, async transport => {
    await assert.rejects(sendInvitationMail(input, transport));
  });
});
