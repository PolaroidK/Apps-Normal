package de.solvex.instasave.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import de.solvex.instasave.R;
import java.util.Locale;
import java.util.function.Consumer;

/** Formatfüllende lokale Wiedergabe mit dauerhaft erreichbaren, stabilen Bedienelementen. */
@android.annotation.SuppressLint("ViewConstructor")
public final class InlineVideoPlayer extends LinearLayout {
  private final AspectFrame stage;
  private final ImageView poster;
  private final ImageButton overlay;
  private final ProgressBar loading;
  private final LinearLayout controls;
  private final ImageButton toggle;
  private final SeekBar seek;
  private final TextView clock;
  private final TextView error;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Consumer<InlineVideoPlayer> activate;
  private Uri uri;
  private VideoView video;
  private MediaPlayer media;
  private int position;
  private int duration;
  private boolean dragging;
  private boolean isVideo;
  private boolean wantsPlayback;
  private boolean knownAspect;
  private final Runnable update =
      new Runnable() {
        public void run() {
          if (video == null || !wantsPlayback) return;
          if (!dragging) {
            position = video.getCurrentPosition();
            seek.setProgress(position);
          }
          updateClock();
          handler.postDelayed(this, 300);
        }
      };

  public InlineVideoPlayer(Context context, Consumer<InlineVideoPlayer> activate) {
    super(context);
    this.activate = activate;
    setOrientation(VERTICAL);
    FrameLayout viewport = new FrameLayout(context);
    addView(viewport, new LayoutParams(-1, 0, 1));
    stage = new AspectFrame(context, 9f / 16f);
    stage.setBackground(Ui.surface(context, Ui.SURFACE, 16));
    stage.setClipToOutline(true);
    viewport.addView(stage, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    poster = new ImageView(context);
    poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
    poster.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    stage.addView(poster, new FrameLayout.LayoutParams(-1, -1));
    loading = new ProgressBar(context);
    loading.setVisibility(GONE);
    stage.addView(
        loading,
        new FrameLayout.LayoutParams(Ui.dp(context, 28), Ui.dp(context, 28), Gravity.CENTER));
    overlay = Ui.iconButton(context, R.drawable.ic_play, R.string.play_video);
    overlay.setImageTintList(ColorStateList.valueOf(Ui.TEXT));
    overlay.setBackground(Ui.ripple(context, 0xCC21172B, 32));
    stage.addView(
        overlay,
        new FrameLayout.LayoutParams(Ui.dp(context, 60), Ui.dp(context, 60), Gravity.CENTER));
    overlay.setOnClickListener(v -> play());
    controls = Ui.row(context);
    controls.setGravity(Gravity.CENTER_VERTICAL);
    controls.setPadding(0, Ui.dp(context, 10), 0, 0);
    toggle = Ui.iconButton(context, R.drawable.ic_play, R.string.play_video);
    toggle.setId(R.id.player_toggle);
    toggle.setImageTintList(ColorStateList.valueOf(Ui.TEXT));
    controls.addView(toggle, new LayoutParams(Ui.dp(context, 48), Ui.dp(context, 48)));
    toggle.setOnClickListener(v -> {
      if (wantsPlayback) pausePlayback();
      else play();
    });
    seek = new SeekBar(context);
    seek.setId(R.id.player_seek);
    seek.setContentDescription(context.getString(R.string.video_position));
    controls.addView(seek, new LayoutParams(0, Ui.dp(context, 48), 1));
    clock = Ui.text(context, "", 11, Ui.MUTED, false);
    clock.setId(R.id.player_clock);
    controls.addView(clock);
    addView(controls);
    controls.setVisibility(GONE);
    seek.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar bar, int value, boolean user) {
            if (user) {
              position = value;
              updateClock();
            }
          }

          public void onStartTrackingTouch(SeekBar bar) {
            dragging = true;
          }

          public void onStopTrackingTouch(SeekBar bar) {
            if (media != null) media.seekTo(position, MediaPlayer.SEEK_CLOSEST);
            dragging = false;
          }
        });
    error = Ui.text(context, context.getString(R.string.playback_error), 13, Ui.MUTED, false);
    error.setVisibility(GONE);
    addView(error, Ui.block(context, 8));
  }

  public void bind(Uri uri, boolean isVideo) {
    this.uri = uri;
    this.isVideo = isVideo;
    overlay.setVisibility(isVideo ? VISIBLE : GONE);
    controls.setVisibility(isVideo ? VISIBLE : GONE);
    updateClock();
  }

  public void preview(MediaPreviewLoader.Preview preview) {
    if (preview.image() != null) poster.setImageBitmap(preview.image());
    if (preview.width() > 0 && preview.height() > 0) {
      stage.setAspect((float) preview.width() / preview.height());
      knownAspect = true;
    }
    duration = (int) Math.min(Integer.MAX_VALUE, preview.durationMs());
    seek.setMax(Math.max(1, duration));
    updateClock();
  }

  public void play() {
    if (uri == null || !isVideo) return;
    activate.accept(this);
    wantsPlayback = true;
    error.setVisibility(GONE);
    overlay.setVisibility(GONE);
    showToggle();
    if (video != null) {
      if (position >= duration && media != null) {
        position = 0;
        media.seekTo(0, MediaPlayer.SEEK_CLOSEST);
      }
      video.start();
      startUpdates();
      return;
    }
    loading.setVisibility(VISIBLE);
    VideoView candidate = new VideoView(getContext());
    video = candidate;
    candidate.setAudioFocusRequest(AudioManager.AUDIOFOCUS_GAIN);
    candidate.setFocusable(false);
    candidate.setFocusableInTouchMode(false);
    stage.addView(candidate, 0, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    candidate.setOnPreparedListener(player -> {
      if (video != candidate) return;
      media = player;
      duration = player.getDuration();
      seek.setMax(Math.max(1, duration));
      if (!knownAspect && player.getVideoWidth() > 0 && player.getVideoHeight() > 0)
        stage.setAspect((float) player.getVideoWidth() / player.getVideoHeight());
      if (position >= duration) position = 0;
      if (position > 0) player.seekTo(position, MediaPlayer.SEEK_CLOSEST);
      if (wantsPlayback) {
        candidate.start();
        startUpdates();
      } else {
        loading.setVisibility(GONE);
        overlay.setVisibility(VISIBLE);
      }
      updateClock();
      android.util.Log.i("InstaSaveMedia", "Player bereit · Dauer " + duration + " ms");
    });
    candidate.setOnInfoListener((player, what, extra) -> {
      if (video != candidate) return false;
      if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
        poster.setVisibility(GONE);
        loading.setVisibility(GONE);
        android.util.Log.i("InstaSaveMedia", "Erstes Videobild dargestellt");
      }
      return false;
    });
    candidate.setOnCompletionListener(player -> {
      if (video != candidate) return;
      wantsPlayback = false;
      handler.removeCallbacks(update);
      position = duration;
      seek.setProgress(position);
      showToggle();
      updateClock();
    });
    candidate.setOnErrorListener((player, what, extra) -> {
      if (video == candidate) {
        stop();
        error.setVisibility(VISIBLE);
        android.util.Log.w("InstaSaveMedia", "Playerfehler " + what + "/" + extra);
      }
      return true;
    });
    try {
      candidate.setVideoURI(uri);
    } catch (RuntimeException failure) {
      stop();
      error.setVisibility(VISIBLE);
    }
  }

  private void startUpdates() {
    handler.removeCallbacks(update);
    handler.post(update);
  }

  private void pausePlayback() {
    wantsPlayback = false;
    handler.removeCallbacks(update);
    if (video != null) {
      video.pause();
      position = video.getCurrentPosition();
      seek.setProgress(position);
    }
    loading.setVisibility(GONE);
    showToggle();
    updateClock();
  }

  private void showToggle() {
    toggle.setImageResource(wantsPlayback ? R.drawable.ic_pause : R.drawable.ic_play);
    toggle.setContentDescription(
        getContext().getString(wantsPlayback ? R.string.pause_video : R.string.play_video));
  }

  public void stop() {
    handler.removeCallbacks(update);
    wantsPlayback = false;
    media = null;
    if (video != null) {
      try {
        position = video.getCurrentPosition();
        video.stopPlayback();
      } catch (RuntimeException ignored) {
      }
      stage.removeView(video);
      video = null;
    }
    poster.setVisibility(VISIBLE);
    loading.setVisibility(GONE);
    overlay.setVisibility(uri != null && isVideo ? VISIBLE : GONE);
    showToggle();
    updateClock();
  }

  public void clear() {
    stop();
    uri = null;
    isVideo = false;
    position = 0;
    duration = 0;
    knownAspect = false;
    poster.setImageDrawable(null);
    stage.setAspect(9f / 16f);
    overlay.setVisibility(GONE);
    controls.setVisibility(GONE);
    error.setVisibility(GONE);
    seek.setProgress(0);
    updateClock();
  }

  private void updateClock() {
    String value = getContext().getString(R.string.player_clock, time(position), time(duration));
    if (!TextUtils.equals(clock.getText(), value)) clock.setText(value);
  }

  static String time(long millis) {
    long seconds = Math.max(0, millis / 1000);
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
  }
}
