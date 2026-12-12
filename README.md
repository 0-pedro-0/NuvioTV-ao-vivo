# Nuvio TV 📺

<div align="center">

  <img src="assets/brand/app_logo_wordmark.png" alt="Nuvio TV" width="360" />

  <p>
    <strong>Aplicativo 100% dedicado a Canais de TV ao Vivo para Android TV e Google TV</strong>
    <br />
    Leve, rápido, otimizado para hardware de entrada/4K (como <strong>Xiaomi Mi TV Stick 4K — ARMv7</strong>) e com instalação independente lado a lado com o Nuvio original.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%20TV%20%7C%20Google%20TV-3DDC84?logo=android&logoColor=white" alt="Platform" />
    <img src="https://img.shields.io/badge/ABI-armeabi--v7a%20(Mi%20Stick%204K)-26CCEE" alt="ABI" />
    <img src="https://img.shields.io/badge/Package-com.nuvio.livetv-8E44F6" alt="Package ID" />
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20TV-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose TV" />
    <img src="https://img.shields.io/badge/Player-Media3%20ExoPlayer-FF6F00" alt="ExoPlayer" />
    <img src="https://img.shields.io/badge/License-GPL%20v3.0-blue.svg" alt="License" />
  </p>

  <p>
    <a href="https://github.com/0-pedro-0/NuvioTV-ao-vivo/actions/workflows/build-armv7.yml">📦 Baixar APK (GitHub Actions)</a> ·
    <a href="#-funcionalidades">✨ Funcionalidades</a> ·
    <a href="#-otimizações-para-mi-tv-stick-4k">⚡ Otimizações</a> ·
    <a href="#-instalação-na-tv">📱 Instalação</a>
  </p>

</div>

---

## 🎯 Sobre o Projeto

O **Nuvio TV** é um fork enxuto e focado exclusivamente em **TV ao Vivo**, mantendo toda a experiência de canais ao vivo e guia EPG e removendo completamente a camada de VOD (Filmes, Séries, Catálogos Cinemeta/OpenSubtitles), serviços de rastreamento (Trakt, Simkl, MDBList, TMDB, Anime-Skip, *Continue Watching*) e binários pesados de torrent (`libtorrserver.so`).

### Principais Diferenciais
- **Instalação Independente:** Usa o pacote próprio **`com.nuvio.livetv`** (esquema `nuviolive://`), identidade visual **Nuvio TV** e ícone/banner adaptativos exclusivos — pode coexistir sem conflito com o Nuvio original no mesmo dispositivo.
- **Abertura Direta na TV ao Vivo:** Ao abrir o app, você já cai direto na tela de **Canais de TV**, com barra lateral enxuta contendo apenas **Canais de TV**, **Addons** e **Configurações**.
- **APK Compacto (~40 MB):** Exclusão do binário de torrents (~41,5 MB) e compilação Release minificada com R8 específica para **`armeabi-v7a`**.

---

## ✨ Funcionalidades

### 📺 Central de Canais de TV ao Vivo (Layout Dark Cinema)
- **Cabeçalho Unificado em 1 Linha:** Logo **Nuvio TV**, busca rápida por digitação, acesso direto à **Grade EPG**, filtro de **Addons** e atualização — liberando espaço para exibir **6 a 7 canais inteiros** simultaneamente na lista.
- **Agrupamento Inteligente de Qualidades (`4K`, `FHD`, `FHD H265`, `HD`, `SD`):** Consolida múltiplas resoluções e codecs do mesmo canal em um único item limpo na lista, com seletor rápido no painel lateral e **fallback automático** caso uma qualidade falhe.
- **Reprodução Contínua ao Navegar (D-Pad):**
  - Ao clicar (`OK`) em um canal, ele inicia na pré-visualização 16:9.
  - Ao navegar para cima/baixo pela lista para ver outros canais e programações, **o canal anterior continua reproduzindo sem interrupções** até você clicar em um novo canal.
  - Clicar novamente no canal que já está tocando (ou no botão **Tela Cheia**) abre o player fullscreen instantaneamente.
- **Pré-visualização Limpa & EPG Sempre Visível:**
  - Sem badges vermelhos fixos tampando placares esportivos (aviso discreto no canto inferior esquerdo que desaparece em 3 segundos).
  - Card **Agora no Ar + A seguir** com barra de progresso atualizada automaticamente e sinopse visível sem precisar rolar.
- **Player em Tela Cheia com Gaveta de Zapping Lateral:**
  - Troca rápida de canais com as setas do controle remoto e gaveta lateral translúcida sem interromper o áudio/vídeo.
