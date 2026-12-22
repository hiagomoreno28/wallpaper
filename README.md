# Troca Wallpaper

App Android que troca o wallpaper do celular automaticamente, de tempos em tempos, usando as imagens de uma pasta que você escolhe.

## O que ele faz

- Você escolhe uma pasta do celular com imagens (subpastas também contam).
- Escolhe o intervalo: 15 min, 30 min, 1 h, 3 h, 6 h, 12 h ou 1 dia.
- Escolhe onde aplicar: tela inicial, tela de bloqueio ou as duas.
- Ordem aleatória (sem repetir a anterior) ou sequencial.
- Botão "Trocar agora" para trocar na hora.
- A troca continua funcionando depois de reiniciar o celular.

As imagens são recortadas no centro para caber na tela.

## Instalar

1. Abra a aba **Releases** do repositório e baixe `troca-wallpaper.apk` da versão **latest**
   (ou baixe o artefato da última execução em **Actions → Build APK**).
2. No celular, abra o APK e permita instalar apps de fontes desconhecidas quando o Android pedir.

Requer Android 8.0 ou superior.

## Compilar localmente

Precisa do JDK 17 e do Android SDK (o Android Studio já traz os dois).

```sh
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

## Como funciona

- `MainActivity` mostra a tela de configuração e guarda as escolhas em `Prefs`.
- `WallpaperWorker` usa o WorkManager para rodar a troca periodicamente (o Android não permite menos de 15 minutos).
- `WallpaperChanger` lista as imagens da pasta, escolhe a próxima e aplica com o `WallpaperManager`. Imagens que não abrem são puladas.
- `ImageFitter` reduz e recorta a imagem para o tamanho da tela.

## Limitações conhecidas

- O Android pode atrasar a troca alguns minutos em modo de economia de bateria.
- O APK é assinado com a chave de debug, para instalar direto. Para publicar na Play Store, configure uma chave de assinatura própria.
