package de.solvex.instasave.testing;

import android.graphics.*;
import android.media.*;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

/** Ausschließlich künstliche Medien für den isolierten Emulator, ohne fremde Bilder oder Konten. */
final class SyntheticMedia {
  static Bitmap landscape(boolean botanical) {
    Bitmap image = Bitmap.createBitmap(720, 1080, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(image);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setShader(
        new LinearGradient(
            0,
            0,
            720,
            1080,
            new int[] {Color.rgb(71, 60, 109), Color.rgb(235, 147, 147), Color.rgb(246, 208, 158)},
            null,
            Shader.TileMode.CLAMP));
    canvas.drawRect(0, 0, 720, 1080, paint);
    paint.setShader(null);
    paint.setColor(Color.rgb(255, 224, 168));
    canvas.drawCircle(504, 293, 111, paint);
    mountain(
        canvas,
        paint,
        new float[] {-50, 640, 190, 360, 420, 670, 610, 500, 780, 680},
        Color.rgb(117, 94, 137));
    mountain(
        canvas,
        paint,
        new float[] {-50, 745, 200, 635, 440, 760, 720, 600, 790, 760},
        Color.rgb(65, 79, 112));
    paint.setColor(Color.rgb(58, 103, 123));
    canvas.drawRect(0, 760, 720, 1080, paint);
    paint.setStrokeWidth(3);
    for (int i = 0; i < 14; i++) {
      paint.setColor(Color.argb(100 - i * 5, 255, 222, 178));
      canvas.drawLine(370 - i * 12, 793 + i * 17, 610 + i * 3, 793 + i * 17, paint);
    }
    if (botanical) {
      paint.setColor(Color.rgb(29, 60, 66));
      paint.setStrokeWidth(15);
      canvas.drawLine(180, 1120, 360, 350, paint);
      for (int i = 0; i < 7; i++) {
        float y = 490 + i * 76, x = 326 - i * 17;
        canvas.save();
        canvas.rotate(i % 2 == 0 ? -32 : 32, x, y);
        canvas.drawOval(x - 115, y - 37, x + 115, y + 37, paint);
        canvas.restore();
      }
    }
    return image;
  }

  private static void mountain(Canvas canvas, Paint paint, float[] points, int color) {
    Path path = new Path();
    path.moveTo(points[0], points[1]);
    for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
    path.lineTo(800, 1080);
    path.lineTo(-50, 1080);
    path.close();
    paint.setColor(color);
    canvas.drawPath(path, paint);
  }

  static void photo(File file, boolean botanical) throws Exception {
    Bitmap image = landscape(botanical);
    try (FileOutputStream output = new FileOutputStream(file)) {
      if (!image.compress(Bitmap.CompressFormat.PNG, 100, output))
        throw new Exception("PNG fehlgeschlagen");
    } finally {
      image.recycle();
    }
  }

  static void video(File file, boolean horizontal) throws Exception {
    int width = horizontal ? 640 : 360, height = horizontal ? 360 : 640, frames = 36, fps = 6;
    Bitmap original = landscape(false);
    float aspect = (float) width / height;
    int cropWidth = Math.min(original.getWidth(), Math.round(original.getHeight() * aspect));
    int cropHeight = Math.min(original.getHeight(), Math.round(original.getWidth() / aspect));
    Bitmap crop =
        Bitmap.createBitmap(
            original,
            (original.getWidth() - cropWidth) / 2,
            (original.getHeight() - cropHeight) / 2,
            cropWidth,
            cropHeight);
    Bitmap image = Bitmap.createScaledBitmap(crop, width, height, true);
    if (crop != original) crop.recycle();
    original.recycle();
    int[] pixels = new int[width * height];
    image.getPixels(pixels, 0, width, 0, 0, width, height);
    image.recycle();
    byte[][] planes = {
      new byte[width * height], new byte[width * height / 4], new byte[width * height / 4]
    };
    for (int y = 0; y < height; y++)
      for (int x = 0; x < width; x++) {
        int pixel = pixels[y * width + x],
            r = Color.red(pixel),
            g = Color.green(pixel),
            b = Color.blue(pixel);
        planes[0][y * width + x] = (byte) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16);
        if ((x & 1) == 0 && (y & 1) == 0) {
          int index = y / 2 * (width / 2) + x / 2;
          planes[1][index] = (byte) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128);
          planes[2][index] = (byte) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128);
        }
      }
    MediaCodec codec = MediaCodec.createEncoderByType("video/avc");
    MediaMuxer muxer =
        new MediaMuxer(file.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
    boolean started = false;
    try {
      MediaFormat format = MediaFormat.createVideoFormat("video/avc", width, height);
      format.setInteger(
          MediaFormat.KEY_COLOR_FORMAT,
          MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
      format.setInteger(MediaFormat.KEY_BIT_RATE, 600000);
      format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
      format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
      codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
      codec.start();
      MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      int frame = 0, track = -1;
      boolean end = false;
      long deadline = android.os.SystemClock.elapsedRealtime() + 60000;
      while (!end) {
        if (android.os.SystemClock.elapsedRealtime() > deadline)
          throw new Exception("Video-Encoding-Zeitlimit");
        if (frame <= frames) {
          int input = codec.dequeueInputBuffer(10000);
          if (input >= 0) {
            if (frame == frames) {
              codec.queueInputBuffer(
                  input, 0, 0, frame * 1000000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            } else {
              Image buffer = codec.getInputImage(input);
              if (buffer == null) throw new Exception("YUV-Eingabebild fehlt");
              Image.Plane[] target = buffer.getPlanes();
              for (int channel = 0; channel < 3; channel++) {
                int w = channel == 0 ? width : width / 2, h = channel == 0 ? height : height / 2;
                ByteBuffer bytes = target[channel].getBuffer();
                for (int y = 0; y < h; y++)
                  for (int x = 0; x < w; x++)
                    bytes.put(
                        y * target[channel].getRowStride() + x * target[channel].getPixelStride(),
                        planes[channel][y * w + x]);
              }
              codec.queueInputBuffer(input, 0, width * height * 3 / 2, frame * 1000000L / fps, 0);
            }
            frame++;
          }
        }
        int output = codec.dequeueOutputBuffer(info, 10000);
        if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          track = muxer.addTrack(codec.getOutputFormat());
          muxer.start();
          started = true;
        } else if (output >= 0) {
          ByteBuffer data = codec.getOutputBuffer(output);
          if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0;
          if (info.size > 0) {
            data.position(info.offset);
            data.limit(info.offset + info.size);
            muxer.writeSampleData(track, data, info);
          }
          end = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
          codec.releaseOutputBuffer(output, false);
        }
      }
    } finally {
      codec.stop();
      codec.release();
      if (started) muxer.stop();
      muxer.release();
    }
  }
}