- **Grade EPG Completa (TV Guide):**
  - Grade de programação em blocos de 30 minutos com sincronização em tempo real e destaque do evento atual.
- **Sistema de Favoritos Persistente:**
  - Favorite canais com 1 clique ou toque longo (`OK` segurado) e filtre pela aba dedicada **Favoritos**.
- **Controle Parental (+18) nas Configurações:**
  - Bloqueio inteligente de canais e categorias adultas centralizado em **Configurações → Canais de TV** (fora da tela principal de canais).
- **Gerenciador de Addons Simplificado:**
  - Instale addons IPTV via URL diretamente na TV ou escaneando o **QR Code pelo celular** (modo focado apenas em addons, sem abas de VOD).

---

## ⚡ Otimizações para Mi TV Stick 4K

Projetado especificamente para rodar liso no hardware da **Xiaomi Mi TV Stick 4K** (*Amlogic S905Y4 Quad-Core Cortex-A35, GPU Mali-G31 MP2, 2 GB de RAM, 8 GB de armazenamento, Android TV 32-bit `armeabi-v7a`*):

| Componente | Otimização Aplicada |
|---|---|
| **Decodificação de Vídeo** | Prioridade total à **VPU de hardware (`MediaCodec`)** com fallback automático para extensões FFmpeg apenas quando necessário (`EXTENSION_RENDERER_MODE_ON`). |
| **Buffer IPTV Estável** | Buffer calibrado de **`25s` a `45s`** (`2,5s` inicial / `5s` pós-rebuffer) com teto de segurança de **`56 MB`** em RAM, absorvendo oscilações de rota sem causar *OutOfMemory*. |
| **Parser EPG XMLTV** | Leitura em **streaming** (`BufferedReader` sobre `.gz` compacto em disco), sem alocar strings de 80–150 MB na RAM, janela enxuta (`3h` passado até `24h` futuro) e fontes `BR1` + `BR2` ativas por padrão (`PT1` e `US1` opcionais nas Configurações). |
| **GPU & Memória de Imagens** | Miniaturas de logos decodificadas no tamanho exato do card (`RGB_565`), paralelismo do Coil limitado a 2 threads, cache de disco reduzido para 80 MB, blur pesado desativado e remoção de animações ociosas a 60 FPS. |
| **Armazenamento & Serviços** | Remoção de `libtorrserver.so` (-41,5 MB), desativação de serviços em segundo plano de *Continue Watching*, *Trakt* e *Simkl*, e filtro estrito contra vazamento de catálogos `movie`/`series` de addons híbridos. |

---

## 📱 Instalação na TV

1. Acesse a aba **[Actions → Build Nuvio TV ARMv7](https://github.com/0-pedro-0/NuvioTV-ao-vivo/actions/workflows/build-armv7.yml)** e abra a execução mais recente marcada com ✅.
2. Na seção **Artifacts** (rodapé da página), baixe **`NuvioTV-ARMv7-Release`** (~40 MB) e extraia o arquivo `.apk` do `.zip`.
3. Envie o APK para a Mi TV Stick 4K / Android TV (via *Send Files to TV*, *adb install* ou pendrive USB) e instale normalmente.
   - Todas as compilações usam a mesma chave de assinatura persistente, permitindo **atualizar por cima** mantendo seus Addons e Favoritos.
4. No primeiro uso, abra **Addons** na barra lateral (ou escaneie o QR Code pelo celular) para adicionar seus addons de TV ao vivo.

---

## 🛠️ Build Automatizado (CI)

O workflow [.github/workflows/build-armv7.yml](.github/workflows/build-armv7.yml) executa automaticamente a cada push na branch `main`:
1. Testes unitários dedicados (`XmlTvParserStreamingTest`, `TvCatalogFilterTest`, `TvChannelGrouperTest`, `AdultChannelDetectorTest`, `DeepLinkParserTest`, `ThemeBrandingTest` e `updater.*`).
2. Compilação Release (com R8) e Debug focada em **`armeabi-v7a`** (`-PtargetAbis=armeabi-v7a -PbuildUniversalApk=false`).
3. Upload dos APKs assinados como artefatos prontos para download.

---

## 🌟 Créditos & Agradecimentos

Este projeto é um fork pessoal não oficial construído sobre o trabalho da comunidade open-source:
- **Projeto Base Nuvio:** [NuvioMedia](https://github.com/NuvioMedia) ([nuvioapp.space](https://nuvioapp.space))
- **Base do módulo Live TV / EPG:** [MarechalSp/NuvioGTvMod](https://github.com/MarechalSp/NuvioGTvMod)

---

## 📄 Licença

Distribuído sob os termos da licença [GNU General Public License v3.0](./LICENSE).
