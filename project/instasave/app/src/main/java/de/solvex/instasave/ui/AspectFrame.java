package de.solvex.instasave.ui;

import android.content.Context;
import android.widget.FrameLayout;

/** Hält das Medienformat ein und passt es vollständig in den verfügbaren Bereich ein. */
@android.annotation.SuppressLint("ViewConstructor")
final class AspectFrame extends FrameLayout {
  private float aspect;

  AspectFrame(Context context, float aspect) {
    super(context);
    this.aspect = aspect;
  }

  void setAspect(float value) {
    if (!Float.isFinite(value) || value <= 0) return;
    float next = Math.max(0.2f, Math.min(5f, value));
    if (Math.abs(aspect - next) > 0.001f) {
      aspect = next;
      requestLayout();
    }
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec);
    int height = Math.max(1, Math.round(width / aspect));
    if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED
        && height > MeasureSpec.getSize(heightSpec)) {
      height = MeasureSpec.getSize(heightSpec);
      width = Math.max(1, Math.round(height * aspect));
    }
    super.onMeasure(
        MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
  }
}
