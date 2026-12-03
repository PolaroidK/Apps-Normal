const ApkParser = require('app-info-parser/src/apk');

// Das Dashboard importiert ausschließlich APKs. Der bestehende Parser-Vertrag
// einschließlich parser.unzip bleibt für die Store-Assets erhalten.
module.exports = class AppInfoParser {
  constructor(file) {
    if (!file?.name || !file.name.toLowerCase().endsWith('.apk')) {
      throw new Error('Bitte eine APK-Datei auswählen.');
    }
    this.file = file;
    this.parser = new ApkParser(file);
  }

  parse() {
    return this.parser.parse();
  }
};
