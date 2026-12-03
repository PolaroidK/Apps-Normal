import React from 'react';
import { Box, Button, Container, Paper, Typography } from '@mui/material';
import { Link as RouterLink } from 'react-router-dom';

const LEGAL_CONTENT = {
  '/impressum': {
    eyebrow: 'Rechtliches',
    title: 'Impressum',
    sections: [
      ['Angaben gemäß § 5 DDG', 'Benjamin Alexander Klewer\nRoedernallee 121\n13437 Berlin'],
      ['Kontakt', 'E-Mail: solvex@mail.de'],
    ],
  },
  '/datenschutz': {
    eyebrow: 'Rechtliches',
    title: 'Datenschutz',
    sections: [
      ['Datenschutz auf einen Blick', 'Die folgenden Hinweise geben einen einfachen Überblick darüber, was mit Ihren personenbezogenen Daten passiert, wenn Sie Solvex nutzen. Personenbezogene Daten sind alle Daten, mit denen Sie persönlich identifiziert werden können.'],
      ['Hosting', 'Wir hosten die Inhalte von Solvex bei Google Firebase (Google Germany GmbH). Das externe Hosting erfolgt zum Zwecke der Vertragserfüllung gegenüber unseren Nutzern (Art. 6 Abs. 1 lit. b DSGVO) und im Interesse einer sicheren, schnellen und effizienten Bereitstellung unseres Online-Angebots.'],
      ['Verantwortliche Stelle', 'Benjamin Alexander Klewer\nRoedernallee 121\n13437 Berlin\nE-Mail: solvex@mail.de\n\nVerantwortliche Stelle ist die natürliche oder juristische Person, die allein oder gemeinsam mit anderen über die Zwecke und Mittel der Verarbeitung von personenbezogenen Daten entscheidet.'],
      ['Widerruf Ihrer Einwilligung', 'Viele Datenverarbeitungsvorgänge sind nur mit Ihrer ausdrücklichen Einwilligung möglich. Sie können eine bereits erteilte Einwilligung jederzeit widerrufen. Die Rechtmäßigkeit der bis zum Widerruf erfolgten Datenverarbeitung bleibt vom Widerruf unberührt.'],
      ['Widerspruchsrecht', 'WENN DIE DATENVERARBEITUNG AUF GRUNDLAGE VON ART. 6 ABS. 1 LIT. E ODER F DSGVO ERFOLGT, HABEN SIE JEDERZEIT DAS RECHT, GEGEN DIE VERARBEITUNG IHRER PERSONENBEZOGENEN DATEN WIDERSPRUCH EINZULEGEN.'],
      ['Ihre Rechte', 'Sie haben jederzeit das Recht auf unentgeltliche Auskunft über Herkunft, Empfänger und Zweck Ihrer gespeicherten personenbezogenen Daten. Sie haben außerdem ein Recht auf Berichtigung, Sperrung oder Löschung dieser Daten.'],
      ['Datenerfassung', 'Wenn Sie uns per E-Mail oder Kontaktformular Anfragen zukommen lassen, werden Ihre Angaben inklusive der von Ihnen dort angegebenen Kontaktdaten zwecks Bearbeitung der Anfrage und für den Fall von Anschlussfragen bei uns gespeichert.'],
      ['Speicherdauer', 'Soweit keine speziellere Speicherdauer genannt wurde, verbleiben Ihre personenbezogenen Daten bei uns, bis der Zweck für die Datenverarbeitung entfällt oder Sie Ihr Recht auf Löschung geltend machen.'],
    ],
  },
};

export default function Legal({ page }) {
  const content = LEGAL_CONTENT[page] || LEGAL_CONTENT['/impressum'];

  return (
    <Box sx={{ minHeight: '100vh', py: { xs: 3, md: 5 }, bgcolor: 'background.default' }}>
      <Container maxWidth="md">
        <Paper elevation={0} sx={{ p: { xs: 3, md: 5 }, borderRadius: 2, border: '1px solid', borderColor: 'divider' }}>
          <Typography variant="overline" color="primary" sx={{ fontWeight: 900, letterSpacing: 1.2 }}>
            {content.eyebrow}
          </Typography>
          <Typography variant="h3" component="h1" sx={{ mt: 1, mb: 3, fontWeight: 900 }}>
            {content.title}
          </Typography>
          {content.sections.map(([title, text]) => (
            <Box key={title} component="section" sx={{ py: 2.25, borderTop: '1px solid', borderColor: 'divider' }}>
              <Typography variant="h6" component="h2" sx={{ mb: 1, fontWeight: 850 }}>
                {title}
              </Typography>
              {text.split('\n').map((line) => (
                <Typography key={line} sx={{ mb: 0.6, color: 'text.secondary' }}>
                  {line}
                </Typography>
              ))}
            </Box>
          ))}
          <Box sx={{ mt: 4, pt: 3, borderTop: '2px solid', borderColor: 'primary.light', textAlign: 'center' }}>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2, fontStyle: 'italic' }}>
              Diese Informationen sind Teil des Solvex Appstores.
            </Typography>
            <Button
              variant="outlined"
              onClick={() => window.close()}
              sx={{
                px: 4,
                fontWeight: 800,
                textTransform: 'none'
              }}
            >
              Fenster schließen & zurück zur App
            </Button>
          </Box>
        </Paper>
      </Container>
    </Box>
  );
}
