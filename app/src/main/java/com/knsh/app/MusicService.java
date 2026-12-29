package com.knsh.app;
import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.IBinder;

public class MusicService extends Service {
  interface Control { void run(String cmd, double value); }
  static Control control; static MusicService me;
  static String title = "KNSH", sub = ""; static boolean playing, fav; static long pos, dur; static Bitmap art;
  MediaSession session;
  static void send(String c, double v) { if (control != null) control.run(c, v); }

  @Override public void onCreate() {
    super.onCreate(); me = this;
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("musica", "Música", NotificationManager.IMPORTANCE_LOW));
    session = new MediaSession(this, "KNSH");
    session.setCallback(new MediaSession.Callback() {
      @Override public void onPlay() { send("play", 0); }
      @Override public void onPause() { send("pause", 0); }
      @Override public void onSkipToNext() { send("next", 0); }
      @Override public void onSkipToPrevious() { send("prev", 0); }
      @Override public void onSeekTo(long ms) { send("seek", ms / 1000.0); }
      @Override public void onCustomAction(String a, android.os.Bundle b) { send("fav", 0); }
    });
    session.setActive(true);
  }
  Notification.Action button(int icon, String name, String cmd, int code) {
    PendingIntent p = PendingIntent.getService(this, code, new Intent(this, MusicService.class).setAction(cmd), PendingIntent.FLAG_IMMUTABLE);
    return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), name, p).build();
  }
  void refresh() {
    MediaMetadata.Builder m = new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, sub).putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
    if (art != null) m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art);
    session.setMetadata(m.build());
    int star = fav ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off;
    session.setPlaybackState(new PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
            | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO)
        .addCustomAction("fav", "Favorito", star)
        .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing ? 1f : 0f).build());
    PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
    Notification n = new Notification.Builder(this, "musica")
        .setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title).setContentText(sub).setLargeIcon(art)
        .setContentIntent(open).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(playing)
        .addAction(button(android.R.drawable.ic_media_previous, "Anterior", "prev", 1))
        .addAction(button(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, "Pausa", playing ? "pause" : "play", 2))
        .addAction(button(android.R.drawable.ic_media_next, "Siguiente", "next", 3))
        .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2))
        .build();
    startForeground(1, n);
  }
  @Override public int onStartCommand(Intent i, int f, int id) {
    refresh();
    if (i != null && i.getAction() != null) send(i.getAction(), 0);
    return START_NOT_STICKY;
  }
  @Override public void onTaskRemoved(Intent i) { stopSelf(); }
  @Override public void onDestroy() { me = null; session.release(); super.onDestroy(); }
  @Override public IBinder onBind(Intent i) { return null; }
}
