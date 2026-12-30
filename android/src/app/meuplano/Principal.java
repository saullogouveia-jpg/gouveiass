package app.meuplano;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** A tela do app (a mesma página da web) e as funções que só o celular tem. */
public class Principal extends Activity {
  private WebView tela;

  @Override protected void onCreate(Bundle estado) {
    super.onCreate(estado);
    tela = new WebView(this);
    tela.getSettings().setJavaScriptEnabled(true);
    tela.getSettings().setDomStorageEnabled(true);
    tela.setWebViewClient(new WebViewClient());
    tela.addJavascriptInterface(new Ponte(), "Nativo");
    setContentView(tela);
    tela.loadUrl("file:///android_asset/index.html");
    if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 1);
  }

  @Override protected void onResume() {
    super.onResume();
    Alarme.agendarTudo(this);
    tela.evaluateJavascript("document.dispatchEvent(new Event('visibilitychange'))", null);
  }

  class Ponte {
    @JavascriptInterface public void agendar(String json) {
      getSharedPreferences("plano", 0).edit().putString("json", json).commit();
      Alarme.agendarTudo(Principal.this);
    }

    @JavascriptInterface public void testar(boolean tocar) {
      Alarme.avisar(Principal.this, 99, "Teste de lembrete", "Agora", tocar);
    }

    @JavascriptInterface public boolean podeLerUso() {
      AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
      return ops.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), getPackageName())
          == AppOpsManager.MODE_ALLOWED;
    }

    @JavascriptInterface public void pedirUso() {
      startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    }

    /** Maior intervalo desde as 18h de ontem entre apagar a tela e usar o celular de novo. */
    @JavascriptInterface public String sono() {
      Calendar inicio = Calendar.getInstance();
      inicio.add(Calendar.DAY_OF_MONTH, -1);
      inicio.set(Calendar.HOUR_OF_DAY, 18);
      inicio.set(Calendar.MINUTE, 0);
      long[] r = intervalo(inicio.getTimeInMillis(), 18); // 18: tela desbloqueada
      if (r == null) r = intervalo(inicio.getTimeInMillis(), 15); // 15: tela acesa (sem bloqueio)
      if (r == null) return "";
      SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.US);
      return "{\"de\":\"" + f.format(new Date(r[0])) + "\",\"ate\":\"" + f.format(new Date(r[1])) + "\"}";
    }

    private long[] intervalo(long desde, int volta) {
      UsageStatsManager u = (UsageStatsManager) getSystemService("usagestats");
      UsageEvents eventos = u.queryEvents(desde, System.currentTimeMillis());
      UsageEvents.Event e = new UsageEvents.Event();
      long apagou = 0;
      long[] maior = null;
      while (eventos.hasNextEvent()) {
        eventos.getNextEvent(e);
        if (e.getEventType() == 16 && apagou == 0) apagou = e.getTimeStamp(); // 16: tela apagada
        if (e.getEventType() == volta && apagou != 0) {
          long dura = e.getTimeStamp() - apagou;
          if (dura >= 3 * 3600000L && dura <= 16 * 3600000L && (maior == null || dura > maior[1] - maior[0]))
            maior = new long[] {apagou, e.getTimeStamp()};
          apagou = 0;
        }
      }
      return maior;
    }
  }
}
