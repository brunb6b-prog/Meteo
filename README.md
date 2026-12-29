# ATMOS

Aplicativo nativo de previsão do tempo para Android construído com **Kotlin**, **Jetpack Compose** e **Material 3**.

## Destaques

- **Céu vivo e interativo**: fundo animado em tempo real que muda conforme o clima e o horário — raios de sol e reflexos de lente de dia, faixa da Via Láctea e estrelas cadentes à noite, nuvens volumosas em camadas, chuva em 3 profundidades com respingos e gotículas no vidro, relâmpagos ramificados em tempestades, neblina e neve.
- **Paralaxe real por inclinação**: usa os sensores de movimento do aparelho (sem permissões extras) para dar profundidade real ao céu, nuvens, estrelas e luz solar.
- **Superfícies que reagem ao clima**: cartões translúcidos com borda iluminada que exibem gotas tocando o topo na chuva e brilho solar suave em dias abertos.
- **Navegação fluida entre cidades**: deslize para os lados para trocar entre cidades salvas, toque nas bolinhas da barra inferior ou gerencie todas na tela **Tempo** com cartões empilhados de céu vivo.
- **Previsão completa em uma única tela**: temperatura principal com recolhimento suave ao rolar e barra fixa no topo, faixa horária interativa (toque em qualquer hora para ver os detalhes), previsão de 7 dias com barras térmicas, chuva para as próximas 3 horas (15 min), arco solar, bússola de vento, medidor de pressão, UV, qualidade do ar, fase da lua e dicas práticas do dia.
- **Alertas em dois níveis**: avisos oficiais da região e alertas preventivos configuráveis com notificações locais.
- **Widgets e modo offline**: widgets para a tela inicial, cache local inteligente com Room, resposta tátil sutil e respeito automático à economia de bateria e movimento reduzido.

## Como compilar e testar

Requisitos: Android Studio / JDK 17+.

```bash
# Compilar o APK de depuração
./gradlew :app:assembleDebug

# Executar os testes locais (unitários e Robolectric)
./gradlew :app:testDebugUnitTest
```

## Estrutura principal

- `app/src/main/java/com/example/ui/components/` — céu animado, sensores de inclinação, módulos visuais e cartões translúcidos reativos ao clima.
- `app/src/main/java/com/example/ui/screens/` — telas de Tempo, Cidades, Previsão detalhada, Alertas, Ajustes e Sobre.
- `app/src/main/java/com/example/data/` — repositório, cache local (Room) e resiliência de rede.
- `app/src/main/java/com/example/domain/` — modelos, resumos humanos, confiança da previsão e avaliador de alertas.
- `app/src/test/` — testes unitários e de interface com Robolectric.
