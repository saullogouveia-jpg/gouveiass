#!/bin/sh
# Monta o APK. Pacotes do Ubuntu: aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
# Uso: montar.sh <pasta de trabalho> <chave.jks> [dados-iniciais.json]
# A chave e os dados iniciais são pessoais e não vão pro repositório.
set -e
RAIZ=$(cd "$(dirname "$0")" && pwd)
T=$1; CHAVE=$2; DADOS=$3
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf "$T"; mkdir -p "$T/assets" "$T/obj" "$T/gen"
python3 -I - "$RAIZ/../index.html" "$T/assets/index.html" "$DADOS" <<'PY'
import json, sys
pagina = open(sys.argv[1], encoding="utf-8").read()
if sys.argv[3]:
    dados = json.dumps(json.load(open(sys.argv[3], encoding="utf-8")), ensure_ascii=False).replace("<", "\\u003c")
    pagina = pagina.replace("<script>", "<script>window.SEMENTE=" + dados + ";</script>\n<script>", 1)
open(sys.argv[2], "w", encoding="utf-8").write(pagina)
PY
aapt package -f -m -M "$RAIZ/AndroidManifest.xml" -S "$RAIZ/res" -A "$T/assets" -I "$SDK" -J "$T/gen" -F "$T/bruto.apk"
javac -nowarn -source 8 -target 8 -bootclasspath "$SDK" -d "$T/obj" "$T"/gen/app/meuplano/R.java "$RAIZ"/src/app/meuplano/*.java
dalvik-exchange --dex --min-sdk-version=23 --output="$T/classes.dex" "$T/obj"
(cd "$T" && aapt add bruto.apk classes.dex >/dev/null)
zipalign -f -p 4 "$T/bruto.apk" "$T/alinhado.apk"
apksigner sign --ks "$CHAVE" --ks-pass pass:meuplano --out "$T/meu-plano.apk" "$T/alinhado.apk"
