# ATMOS

Aplicativo nativo de previsão do tempo para Android construído com **Kotlin**, **Jetpack Compose** e **Material 3**.

**Versão atual:** `3.0`

## Destaques

- **Céu vivo em gradiente puro**: fundo animado em tempo real (sem fotos estáticas) que acompanha o clima e as fases reais de luz do dia — alvorada, pleno dia, hora dourada, crepúsculo e noite — com nuvens difusas suaves, raios de sol, lua e estrelas cadentes, chuva em camadas, neblina, neve e relâmpagos sutis.
- **Paleta harmônica em todo o app**: todas as telas (**Hoje**, **Previsão**, **Avisos**, **Cidades**, **Radar**, **Ajustes** e **Sobre**), gráficos, medidores, dicas e ícones compartilham tons calmos em azul-pérola, areia suave e rosado discreto apenas para avisos oficiais severos.
- **Paralaxe por inclinação**: usa sensores de movimento do aparelho (sem permissões extras) para dar profundidade leve ao céu e às camadas climáticas.
- **Previsão completa em tempo real**: temperatura principal, resumo humano do dia, janela de chuva para as próximas 3h (15 min), previsão horária e de 7 dias, confiança entre modelos meteorológicos, arco solar, bússola de vento, pressão, UV, umidade, qualidade do ar e fase da lua.
- **Radar ao vivo e alertas em dois níveis**: radar animado de precipitação (RainViewer sobre mapas Esri), alertas oficiais da região, alertas preventivos locais configuráveis com notificações e canais oficiais de emergência.
- **Widgets, compartilhamento e modo offline**: widgets para a tela inicial, cache local inteligente com Room, resposta tátil sutil e respeito automático à economia de bateria e movimento reduzido.

## Como compilar e testar

Requisitos: Android Studio / JDK 17+.

```bash
# Compilar o APK de depuração
./gradlew :app:assembleDebug

# Executar os testes locais (unitários e Robolectric)
./gradlew :app:testDebugUnitTest
```

## Estrutura principal

- `app/src/main/java/com/example/ui/components/` — céu animado em gradiente, tema e módulos SkyGlass, radar, confiança da previsão, cartões translúcidos e sensores de inclinação.
- `app/src/main/java/com/example/ui/screens/` — telas de Hoje, Previsão, Avisos, Cidades, Radar, Ajustes e Sobre.
- `app/src/main/java/com/example/data/` — repositório, cache local (Room) e resiliência de rede.
- `app/src/main/java/com/example/domain/` — modelos, resumos humanos, confiança da previsão e avaliador de alertas.
- `app/src/test/` — testes unitários e de interface com Robolectric.
