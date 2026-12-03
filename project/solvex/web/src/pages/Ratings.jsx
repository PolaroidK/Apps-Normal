import React, { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Box,
  Chip,
  CircularProgress,
  Paper,
  Rating,
  Stack,
  Typography,
} from '@mui/material';
import { subscribeToApps, subscribeToRatings } from '../services/firebaseService';
import { RateReviewRounded as RateReviewRoundedIcon } from '@mui/icons-material';
import PageHeader from '../components/PageHeader';

const formatDateTime = (value) => {
  const date = value?.toDate?.() || (value ? new Date(value) : null);
  if (!date || Number.isNaN(date.getTime())) return 'Ohne Datum';
  return new Intl.DateTimeFormat('de-DE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
};

const byUpdatedAtDesc = (a, b) => {
  const aTime = a.updatedAt?.toMillis?.() || 0;
  const bTime = b.updatedAt?.toMillis?.() || 0;
  return bTime - aTime;
};

const getAverage = (ratings) => {
  const validRatings = ratings
    .map((item) => Number(item.rating))
    .filter((rating) => Number.isFinite(rating) && rating >= 1 && rating <= 5);

  if (!validRatings.length) return 0;
  return validRatings.reduce((sum, rating) => sum + rating, 0) / validRatings.length;
};

const RatingsPage = () => {
  const [apps, setApps] = useState([]);
  const [ratings, setRatings] = useState([]);
  const [loadingApps, setLoadingApps] = useState(true);
  const [loadingRatings, setLoadingRatings] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const unsubscribeApps = subscribeToApps((data) => {
      setApps(data);
      setLoadingApps(false);
    }, (err) => {
      setError(err?.message || 'Apps konnten nicht geladen werden.');
      setLoadingApps(false);
    });

    const unsubscribeRatings = subscribeToRatings((data) => {
      setRatings(data);
      setLoadingRatings(false);
    }, (err) => {
      setError(err?.message || 'Bewertungen konnten nicht geladen werden.');
      setLoadingRatings(false);
    });

    return () => {
      unsubscribeApps();
      unsubscribeRatings();
    };
  }, []);

  const appsById = useMemo(() => {
    return apps.reduce((map, app) => {
      map[app.id] = app;
      return map;
    }, {});
  }, [apps]);

  const appSummaries = useMemo(() => {
    return apps
      .map((app) => {
        const appRatings = ratings.filter((rating) => rating.appId === app.id);
        return {
          app,
          ratingCount: appRatings.length,
          average: getAverage(appRatings),
          feedbackCount: appRatings.filter((rating) => (rating.improvementText || '').trim()).length,
        };
      })
      .filter((summary) => summary.ratingCount > 0)
      .sort((a, b) => b.ratingCount - a.ratingCount || b.average - a.average);
  }, [apps, ratings]);

  const sortedRatings = useMemo(() => {
    return [...ratings].sort(byUpdatedAtDesc);
  }, [ratings]);

  const loading = loadingApps || loadingRatings;
  const totalAverage = getAverage(ratings);
  const feedbackCount = ratings.filter((rating) => (rating.improvementText || '').trim()).length;

  if (loading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}>
        <CircularProgress />
      </Box>
    );
  }

  return (
    <Box>
      <PageHeader
        title="Bewertungen"
        description="Rückmeldungen aus der Handy-App auswerten und Verbesserungsvorschläge prüfen."
        icon={<RateReviewRoundedIcon />}
      />

      {error && (
        <Alert severity="error" sx={{ mb: 2, borderRadius: '8px' }}>
          {error}
        </Alert>
      )}

      <Paper elevation={0} sx={{ borderRadius: 2, overflow: 'hidden' }}>
        <Stack
          direction={{ xs: 'column', md: 'row' }}
          divider={<Box sx={{ width: { xs: '100%', md: '1px' }, height: { xs: '1px', md: 42 }, bgcolor: 'divider' }} />}
          sx={{ px: 2, py: 1.5, bgcolor: (theme) => theme.palette.primary.main + '06' }}
        >
          <Metric label="Bewertungen" value={ratings.length} />
          <Metric label="Durchschnitt" value={ratings.length ? totalAverage.toFixed(1) : '-'} detail={ratings.length ? 'von 5' : 'ohne Daten'} />
          <Metric label="Vorschläge" value={feedbackCount} />
        </Stack>

        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: { xs: '1fr', xl: '360px 1fr' },
            borderTop: '1px solid',
            borderColor: 'divider',
          }}
        >
          <Box sx={{ p: 2, borderRight: { xl: '1px solid' }, borderBottom: { xs: '1px solid', xl: 0 }, borderColor: 'divider' }}>
            <Typography sx={{ fontWeight: 900, mb: 0.5 }}>
              Apps
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
              Bewertete Store-Einträge im Überblick.
            </Typography>
            {appSummaries.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                Noch keine App wurde bewertet.
              </Typography>
            ) : (
              <Stack>
                {appSummaries.map(({ app, ratingCount, average, feedbackCount }) => (
                  <Box
                    key={app.id}
                    sx={{
                      py: 1.25,
                      borderBottom: '1px solid',
                      borderColor: 'divider',
                      '&:last-of-type': { borderBottom: 0 },
                    }}
                  >
                    <Stack direction="row" spacing={1.25} alignItems="center">
                      <Box
                        component="img"
                        src={app.iconUrl || '/solvex-icon.png?v=8'}
                        alt=""
                        sx={{ width: 38, height: 38, borderRadius: '8px', objectFit: 'cover', border: '1px solid', borderColor: 'divider' }}
                      />
                      <Box sx={{ minWidth: 0, flex: 1 }}>
                        <Typography noWrap sx={{ fontWeight: 900 }}>{app.appName || 'Unbenannte App'}</Typography>
                        <Stack direction="row" spacing={1} alignItems="center">
                          <Rating value={average} precision={0.1} size="small" readOnly />
                          <Typography variant="caption" color="text.secondary">
                            {average.toFixed(1)}
                          </Typography>
                        </Stack>
                      </Box>
                    </Stack>
                    <Stack direction="row" spacing={1} sx={{ mt: 0.85 }}>
                      <Chip size="small" label={`${ratingCount} Bewertungen`} sx={{ borderRadius: '6px' }} />
                      <Chip size="small" label={`${feedbackCount} Texte`} sx={{ borderRadius: '6px' }} />
                    </Stack>
                  </Box>
                ))}
              </Stack>
            )}
          </Box>

          <Box sx={{ p: 2 }}>
            <Typography sx={{ fontWeight: 900, mb: 0.5 }}>
              Rückmeldungen
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
              Neueste Bewertungen und Verbesserungsvorschläge.
            </Typography>
            {sortedRatings.length === 0 ? (
              <Box sx={{ py: 4, textAlign: 'center' }}>
                <Typography sx={{ fontWeight: 900 }}>Noch keine Bewertungen vorhanden</Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                  Sobald Nutzer in der Handy-App eine Bewertung absenden, erscheint sie hier.
                </Typography>
              </Box>
            ) : (
              <Stack>
                {sortedRatings.map((rating) => {
                const app = appsById[rating.appId] || {};
                const improvementText = (rating.improvementText || '').trim();
                const displayName = (rating.displayName || '').trim();
                const email = (rating.email || '').trim();

                return (
                  <Box
                    key={`${rating.appId}-${rating.id}`}
                    sx={{
                      py: 1.5,
                      borderBottom: '1px solid',
                      borderColor: 'divider',
                      '&:last-of-type': { borderBottom: 0 },
                    }}
                  >
                    <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} alignItems={{ xs: 'flex-start', md: 'center' }}>
                      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.25, minWidth: 240 }}>
                        <Box
                          component="img"
                          src={app.iconUrl || '/solvex-icon.png?v=8'}
                          alt=""
                          sx={{ width: 44, height: 44, borderRadius: '8px', objectFit: 'cover', border: '1px solid', borderColor: 'divider' }}
                        />
                        <Box sx={{ minWidth: 0 }}>
                          <Typography noWrap sx={{ fontWeight: 900 }}>{app.appName || 'Unbekannte App'}</Typography>
                          <Typography variant="caption" color="text.secondary">
                            {formatDateTime(rating.updatedAt)}
                          </Typography>
                        </Box>
                      </Box>
                      <Box sx={{ flex: 1 }}>
                        <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 0.75 }}>
                          <Rating value={Number(rating.rating) || 0} readOnly size="small" />
                          <Typography variant="body2" sx={{ fontWeight: 900 }}>
                            {Number(rating.rating) || 0}/5
                          </Typography>
                        </Stack>
                        <Typography variant="body2" color={improvementText ? 'text.primary' : 'text.secondary'}>
                          {improvementText || 'Kein Verbesserungsvorschlag angegeben.'}
                        </Typography>
                      </Box>
                      <Box sx={{ minWidth: 180 }}>
                        <Typography variant="caption" color="text.secondary" sx={{ fontWeight: 800 }}>
                          Kontakt
                        </Typography>
                        <Typography variant="body2" sx={{ fontWeight: 800 }}>
                          {displayName || 'Ohne Namen'}
                        </Typography>
                        {email && (
                          <Typography variant="caption" color="text.secondary">
                            {email}
                          </Typography>
                        )}
                      </Box>
                    </Stack>
                  </Box>
                );
                })}
              </Stack>
            )}
          </Box>
        </Box>
      </Paper>
    </Box>
  );
};

const Metric = ({ label, value, detail }) => (
  <Box sx={{ flex: 1, minWidth: 0, px: { xs: 0, md: 1.5 }, py: { xs: 0.75, md: 0 } }}>
    <Typography variant="caption" color="text.secondary" sx={{ fontWeight: 850 }}>
      {label}
    </Typography>
    <Stack direction="row" spacing={0.75} alignItems="baseline">
      <Typography sx={{ fontSize: '1.35rem', lineHeight: 1.1, fontWeight: 950 }}>
        {value}
      </Typography>
      {detail && (
        <Typography variant="caption" color="text.secondary">
          {detail}
        </Typography>
      )}
    </Stack>
  </Box>
);

export default RatingsPage;
