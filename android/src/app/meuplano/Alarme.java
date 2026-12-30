package app.meuplano;

import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import java.util.Calendar;
import java.util.Locale;
import org.json.*;

/** Agenda os lembretes do dia e mostra cada um na hora. */
public class Alarme extends BroadcastReceiver {
  static final int IMUTAVEL = 0x04000000, MAXIMO = 40;

  @Override public void onReceive(Context c, Intent i) {
    int n = i.getIntExtra("n", -1);
    JSONObject plano = plano(c);
    if (!plano.optBoolean("ligado", false)) return;
    JSONObject item = plano.optJSONArray("lista") == null ? null : plano.optJSONArray("lista").optJSONObject(n);
    if (item == null) return;
    avisar(c, n, item.optString("t"), item.optString("h"), plano.optBoolean("tocar", true));
    marcar(c, n, item); // a próxima vez
  }

  static JSONObject plano(Context c) {
    try { return new JSONObject(c.getSharedPreferences("plano", 0).getString("json", "{}")); }
    catch (JSONException e) { return new JSONObject(); }
  }

  static PendingIntent intencao(Context c, int n) {
    return PendingIntent.getBroadcast(c, n, new Intent(c, Alarme.class).putExtra("n", n),
        PendingIntent.FLAG_UPDATE_CURRENT | IMUTAVEL);
  }

  static void agendarTudo(Context c) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    for (int n = 0; n < MAXIMO; n++) am.cancel(intencao(c, n));
    JSONObject plano = plano(c);
    JSONArray lista = plano.optJSONArray("lista");
    if (!plano.optBoolean("ligado", false) || lista == null) return;
    for (int n = 0; n < lista.length() && n < MAXIMO; n++) marcar(c, n, lista.optJSONObject(n));
  }

  /** Próximo horário: todo dia, ou uma vez por mês quando o item tem dia de vencimento. */
  static void marcar(Context c, int n, JSONObject item) {
    String hora = item.optString("h");
    int dia = item.optInt("d", 0);
    Calendar q = Calendar.getInstance();
    q.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hora.substring(0, 2)));
    q.set(Calendar.MINUTE, Integer.parseInt(hora.substring(3, 5)));
    q.set(Calendar.SECOND, 0);
    q.set(Calendar.MILLISECOND, 0);
    boolean passou = q.getTimeInMillis() <= System.currentTimeMillis() + 30000;
    if (dia == 0) {
      if (passou) q.add(Calendar.DAY_OF_MONTH, 1);
    } else {
      q.set(Calendar.DAY_OF_MONTH, 1);
      String pagos = String.valueOf(item.optJSONArray("p"));
      for (int m = 0; m < 4; m++) {
        q.set(Calendar.DAY_OF_MONTH, Math.min(dia, q.getActualMaximum(Calendar.DAY_OF_MONTH)));
        String mes = String.format(Locale.US, "%04d-%02d", q.get(Calendar.YEAR), q.get(Calendar.MONTH) + 1);
        if (q.getTimeInMillis() > System.currentTimeMillis() + 30000 && !pagos.contains(mes)) break;
        q.set(Calendar.DAY_OF_MONTH, 1);
        q.add(Calendar.MONTH, 1);
      }
    }
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    try {
      PendingIntent abrir = PendingIntent.getActivity(c, 0, new Intent(c, Principal.class), IMUTAVEL);
      am.setAlarmClock(new AlarmManager.AlarmClockInfo(q.getTimeInMillis(), abrir), intencao(c, n));
    } catch (SecurityException e) {
      am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, q.getTimeInMillis(), intencao(c, n));
    }
  }

  static void avisar(Context c, int n, String titulo, String hora, boolean tocar) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    Uri som = RingtoneManager.getDefaultUri(tocar ? RingtoneManager.TYPE_ALARM : RingtoneManager.TYPE_NOTIFICATION);
    AudioAttributes uso = new AudioAttributes.Builder()
        .setUsage(tocar ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION).build();
    Notification.Builder b = new Notification.Builder(c)
        .setSmallIcon(R.drawable.aviso)
        .setContentTitle(titulo)
        .setContentText(hora + " · toque para abrir o app")
        .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, Principal.class), IMUTAVEL))
        .setCategory(tocar ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
        .setPriority(Notification.PRIORITY_MAX)
        .setSound(som, uso)
        .setVibrate(new long[] {0, 500, 300, 500})
        .setAutoCancel(true);
    if (Build.VERSION.SDK_INT >= 26) canal(nm, b, tocar, som, uso);
    Notification aviso = b.build();
    if (tocar) aviso.flags |= Notification.FLAG_INSISTENT; // repete até a pessoa desligar
    nm.notify(1, aviso);
  }

  // canais só existem a partir do Android 8; o SDK usado na compilação é mais antigo
  static void canal(NotificationManager nm, Notification.Builder b, boolean tocar, Uri som, AudioAttributes uso) {
    try {
      String id = tocar ? "despertador" : "lembrete";
      Class<?> tipo = Class.forName("android.app.NotificationChannel");
      Object canal = tipo.getConstructor(String.class, CharSequence.class, int.class)
          .newInstance(id, tocar ? "Despertador" : "Lembrete", 4);
      tipo.getMethod("setSound", Uri.class, AudioAttributes.class).invoke(canal, som, uso);
      tipo.getMethod("enableVibration", boolean.class).invoke(canal, true);
      NotificationManager.class.getMethod("createNotificationChannel", tipo).invoke(nm, canal);
      Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, id);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
