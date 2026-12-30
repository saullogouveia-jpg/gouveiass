# Meu plano alimentar

App de celular: refeições e água com horário, sono, compras, despensa, cardápio, contas do mês e progresso.

- `index.html`: o app. Segue o tema claro ou escuro do aparelho.
- Como artifact do claude.ai, guarda os dados na coleção `casa` (só a pessoa dona lê e grava).
- `android/`: casca para Android com avisos que tocam como despertador e cálculo do sono pelo uso do celular.

## Montar o APK

    sudo apt-get install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
    keytool -genkeypair -keystore chave.jks -storepass meuplano -keypass meuplano -alias app \
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Meu plano"
    android/montar.sh /tmp/montagem chave.jks

O APK sai em `/tmp/montagem/meu-plano.apk`. A chave e os dados pessoais ficam fora do repositório.
