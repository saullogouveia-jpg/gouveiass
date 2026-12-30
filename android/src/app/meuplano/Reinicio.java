package app.meuplano;

import android.content.*;

/** Religa os alarmes quando o celular reinicia ou o app é atualizado. */
public class Reinicio extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    Alarme.agendarTudo(c);
  }
}
