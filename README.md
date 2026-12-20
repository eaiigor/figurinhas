# Figurinhas

App de Android que transforma foto, vídeo ou GIF em figurinha do WhatsApp.

**[Testar no navegador](https://figurinhas.igorlima.dev)**: é o editor funcionando, não um vídeo. Dá pra recortar, escolher um trecho de vídeo, escrever uma frase, pôr borda e baixar a figurinha. As fotos e os vídeos não saem do seu aparelho.

<p>
  <img src="docs/imagens/pastas.png" width="240" alt="Tela inicial com as pastas de figurinhas">
  <img src="docs/imagens/recorte.png" width="240" alt="Recorte da foto em forma de coração">
  <img src="docs/imagens/frase.png" width="240" alt="Frase escrita em cima da figurinha">
</p>

## Por que eu fiz

No iPhone dá pra segurar o dedo numa foto e ela vira figurinha. Fiz este app pra dar o mesmo atalho pra quem usa Android.

## O que dá pra fazer

- Recortar a pessoa ou o bicho da foto sozinho, contornar com o dedo, usar uma forma pronta ou cortar só um pedaço.
- Escrever uma frase e mexer nela com os dedos, direto na foto.
- Pôr borda branca ou preta.
- Fazer várias fotos de uma vez.
- Escolher um trecho de vídeo ou GIF e transformar em figurinha animada, com o som do vídeo se quiser.
- Organizar em pastas, com busca, ordem e grupos (Gatinhos, Gatinhos 2…). Cada pasta vira um pacote no WhatsApp, com 3 a 30 figurinhas.

O recorte automático de qualquer foto e o envio pro WhatsApp só existem no Android. Na versão web, o automático funciona nos desenhos de exemplo, e a figurinha animada precisa de Chrome, Edge ou Firefox (o Safari ainda não gera WebP).

## Rodar

A versão web não tem build:

```bash
python -m http.server --directory web
```

Para o Android, com o Android Studio instalado:

```bash
scripts/g.sh :app:testDebugUnitTest   # testes
scripts/g.sh :app:assembleDebug       # APK de teste
```

<details>
<summary>Como funciona por dentro</summary>

- **Android:** Kotlin e Jetpack Compose, do Android 7.0 para cima.
- O recorte automático usa o ML Kit Subject Segmentation, que roda no próprio celular.
- Cada figurinha vira um WebP de 512×512 com até 100 KB, que é o que o WhatsApp exige. Ele lê as pastas por um `ContentProvider`.
- A figurinha animada é um WebP animado de até 500 KB. O Android não gera esse formato pronto, então o app junta os quadros sozinho e, se a imagem piorar demais, usa menos quadros por segundo.
- O som sai em `.opus` (Android 10+) ou `.m4a`, até 10 s, e vai junto com a figurinha pro WhatsApp.
- A prévia e o arquivo final são desenhados pela mesma função, então o que aparece na tela é o que sai na figurinha.
- **Web** (`web/`): JavaScript puro e canvas, com as mesmas contas do app.
- As fontes das frases têm licença livre. A lista está em [docs/FONTES.md](docs/FONTES.md).

</details>
