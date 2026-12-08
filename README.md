# Goal-oriented Arrive-and-Operate in Web of Things Environments

**V1.0 — Semantic Discovery, Interaction Selection, Goal Assessment and Verification**

Protótipo de pesquisa para interação orientada a objetivos entre agentes autônomos e ambientes Web of Things (WoT), utilizando JaCaMo, Node-RED, MQTT e Thing Descriptions (TDs).

O projeto investiga como um agente pode ingressar em um ambiente previamente desconhecido, adquirir conhecimento sobre os recursos disponíveis, avaliar seus objetivos e interagir com o ambiente **sem conhecer previamente os identificadores das Things, os nomes de suas affordances ou os tópicos MQTT específicos de cada recurso**.

A implementação é uma base experimental para pesquisa de doutorado sobre descoberta de ambientes, construção e utilização de conhecimento contextual por agentes autônomos.

> **Status:** V1.0 — baseline experimental funcional consolidada. Regressão de referência aprovada (Scenario 2, 32 fatos, quatro objetivos, duas invocações).

**Principais capacidades:** descoberta e interpretação de TDs em execução; identificação semântica de observações e ações; avaliação do estado antes da atuação; resolução tecnológica via Forms; verificação do objetivo; reconhecimento explícito de conhecimento insuficiente, ambiguidades e falhas.

**Limite da proposta:** os identificadores concretos dos recursos não são previamente conhecidos pelo agente, mas o ponto de descoberta, o perfil de comunicação e o vocabulário de domínio são configurados antecipadamente. Não se trata de descoberta irrestrita, conformidade integral WoT ou automação de objetivos ambientais contínuos.

**Para começar:** [instalação e execução](#12-instalação-e-execução) · [teste de referência](#teste-de-referência-da-v10) · [ambiente experimental](ENVIRONMENT.md) · [limitações](#14-limitações-e-escopo).

## Sumário

- [1. Contexto e objetivo](#1-contexto-e-objetivo)
- [2. Solução proposta](#2-solução-proposta)
- [3. Arquitetura do sistema](#3-arquitetura-do-sistema)
- [4. Tecnologias](#4-tecnologias)
- [5. Estrutura do projeto](#5-estrutura-do-projeto)
- [6. Thing Descriptions](#6-thing-descriptions)
- [7. Descoberta e interpretação](#7-descoberta-e-interpretação)
- [8. Representação do conhecimento](#8-representação-do-conhecimento)
- [9. Percepção, atuação e verificação](#9-percepção-atuação-e-verificação)
- [10. Raciocínio orientado a objetivos](#10-raciocínio-orientado-a-objetivos)
- [11. Cenários experimentais](#11-cenários-experimentais)
- [12. Instalação e execução](#12-instalação-e-execução)
- [13. Validação experimental](#13-validação-experimental)
- [14. Limitações e escopo](#14-limitações-e-escopo)
- [15. Relação com a pesquisa](#15-relação-com-a-pesquisa)
- [16. Evolução planejada](#16-evolução-planejada)
- [17. Referências](#17-referências)

## 1. Contexto e objetivo

Em ambientes ciberfísicos dinâmicos, agentes autônomos precisam interagir com recursos cujas identidades, interfaces e estados podem não ser conhecidos no momento de seu desenvolvimento. Programar antecipadamente os endereços e comandos de cada dispositivo limita a flexibilidade e a reutilização dos agentes.

O paradigma **Arrive-and-Operate** considerado neste projeto consiste em ingressar em um ambiente, descobrir informações disponibilizadas sobre seus recursos e utilizar o conhecimento adquirido para realizar operações relevantes aos objetivos do agente.

A V1.0 investiga o seguinte problema:

> Como um agente, dotado de conhecimento prévio de domínio, pode descobrir interfaces WoT, identificar observações e ações compatíveis com seus objetivos e avaliar se uma interação é necessária e se o resultado esperado foi observado?

O agente possui conhecimento prévio sobre o domínio de iluminação e regras gerais de raciocínio. A infraestrutura é previamente configurada com um ponto de acesso ao catálogo, um perfil de comunicação HTTP/MQTT e credenciais locais. As interfaces concretas de cada Thing são obtidas das TDs em tempo de execução.

O cenário inicial utiliza objetivos discretos (`light_on`, `light_off`). O envio externo desses objetivos é um mecanismo experimental; a decisão de atuar e a escolha da interface são responsabilidades do agente.

## 2. Solução proposta

A solução combina a descrição de recursos por Thing Descriptions com um agente BDI (Belief–Desire–Intention) implementado em Jason. Um artefato CArtAgO realiza a mediação entre o agente e a infraestrutura WoT, enquanto o Node-RED resolve as interações descritas nas TDs para operações MQTT.

```mermaid
flowchart TD
    P["Prior domain knowledge"] --> K["Agent knowledge"]
    E["WoT environment"] --> TD["Available Thing Descriptions"]
    TD --> D["Discovery and interpretation"]
    D --> K
    E --> O["Observed properties and events"]
    O --> K
    G["High-level goal"] --> R["Goal-oriented reasoning"]
    K --> R
    R --> N["No Act"]
    R --> A["Act"]
    R --> S["Seek Required"]
    R --> L["Deliberation Required"]
    A --> E
    O --> V["Goal verification"]
    V --> R
```

A descoberta ocorre inicialmente, na entrada do agente no ambiente. Depois disso, para cada objetivo solicitado, o agente Bob:

1. Identifica propriedades semanticamente compatíveis com a condição desejada.
2. Consulta o estado percebido e verifica se o objetivo já está satisfeito.
3. Se necessário, deriva ações candidatas a partir das TDs interpretadas.
4. Seleciona uma ação quando existe uma única candidata compatível.
5. Solicita a interação por meio do artefato e do gateway.
6. Verifica se a condição esperada foi observada.
7. Registra a decisão e o resultado, inclusive quando faltam informações ou existem múltiplas alternativas.

A observação e a atuação são independentes: a propriedade utilizada para verificar um objetivo pode pertencer a uma Thing diferente daquela que oferece a ação. Na V1, essa correspondência pressupõe um contexto de sala compartilhado.

## 3. Arquitetura do sistema

```mermaid
flowchart LR
    U["AppMsgBob.py<br/>Experimental goals"]
    subgraph ENV["Experimental environment"]
        ESP["ESP32<br/>LED and simulated illuminance"]
        SIM["AppDevice.py<br/>Temperature, humidity, relay"]
        MQ["Mosquitto<br/>MQTT broker"]
        ESP <-->|MQTT| MQ
        SIM <-->|MQTT| MQ
    end
    subgraph GW["Node-RED · WoT Gateway"]
        REG[("TD Registry")]
        DISC["HTTP discovery API"]
        RES["Resolve TD perception"]
        ACT["Extract / Publish action"]
        MSG["Build post agent"]
        REG --> DISC
        REG --> RES
        REG --> ACT
    end
    subgraph MAS["JaCaMo · Multi-Agent System"]
        ART["WoTArt.java<br/>CArtAgO artifact"]
        BOB["bob.asl<br/>Jason BDI agent"]
        ART <-->|"Operations / observable properties / signals"| BOB
    end
    TDS["wot/things/*.td.json"] --> REG
    U -->|MQTT goal| MQ
    MQ -->|Properties and events| RES
    MQ -->|Goal request| MSG
    RES -->|HTTP POST| ART
    MSG -->|HTTP POST| ART
    ART <-->|"GET /things"| DISC
    ART -->|"POST /act"| ACT
    ACT -->|MQTT command| MQ
    ACT -.->|HTTP receipt| ART
```

### Componentes e responsabilidades

| Componente | Responsabilidade |
|---|---|
| ESP32 | Controle de LED, simulação de iluminância e publicação de propriedades e eventos. |
| `AppDevice.py` | Simulação de temperatura, umidade e atuação de um relé via MQTT. |
| Mosquitto | Comunicação publish/subscribe entre dispositivos, aplicações e gateway. |
| Thing Descriptions | Identificação dos recursos, descrição das affordances, tipos, restrições, semântica e Forms. |
| `tdRegistry.js` | Carregamento e disponibilização das TDs do catálogo ativo. |
| Node-RED | API de descoberta, resolução tecnológica, validação das interações e comunicação HTTP/MQTT. |
| `WoTArt.java` | Descoberta, interpretação das TDs, conversão de dados para termos Jason e mediação perceptiva e operacional. |
| `bob.asl` | Conhecimento de domínio, avaliação dos objetivos, derivação de candidatos, decisão e verificação. |
| `AppMsgBob.py` | Envio de objetivos de alto nível para experimentos. |

O gateway não contém regras para decidir se a luz deve ser ligada ou desligada. O artefato Java não contém regras específicas de iluminação. Bob não contém os nomes concretos das interfaces dos dispositivos experimentais.

### Fluxos Node-RED

O arquivo [flows.json](node-red/flows/flows.json) contém 49 nós, incluindo oito Functions:

```mermaid
flowchart TB
    R[("TD Registry")]
    GET["HTTP GET /things e /things/:id"] --> L["Function List TDs / Function GET TD"]
    R --> L
    L --> H1["HTTP response"]
    P["MQTT In: properties"] --> RES["Resolve TD perception"]
    E["MQTT In: events"] --> RES
    R --> RES
    RES --> BP["Build post property"]
    RES --> BE["Build post event"]
    BP --> REST["JaCaMo REST API"]
    BE --> REST
    G["MQTT In: wot/agents/bob"] --> BG["Build post agent"] --> REST
    POST["HTTP POST /act"] --> X["Extract action command"]
    R --> X
    X -->|Valid| PUB["Publish action"]
    X -->|Rejected| ERR["HTTP error response"]
    PUB --> MO["MQTT Out"]
    PUB --> H2["HTTP 202"]
```

As Functions de propriedades e eventos compartilham o resolvedor. A resposta HTTP 202 e a publicação MQTT são saídas do gateway; a resposta não aguarda confirmação física da execução.

## 4. Tecnologias

| Tecnologia | Configuração da implementação |
|---|---|
| JaCaMo | Imagem Docker `jomifred/jacamo:1.1`; Jason, CArtAgO e REST API. |
| Java | OpenJDK 15-ea+31 no contêiner JaCaMo. |
| Node-RED | Imagem `nodered/node-red:4.1.0`. |
| Eclipse Mosquitto | Imagem `eclipse-mosquitto:2`; versão efetiva do broker: 2.1.2. |
| Web of Things | Thing Descriptions com contexto TD 1.1 e extensão MQTT experimental. |
| ESP32 | Firmware Arduino/C++; Arduino IDE 2.3.11 (registrada), WiFi, PubSubClient e ArduinoJson. Placa, core e versões das bibliotecas ainda não registrados. |
| Python | Python 3.10.12 e Paho MQTT 1.6.1; scripts para envio de objetivos e simulação de dispositivo. |
| Docker Compose | Orquestração dos três serviços e rede interna. |

As versões registradas, a plataforma `linux/amd64`, os IDs das imagens e os respectivos digests estão em [ENVIRONMENT.md](ENVIRONMENT.md). As dependências Python são fixadas em [requirements.txt](requirements.txt). O Compose mantém as tags funcionais; a tag `2` do Mosquitto não deve ser confundida com a versão efetiva 2.1.2 do broker.

O projeto não utiliza banco de dados para armazenar estados, ações ou resultados. A V1 usa o catálogo em memória, percepções CArtAgO, crenças Jason e logs de execução.

## 5. Estrutura do projeto

```text
wot-arrive-and-operate/
├── app_jacamo/
│   ├── main.jcm
│   ├── bob.asl
│   ├── logging.properties
│   └── src/env/net/WoTArt.java
├── node-red/
│   ├── settings.js
│   ├── tdRegistry.js
│   ├── package.json
│   ├── package-lock.json
│   └── flows/flows.json
├── mosquitto/
│   └── config/mosquitto.conf
├── wot/
│   ├── things/          # catálogo ativo
│   ├── scenario_1/      # duas Things integradas
│   ├── scenario_2/      # interfaces lógicas separadas
│   └── scenario_3/      # identificadores renomeados
├── sketchESP/sketchESP.ino
├── AppDevice.py
├── AppMsgBob.py
├── docker-compose.yml
├── requirements.txt
├── ENVIRONMENT.md
├── .gitignore
└── README.md
```

A árvore apresenta os arquivos-fonte e de documentação da distribuição V1.0. O arquivo `LICENSE` deverá ser incluído quando a licença for definida. Arquivos locais de credenciais, dependências instaladas e diretórios gerados não fazem parte da distribuição. Os clientes contêm somente valores ilustrativos; configure uma cópia de execução local conforme a seção 12.1.

## 6. Thing Descriptions

As TDs descrevem as três categorias de Interaction Affordances:

| Categoria | Uso nesta implementação |
|---|---|
| Properties | Estados e valores observáveis, como `illuminance` e `ledState`. |
| Actions | Operações solicitadas, como `setLed`, com Input DataSchema. |
| Events | Ocorrências, como `lowIlluminance` e `highIlluminance`. |

A estrutura utiliza três dimensões complementares:

- **Identidade:** `id` (identificador global), `title` (nome local adotado pelo protótipo) e nomes das affordances.
- **Semântica e estrutura:** `@type`, tipo de dado, unidade, enumeração e limites numéricos.
- **Interação tecnológica:** `forms`, operação WoT, protocolo, endereço, formato de dados e informações MQTT.

### Exemplo: ação de controle da luz

Trecho da TD [light_actuator_01.td.json](wot/scenario_2/light_actuator_01.td.json):

```json
{
  "actions": {
    "setLed": {
      "@type": "room:SetLightState",
      "title": "Set LED",
      "safe": false,
      "idempotent": true,
      "synchronous": false,
      "input": {
        "type": "string",
        "enum": ["on", "off"]
      },
      "forms": [{
        "href": "mqtt://mosquitto:1883",
        "op": "invokeaction",
        "contentType": "application/json",
        "mqv:controlPacket": "publish",
        "mqv:topic": "wot/device_01/actions/setLed",
        "mqv:qos": "1",
        "mqv:retain": false
      }]
    }
  }
}
```

### Exemplo: propriedade de verificação

Trecho da TD [light_sensor_01.td.json](wot/scenario_2/light_sensor_01.td.json):

```json
{
  "properties": {
    "ledState": {
      "@type": "room:LightState",
      "type": "string",
      "enum": ["on", "off"],
      "readOnly": true,
      "observable": true,
      "forms": [{
        "href": "mqtt://mosquitto:1883",
        "op": ["readproperty", "observeproperty"],
        "contentType": "application/json",
        "mqv:controlPacket": "subscribe",
        "mqv:filter": "wot/device_01/properties/ledState",
        "mqv:qos": "0",
        "mqv:retain": true
      }]
    }
  }
}
```

Embora a Form declare `readproperty`, o protótipo implementa percepção passiva por assinatura MQTT; não realiza leitura ativa sob demanda.

### Vocabulário semântico experimental

O contexto local contém os prefixos `room` (`https://example.org/wot/room#`) e `mqv` (`http://www.example.org/mqtt-binding#`). São vocabulários experimentais, não ontologias oficiais nem uma implementação integral do binding MQTT do W3C.

| Tipo semântico | Significado |
|---|---|
| `room:LightState` | Estado lógico da fonte de luz. |
| `room:SetLightState` | Capacidade de modificar o estado da fonte de luz. |
| `room:Illuminance` | Iluminância em lux. |
| `room:LowIlluminance` / `room:HighIlluminance` | Ocorrências de baixa e alta iluminância. |
| `room:Temperature` / `room:Humidity` | Temperatura e umidade. |
| `room:AirConditionerState` / `room:SetAirConditionerState` | Estado e capacidade de controle representados pelo relé simulado. |
| `room:Overheating` | Ocorrência de superaquecimento. |

A correspondência semântica da V1 utiliza igualdade de IRIs expandidas. Não realiza inferência ontológica ou descoberta de equivalências entre vocabulários distintos.

## 7. Descoberta e interpretação

### Catálogo de TDs

O Node-RED carrega `wot/things/*.td.json` na inicialização por meio de `tdRegistry.js`, disponibilizado em `functionGlobalContext` no arquivo `settings.js`.

O Registry exige nomes locais compatíveis com `[a-z][A-Za-z0-9_]*`, correspondência entre nome do arquivo e `title`, `id` textual não vazio, contexto presente e identidades sem duplicidade. Arquivos inválidos interrompem o carregamento; um diretório existente e vazio é um catálogo válido, retornado como `[]`.

| Endpoint | Resultado |
|---|---|
| `GET /things` | HTTP 200 e array JSON com o catálogo. |
| `GET /things/:id` | HTTP 200 e TD individual (`application/td+json`); 404 se ausente. |
| `POST /act` | HTTP 202 e recibo de aceitação; erro HTTP se a solicitação for rejeitada. |

### Diagrama de sequência da descoberta

```mermaid
sequenceDiagram
    participant B as Bob
    participant W as WoTArt
    participant N as Node-RED
    participant R as TD Registry
    B->>W: discoverTDs(Raw)
    W->>N: GET /things
    N->>R: Retrieve catalog
    R-->>N: TD array
    N-->>W: HTTP 200 + JSON
    W-->>B: Raw catalog
    B->>B: catalog_received
    B->>W: interpretTDs(Raw, Facts)
    W->>W: Validate identities, Forms and DataSchemas
    W->>W: Generate structural and semantic facts
    W-->>B: Encoded facts
    B->>B: interpreted
    alt Nonempty facts
        B->>B: Add facts to belief base
        B->>B: discovery_complete / ready
    else No facts
        B->>B: empty_catalog
    end
```

Bob realiza até dez tentativas de acesso ao catálogo, com espera de dois segundos entre falhas. O cliente HTTP utiliza limites de cinco segundos para conexão e dez segundos para leitura. A interpretação e a adição de fatos possuem tratamentos de falha próprios.

| Estado de descoberta | Significado |
|---|---|
| `pending` | Estado inicial. |
| `catalog_received` | Catálogo recebido. |
| `interpreted` | Fatos gerados. |
| `ready` | Fatos incorporados; processamento de objetivos habilitado. |
| `empty_catalog` | Nenhum fato produzido (por exemplo, catálogo `[]`). |
| `catalog_access_failed` | Tentativas de acesso esgotadas. |
| `interpretation_failed` | Falha de interpretação. |
| `catalog_addition_failed` | Falha de incorporação dos fatos. |

`ready` não implica conhecimento suficiente para determinado objetivo: uma Thing pode ser descoberta mesmo sem nenhuma affordance compatível com a infraestrutura.

### Compatibilidade entre interpretador e resolvedor

A revisão final de `WoTArt.java` aproxima as validações do interpretador Java das verificações feitas pelo Node-RED:

| Elemento | Perfil suportado |
|---|---|
| Binding | `mqtt://mosquitto:1883`, `application/json`. |
| Properties | `observeproperty` com `subscribe` e tópico exato alcançável pelos filtros MQTT atuais. |
| Events | `subscribeevent` com `subscribe` e tópico exato alcançável pelos filtros atuais. |
| Actions | `invokeaction` com `publish`, tópico sem wildcards/NUL, QoS 0/1/2 e `mqv:retain` booleano `false`. |
| Dados de Properties e Events | `string`, `integer`, `number`; enum e limites numéricos suportados conforme o perfil. |
| Input de Actions | `string`, enum opcional; quando presente, deve ser não vazio e conter exclusivamente strings. |
| Semântica | `@type` textual ou array de tipos; expansão simples de prefixos locais ou IRIs absolutas. |

O interpretador omite affordances incompatíveis, inclusive aquelas cujos tópicos de observação são ambíguos no catálogo. Preserva a identidade das Things. Restrições fora do subconjunto suportado não são interpretadas como capacidades utilizáveis. O gateway continua validando cada interação concreta: a compatibilidade da descrição não assegura disponibilidade física nem entrega das mensagens.

Uma ação sem enum pode ser descrita por `td_action` e `td_action_input_type`, mas a regra deliberativa atual exige `td_action_input_value`. Assim, ações com entradas não enumeradas não são selecionadas automaticamente por Bob na V1.

## 8. Representação do conhecimento

A implementação utiliza uma separação conceitual entre conhecimento prévio de domínio e conhecimento contextual adquirido:

**K_agent = K_prior ∪ K_contextual**

### Conhecimento prévio (`K_prior`)

O agente conhece os objetivos discretos suportados e os tipos semânticos relevantes, não os recursos concretos:

```prolog
goal_action_type(light_on,"https://example.org/wot/room#SetLightState",on).
goal_action_type(light_off,"https://example.org/wot/room#SetLightState",off).
goal_property_type(light_on,"https://example.org/wot/room#LightState",on).
goal_property_type(light_off,"https://example.org/wot/room#LightState",off).
```

### Conhecimento contextual (`K_contextual`)

A interpretação das TDs produz fatos que descrevem os recursos e affordances suportados:

| Categoria | Predicados |
|---|---|
| Identidade | `td_thing(T,Id)` |
| Property | `td_property(T,P)`, `td_property_data_type(T,P,Type)`, `td_property_semantic_type(T,P,IRI)` |
| Restrições de Property | `td_property_unit`, `td_property_minimum`, `td_property_maximum`, `td_property_has_enum`, `td_property_enum_value` |
| Action | `td_action(T,A)`, `td_action_semantic_type(T,A,IRI)` |
| Entrada de Action | `td_action_input_type(T,A,Type)`, `td_action_input_value(T,A,V)` |
| Event | `td_event(T,E)`, `td_event_data_type(T,E,Type)`, `td_event_semantic_type(T,E,IRI)` |
| Restrições de Event | `td_event_unit`, `td_event_minimum`, `td_event_maximum`, `td_event_has_enum`, `td_event_enum_value` |
| Estados e ocorrências | `latest_report(T,P,V)`, `latest_event(T,E,D)` |

Exemplo do Scenario 2:

```prolog
td_action(light_actuator_01,setLed).
td_action_input_type(light_actuator_01,setLed,string).
td_action_input_value(light_actuator_01,setLed,on).
td_action_semantic_type(light_actuator_01,setLed,"https://example.org/wot/room#SetLightState").
td_property(light_sensor_01,ledState).
td_property_data_type(light_sensor_01,ledState,string).
td_property_semantic_type(light_sensor_01,ledState,"https://example.org/wot/room#LightState").
latest_report(light_sensor_01,ledState,off).
```

A revisão do artefato utiliza uma conversão uniforme de valores para os fatos extraídos e as percepções recebidas: strings compatíveis com nomes de átomos, como `on`, são átomos Jason; textos como `"high power"` são strings; números JSON são termos numéricos. Tipos de dados e tipos semânticos permanecem separados. Os valores enumerados de Properties e Events são filtrados pelo tipo e pelos limites declarados.

O catálogo bruto é mantido em `td_catalog(Raw)`. Crenças operacionais como `discovery_status` e `goal_running` não devem ser confundidas com conhecimento de domínio. Os resultados de objetivos representam o último processamento de cada objetivo, não afirmações de que todas as condições estejam simultaneamente satisfeitas.

## 9. Percepção, atuação e verificação

### Interface CArtAgO

O arquivo [main.jcm](app_jacamo/main.jcm) configura o workspace `wot_ws`, o artefato `wot_gateway` e o namespace perceptivo `room_01`:

```jcm
mas main {
    agent bob {
        focus: room_01::wot_ws.wot_gateway
    }
    workspace wot_ws {
        artifact wot_gateway: net.WoTArt("http://nodered:1880/act", "http://nodered:1880/things")
    }
    platform: jacamo.rest.JCMRest("--rest-port 8080")
              jacamo.platform.EnvironmentWebInspector("false")
}
```

| Operação de `WoTArt` | Responsabilidade |
|---|---|
| `discoverTDs` / `getTD` | Obter catálogo ou TD individual. |
| `interpretTDs` | Produzir fatos simbólicos. |
| `reporting` | Criar ou atualizar propriedade observável `property_state(T,P,V)`. |
| `monitoring` | Emitir sinal `event_occurrence(T,E,D)`. |
| `communication` | Emitir sinal `goal_request(G)`. |
| `invokeTD` | Enviar uma solicitação de ação e validar o recibo. |

### Fluxo de percepção

```mermaid
sequenceDiagram
    participant T as Thing
    participant M as Mosquitto
    participant N as Node-RED
    participant W as WoTArt
    participant B as Bob
    T->>M: Publish property or event
    M-->>N: MQTT message
    N->>N: Resolve exact Form and validate DataSchema
    alt Compatible property
        N->>W: reporting(JSON) via REST
        W-->>B: Observable property state
        B->>B: Update latest_report if TD known
    else Compatible event
        N->>W: monitoring(JSON) via REST
        W-->>B: Event signal
        B->>B: Update latest_event if TD known
    else No valid unique description
        N->>N: Reject and log warning
    end
```

O gateway identifica a affordance pelo tópico descrito em `mqv:filter`, não pela interpretação do nome contido no tópico. Uma mensagem sem descrição correspondente não é encaminhada ao artefato. O artefato mantém estados observáveis por par Thing/Property; Bob registra diagnósticos de percepções desconhecidas ou anteriores à descoberta, e utiliza somente estados de propriedades conhecidas para avaliar objetivos.

Properties representam estado; Events representam ocorrências. Um evento de alta iluminância pode permanecer como último evento registrado mesmo quando a iluminância atual já mudou.

### Fluxo de atuação e verificação

```mermaid
sequenceDiagram
    participant B as Bob
    participant W as WoTArt
    participant N as Node-RED
    participant M as Mosquitto
    participant A as Acting Thing
    participant O as Observing Thing
    B->>B: Assess goal and select candidate
    B->>W: invokeTD(Ta, Action, Input)
    W->>N: POST /act
    N->>N: Resolve Action Form and validate input
    alt Valid request
        par Command dispatch
            N->>M: Publish MQTT command
            M-->>A: Command
        and Acceptance response
            N-->>W: HTTP 202 + receipt
            W->>W: Validate status, identity and source
            W-->>B: Valid receipt or operation failure
        end
        Note over A,O: Logical observation and actuation may belong to different Things
        opt State reported by observing interface
            O->>M: Publish observed state
            M-->>N: MQTT property
            N->>W: reporting(JSON)
            W-->>B: property_state(To,P,V)
        end
        Note over B: With valid receipt, verify expected state<br/>Result is achieved or not_confirmed
    else Invalid request
        N-->>W: HTTP error
        W-->>B: Operation failure
        B->>B: action_failed
    end
```

A verificação utiliza a propriedade selecionada, que pode pertencer a uma Thing distinta da atuadora. A resposta HTTP 202 indica aceitação pelo gateway, não confirmação de entrega MQTT, execução física ou causalidade entre ação e observação.

### Contratos de comunicação

**MQTT:** os filtros de percepção configurados no Node-RED são `wot/+/properties/+` e `wot/+/events/+`. Os tópicos concretos são resolvidos pelas Forms. O ESP32 e o simulador usam JSON primitivo para propriedades, eventos e entradas de ações.

| Tópico físico | Exemplo de payload JSON | Retenção |
|---|---|---|
| `wot/device_01/properties/illuminance` | `350` | Sim |
| `wot/device_01/properties/ledState` | `"on"` | Sim |
| `wot/device_01/actions/setLed` | `"off"` | Não |
| `wot/device_01/events/lowIlluminance` | `72` | Não |
| `wot/device_01/events/highIlluminance` | `849` | Não |
| `wot/device_02/properties/temperature` | `25.4` | Sim |
| `wot/device_02/properties/humidity` | `48.2` | Sim |
| `wot/device_02/properties/relayState` | `"off"` | Sim |
| `wot/device_02/actions/setRelay` | `"on"` | Não |
| `wot/device_02/events/overheating` | `41.8` | Não |
| `wot/agents/bob` | `{"goal":"light_on"}` | Não |

**REST Node-RED → WoTArt:** `POST http://mas:8080/workspaces/wot_ws/artifacts/wot_gateway/operations/<operation>/execute`.

A API recebe uma lista de argumentos; cada uma das três operações de entrada recebe uma string contendo JSON. Exemplo de corpo efetivo de `reporting`:

```json
["{\"thing\":\"light_sensor_01\",\"property\":\"ledState\",\"value\":\"on\"}"]
```

**REST WoTArt → Node-RED:** exemplo de `POST /act` no Scenario 2:

```json
{
  "functor": "action",
  "terms": [
    {"value": "light_actuator_01"},
    {"value": "setLed"},
    {"value": "on"}
  ]
}
```

Exemplo ilustrativo de resposta HTTP 202:

```json
{
  "action_id": "example-request-id",
  "status": "accepted",
  "thing": "light_actuator_01",
  "action": "setLed",
  "source": "td"
}
```

O artefato exige HTTP 202, `action_id` textual não vazio, `status` igual a `accepted`, Thing e Action correspondentes à solicitação e `source` igual a `td`. Recibos inválidos ou falhas HTTP são tratados como falha de invocação. Não há reenvio automático de ações nem persistência ou correlação física pelo `action_id`.

## 10. Raciocínio orientado a objetivos

As regras em [bob.asl](app_jacamo/bob.asl) combinam conhecimento prévio e fatos descobertos para identificar observações e ações candidatas.

```prolog
property_value(T,P,V) :-
    td_property(T,P) & room_01::property_state(T,P,V).

property_accepts(T,P,V) :- td_property_enum_value(T,P,V).
property_accepts(T,P,V) :-
    td_property_data_type(T,P,string) & not td_property_has_enum(T,P).

goal_observation(G,T,P,V) :-
    goal_property_type(G,Type,V) & td_property(T,P) &
    td_property_data_type(T,P,string) &
    td_property_semantic_type(T,P,Type) & property_accepts(T,P,V).

candidate_action(G,T,A,V) :-
    goal_action_type(G,Type,V) & td_action(T,A) &
    td_action_semantic_type(T,A,Type) &
    td_action_input_type(T,A,string) & td_action_input_value(T,A,V).
```

No Scenario 2, essas regras permitem derivar `goal_observation(light_on,light_sensor_01,ledState,on)` e `candidate_action(light_on,light_actuator_01,setLed,on)`. As relações são derivadas por consulta às crenças e regras; não precisam estar materializadas como fatos permanentes.

### Fluxo deliberativo

```mermaid
flowchart TD
    G["Receive high-level goal"] --> S{"Supported goal?"}
    S -->|No| U["unsupported"]
    S -->|Yes| D{"Discovery ready?"}
    D -->|No| SR["Seek Required / discovery status"]
    D -->|Yes| O["Find candidate observations"]
    O --> N{"Number of observations"}
    N -->|0| SP["Seek Required / no_verification_property"]
    N -->|More than 1| DP["Deliberation Required / ambiguous_verification"]
    N -->|1| E["Assess observed state"]
    E --> C{"Goal satisfaction"}
    C -->|Unknown after wait| SU["Seek Required / state_unknown"]
    C -->|Satisfied| NO["No Act / already_satisfied"]
    C -->|Not satisfied| A["Find candidate actions"]
    A --> Q{"Number of actions"}
    Q -->|0| SA["Seek Required / no_candidate"]
    Q -->|More than 1| DA["Deliberation Required / ambiguous"]
    Q -->|1| R["Recheck state and compatibility"]
    R -->|Satisfied| NO
    R -->|Unknown| SU
    R -->|Unsatisfied and compatible| ACT["Act / invoke TD"]
    ACT -->|Invocation failed| F["action_failed"]
    ACT -->|Valid receipt| V["Verify expected state"]
    V -->|Expected state observed| OK["achieved"]
    V -->|Timeout| NC["not_confirmed"]
```

A avaliação do estado precede a seleção de uma ação. Uma segunda avaliação evita atuar caso o objetivo tenha sido satisfeito nesse intervalo. A ausência de um estado conhecido não é interpretada como falsidade da condição.

### Decisões e resultados

| Condição | Decisão | Resultado |
|---|---|---|
| Objetivo já satisfeito | `no_act` | `already_satisfied` |
| Ação necessária e condição esperada observada | `act` | `achieved` |
| Nenhuma propriedade relevante | `seek_required` | `no_verification_property` |
| Estado não observado | `seek_required` | `state_unknown` |
| Nenhuma ação compatível | `seek_required` | `no_candidate` |
| Múltiplas propriedades candidatas | `deliberation_required` | `ambiguous_verification` |
| Múltiplas ações candidatas | `deliberation_required` | `ambiguous` |
| Ação aceita sem condição esperada observada | `act` | `not_confirmed` |
| Falha de invocação | `act` | `action_failed` |
| Descoberta não pronta | `seek_required` | Estado da descoberta, por exemplo `empty_catalog` |
| Objetivo não suportado | Nenhuma | `unsupported` |

O código também possui tratamento `unexpected_failure` para falhas inesperadas do objetivo. As esperas por estado e verificação usam até 20 intervalos de 500 ms (10 s nominais, além do processamento). A admissão de objetivos utiliza `goal_running`, permitindo uma solicitação ativa por vez. Solicitações concorrentes são rejeitadas com mensagem de log, não enfileiradas.

**Seek Required** indica necessidade de conhecimento adicional; não executa Seek. **Deliberation Required** indica necessidade de escolher entre alternativas; não realiza essa escolha.

## 11. Cenários experimentais

| Cenário | Organização | Objetivo experimental |
|---|---|---|
| [Scenario 1](wot/scenario_1/) | `device_01` e `device_02`, com affordances integradas em cada TD. | Operação com recursos heterogêneos. |
| [Scenario 2](wot/scenario_2/) | `light_sensor_01`, `light_actuator_01`, `light_notifier_01`. | Separação lógica de observação, atuação e notificação. |
| [Scenario 3](wot/scenario_3/) | `room_monitor_02`, `lamp_controller_02`, `room_notifier_02`. | Independência dos identificadores concretos. |

O Scenario 2 é a configuração padrão do catálogo ativo. Nos Scenarios 2 e 3, três TDs representam interfaces lógicas do mesmo ESP32. Isso permite testar independência entre affordances sem afirmar que há três dispositivos físicos distintos.

| Interface | Scenario 1 (ESP32) | Scenario 2 | Scenario 3 |
|---|---|---|---|
| Thing observadora | `device_01` | `light_sensor_01` | `room_monitor_02` |
| Property de estado | `ledState` | `ledState` | `lampStatus` |
| Thing atuadora | `device_01` | `light_actuator_01` | `lamp_controller_02` |
| Action | `setLed` | `setLed` | `switchLamp` |
| Thing notificadora | `device_01` | `light_notifier_01` | `room_notifier_02` |
| Evento de baixa iluminância | `lowIlluminance` | `lowIlluminance` | `insufficientBrightness` |
| Evento de alta iluminância | `highIlluminance` | `highIlluminance` | `brightnessExceeded` |

Os três cenários preservam os tipos semânticos relevantes e os tópicos físicos de comunicação. Não é necessário alterar `bob.asl` para alternar os cenários.

### Ambiente físico e simulado

O ESP32 controla o LED e gera iluminância simulada entre 0 e 1000 lx a cada 10 s. O estado do LED é publicado na conexão MQTT, após um comando e periodicamente. Os eventos são emitidos na entrada das zonas de baixa iluminância (0–99 lx) ou alta iluminância (801–1000 lx).

O simulador Python publica temperatura e umidade a cada 10 s, reporta o relé na conexão e após comandos e gera evento de superaquecimento na entrada da zona acima de 40 °C. Não representa um modelo causal de climatização. O agente atual possui apenas objetivos de iluminação; o segundo dispositivo é utilizado para testar heterogeneidade de descrições e percepções.

## 12. Instalação e execução

### Pré-requisitos

Docker Engine e Docker Compose com o comando `docker compose`; Python 3.10.12 e Paho MQTT 1.6.1 para os scripts; ESP32 com Arduino IDE ou toolchain equivalente e as bibliotecas do sketch; acesso à rede do host onde o broker será executado. Os comandos de shell abaixo pressupõem Linux ou ambiente compatível com Bash. Consulte [ENVIRONMENT.md](ENVIRONMENT.md) para as versões e referências das imagens efetivamente utilizadas.

### 12.1. Configuração local

A distribuição V1.0 contém valores ilustrativos de configuração nos clientes Python e no firmware ESP32. As credenciais reais não são necessárias para consultar o código. Para executar o sistema, utilize uma cópia de trabalho local destinada aos experimentos, separada da cópia que será versionada ou publicada. O `.gitignore` protege arquivos locais excluídos do controle de versão, mas não impede que alterações de credenciais em arquivos-fonte rastreados sejam incluídas em commits.

#### a) Broker MQTT — criar credenciais locais

O Mosquitto está configurado com `allow_anonymous false` e `password_file /mosquitto/config/passwd`. O arquivo `passwd` não acompanha a distribuição. Na raiz da cópia de execução, crie os diretórios locais e gere um novo arquivo de senhas:

```bash
mkdir -p mosquitto/config mosquitto/data mosquitto/log

docker compose run --rm --no-deps --user 0:0 --entrypoint sh mosquitto -c '
  set -e
  file=/mosquitto/config/passwd
  if [ -e "$file" ]; then
    echo "Password file already exists; not overwriting." >&2
    exit 1
  fi
  mosquitto_passwd -c "$file" wot_user
  chown mosquitto:mosquitto "$file"
  chmod 600 "$file"
'
```

Informe uma nova senha quando solicitado. `wot_user` é apenas um nome de usuário ilustrativo. O comando pressupõe a imagem Eclipse Mosquitto declarada no Compose, com o usuário `mosquitto` disponível. A opção `-c` cria um arquivo de senhas; não a utilize para acrescentar usuários a um arquivo existente. O arquivo local deve permanecer acessível ao broker, sem ser publicado. Use credenciais próprias, diferentes das credenciais anteriormente versionadas.

Verifique as permissões dos diretórios montados pelo Compose, especialmente `node-red/`, `app_jacamo/` e `mosquitto/`. Os processos dos contêineres precisam de acesso de leitura aos arquivos necessários e de escrita aos seus diretórios de runtime. Se houver falha de permissão, consulte os logs e o usuário efetivo do contêiner antes de ajustar a propriedade dos arquivos; não utilize permissões globais irrestritas.

#### b) Clientes Python

Os arquivos [AppMsgBob.py](AppMsgBob.py) e [AppDevice.py](AppDevice.py) contêm as seguintes declarações:

```python
BROKER = os.environ.get("MQTT_HOST", "localhost")
PORT = int(os.environ.get("MQTT_PORT", "1883"))
user = "MQTT_USER"
pwd = "MQTT_PASSWORD"
```

Substitua **somente na cópia de execução local** os valores ilustrativos de `user` e `pwd` pelo usuário e pela senha criados no broker. `MQTT_HOST` e `MQTT_PORT` podem ser definidos por variáveis de ambiente; na execução no próprio host Docker, os valores padrão `localhost` e `1883` são suficientes.

Nesta versão, `"MQTT_USER"` e `"MQTT_PASSWORD"` são strings literais, não leituras de variáveis de ambiente. Portanto, exportar variáveis com esses nomes ou criar um `.env` não modifica a autenticação dos scripts. A externalização dessas credenciais é uma melhoria de configuração possível, mas não é necessária para utilizar os arquivos atuais.

Prepare o ambiente Python:

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
export MQTT_HOST=localhost
export MQTT_PORT=1883
python -m pip show paho-mqtt
```

O arquivo [requirements.txt](requirements.txt) fixa `paho-mqtt==1.6.1`, versão registrada para a V1.0 e compatível com os callbacks dos scripts. Não atualize a dependência desnecessariamente para reproduzir a baseline. Em outro terminal, reative o ambiente virtual antes de executar os clientes.

#### c) Firmware ESP32

Abra [sketchESP/sketchESP.ino](sketchESP/sketchESP.ino) na Arduino IDE e configure os campos abaixo na cópia local do sketch:

```cpp
/* Credenciais WiFi */
const char* ssid     = "SSID";
const char* password = "PASSWORD";

/* Credenciais Broker MQTT */
const char* mqttServer   = "MQTT_SERVER";
const char* mqttUser     = "MQTT_USER";
const char* mqttPassword = "MQTT_PASSWORD";
constexpr int mqttPort   = 1883;
```

| Campo | Configuração local |
|---|---|
| `ssid` | Nome da rede Wi-Fi utilizada pelo ESP32. |
| `password` | Senha da rede Wi-Fi. |
| `mqttServer` | Endereço IP ou nome do host Docker acessível pelo ESP32. |
| `mqttUser` | Usuário criado no broker MQTT. |
| `mqttPassword` | Senha criada no broker MQTT. |
| `mqttPort` | Porta publicada pelo broker (1883 no Compose). |

O hostname interno `mosquitto` é utilizado pelos serviços da rede Docker, não pelo ESP32 conectado à rede Wi-Fi. Utilize o endereço do host alcançável na rede de laboratório. Preserve os tópicos MQTT e o restante da lógica do firmware. Selecione o modelo correto da placa e instale as bibliotecas ArduinoJson e PubSubClient; WiFi é fornecida pelo core ESP32. Consulte [ENVIRONMENT.md](ENVIRONMENT.md) para as versões registradas e as informações de firmware ainda não documentadas.

O firmware atual não depende de `secrets.h`; não é necessário criar esse arquivo para executar esta versão. Não publique uma cópia do sketch preenchida com credenciais reais.

#### d) Node-RED — configurar o broker

Após iniciar os serviços na seção 12.3, acesse `http://localhost:1880`. Abra a configuração do broker de um nó MQTT do fluxo WoT Gateway e confirme:

| Campo | Valor |
|---|---|
| Server | `mosquitto` |
| Port | `1883` |
| Username | Usuário criado no broker local. |
| Password | Senha criada no broker local. |

Informe as credenciais na aba de segurança do broker e clique em **Update**, **Done** e **Deploy**, conforme a interface do editor. O broker interno é compartilhado pelos nós MQTT. A configuração de credenciais deve permanecer nos arquivos locais gerados pelo Node-RED; não publique esses arquivos. Aguarde a indicação de conexão dos nós MQTT antes de enviar objetivos.

A comunicação da V1.0 foi projetada para uma rede de laboratório confiável; o MQTT não utiliza TLS nesta configuração e as interfaces HTTP de administração e REST não estão protegidas por autenticação na configuração distribuída. Não exponha os serviços diretamente à Internet.

### 12.2. Selecionar o catálogo ativo

O snapshot de referência já contém o Scenario 2 em `wot/things/`. Para alternar, **preserve antes quaisquer TDs experimentais que queira reproduzir**, pois o comando abaixo remove os arquivos `.td.json` do catálogo ativo. Não combine os três cenários: isso pode duplicar interfaces e tópicos.

```bash
# Executar a partir da raiz do projeto.
# Alterar para scenario_1 ou scenario_3 conforme o experimento.
scenario=scenario_2
mkdir -p wot/things
find wot/things -maxdepth 1 -type f -name '*.td.json' -delete
cp "wot/$scenario/"*.td.json wot/things/
```

### 12.3. Inicializar os serviços

```bash
docker compose config --quiet
docker compose up -d
docker compose ps
docker compose logs -f mas
```

| Interface | Acesso no host |
|---|---|
| Node-RED | `http://localhost:1880` |
| Catálogo | `http://localhost:1880/things` |
| JaCaMo REST API | `http://localhost:8080` |
| Jason Mind Inspector | `http://localhost:3272` (agente `bob`) |
| MQTT broker | `localhost:1883` |

Verifique o catálogo ativo (com `curl` e, opcionalmente, `jq`):

```bash
curl -fsS http://localhost:1880/things
curl -fsS http://localhost:1880/things/light_sensor_01
```

A segunda consulta é específica do Scenario 2. Configure o broker MQTT no Node-RED conforme a seção 12.1(d) e confirme sua conexão. Aguarde o log `Discovery status: ready` e, após conectar o ESP32, a primeira percepção da propriedade de verificação. Se houver mudanças nas TDs, reinicie primeiro o Node-RED, confirme o catálogo e então reinicie o MAS:

```bash
docker compose restart nodered
curl -fsS http://localhost:1880/things
docker compose restart mas
```

Caso a API do Node-RED ainda não esteja acessível, repita a consulta após sua inicialização, antes de reiniciar o MAS. A descoberta não é atualizada automaticamente durante a permanência do agente.

### 12.4. Executar o ambiente e enviar objetivos

Grave a cópia local configurada do sketch no ESP32 e confirme sua conexão MQTT. Para o Scenario 1, opcionalmente execute também o simulador em outro terminal, após a configuração local:

```bash
python AppDevice.py
```

Em um terminal, execute:

```bash
python AppMsgBob.py
```

Com o LED inicialmente desligado e o estado conhecido pelo agente, envie uma solicitação por vez:

```text
light_on
light_on
light_off
light_off
```

O cliente envia `{"goal":"light_on"}` ou `{"goal":"light_off"}` ao tópico `wot/agents/bob`. Não informa Thing, Action ou parâmetro.

| Solicitação | Resultado esperado |
|---|---|
| `light_on` | `act` / `achieved` |
| `light_on` novamente | `no_act` / `already_satisfied` |
| `light_off` | `act` / `achieved` |
| `light_off` novamente | `no_act` / `already_satisfied` |

Exemplo de log esperado no Scenario 2, omitindo detalhes intermediários:

```text
[bob] High-level goal: light_on
[bob] Goal observation: light_sensor_01 ledState expected = on
[bob] Current state: light_sensor_01 ledState = off
[bob] Goal not satisfied: light_on
[bob] Selected action: light_actuator_01 setLed on
[bob] Decision: light_on = act
[bob] Action accepted: {...}
[bob] Property updated: light_sensor_01 ledState = on
[bob] Goal result: light_on = achieved
```

Como controle negativo adicional, envie `unknown_goal` após a conclusão das quatro solicitações. O resultado esperado é `unsupported`, sem invocação de ação. Esse caso foi validado anteriormente e não faz parte das quatro solicitações da regressão final.

Acompanhe a execução no terminal do MAS, nos nós Debug do Node-RED e no Mind Inspector. Para interromper os serviços sem remover volumes:

```bash
docker compose stop
```

### 12.5. Preparação para publicação e reprodução da baseline

A distribuição de referência contém o Scenario 2 ativo, `main.jcm` apontando para `/act`, o fluxo operacional WoT Gateway sem `/test/act`, `requirements.txt` e `ENVIRONMENT.md`. A regressão operacional foi aprovada (seção 13). Preserve essa configuração como baseline funcional.

O código destinado à distribuição contém valores ilustrativos nos clientes. A cópia pública deve ser preparada sem o histórico Git anterior e sem dados de runtime. A configuração real deve ser realizada em uma cópia de execução local independente.

Antes de publicar ou contribuir com o projeto:

1. Utilize credenciais próprias e renove quaisquer credenciais que tenham sido registradas no histórico anterior. Não reutilize o arquivo `passwd` de desenvolvimento. Se credenciais antigas já tiverem sido compartilhadas, substituí-las no código atual não elimina a exposição histórica.
2. Exclua `.env`, arquivos de senhas, credenciais e configurações locais do Node-RED, certificados privados, backups, dados de runtime, `.venv/`, `node_modules/` e classes geradas. Confira o índice com `git ls-files`, `git status --short` e `git diff --cached`. Não publique valores reais inseridos nos clientes Python ou no sketch ESP32: esses arquivos são rastreados e o `.gitignore` não os protege.
3. Para a primeira distribuição, preserve privadamente o repositório de desenvolvimento e utilize um histórico Git novo, com somente fontes revisadas e documentação. Em contribuições posteriores, não inclua credenciais ou dados gerados nos commits.
4. Valide uma cópia limpa da distribuição, configurada com credenciais próprias conforme a seção 12.1. Execute o teste de referência (on/on/off/off) e o controle negativo `unknown_goal`. Confirme duas invocações aceitas, dois resultados `achieved`, dois resultados `already_satisfied`, `unsupported` no controle negativo e estado final reportado `off`. Essa regressão de distribuição é distinta do teste de referência já registrado na seção 13.
5. Preserve os três cenários, as evidências experimentais sanitizadas e os digests documentados em [ENVIRONMENT.md](ENVIRONMENT.md).

O protótipo utiliza serviços locais sem autenticação REST/TLS configurada e portas publicadas no host. Use uma rede de laboratório confiável e restrinja o acesso. Não exponha esses serviços diretamente à Internet.

## 13. Validação experimental

A validação funcional foi realizada incrementalmente, com logs do JaCaMo, Node-RED e Mind Inspector e observação do ESP32. Nos experimentos de renomeação e conhecimento insuficiente, o código deliberativo do agente foi preservado; o ambiente disponibilizou configurações diferentes de TDs.

| ID | Experimento | Resultado observado na campanha V1 |
|---|---|---|
| E01 | Ingresso em ambiente em operação | Descoberta e operação reportadas. |
| E02 | Operação simultânea com dois dispositivos | Seleção do ESP32 para objetivo de iluminação, conforme relato. |
| E03 | Separação lógica entre observação, atuação e notificação | Ação e verificação por Things distintas. |
| E04 | Avaliação do estado antes da atuação | `act` e `no_act`. |
| E05 | Renomeação da Action | `setLamp` selecionada e objetivos confirmados. |
| E06 | Renomeação da Property | Verificação pelo novo identificador, no cenário combinado. |
| E07 | Alteração das identidades das Things | Operação com novos identificadores no Scenario 3. |
| E08 | Renomeação combinada de Things e affordances | Objetivos on/on/off/off e recepção dos eventos renomeados. |
| E09 | Ausência da TD atuadora, objetivo insatisfeito | `seek_required` / `no_candidate`. |
| E10 | Propriedade sem tipo semântico relevante | `seek_required` / `no_verification_property`. |
| E11 | Input incompatível com o objetivo | `seek_required` / `no_candidate`. |
| E12 | Propriedade conhecida, mas sem estado | `seek_required` / `state_unknown`. |
| E13 | Múltiplas ações candidatas | `deliberation_required` / `ambiguous`. |
| E14 | Múltiplas propriedades candidatas | `deliberation_required` / `ambiguous_verification`. |
| E15 | Ação aceita sem resultado observado | `act` / `not_confirmed`. |
| E16 | Objetivo satisfeito sem TD atuadora | `no_act` / `already_satisfied`. |
| EMPTY | Catálogo vazio | `seek_required` / `empty_catalog`, para ambos os objetivos. |
| INVALID | Objetivo desconhecido | `unsupported`. |
| E17 | Falha de acesso ao catálogo | `seek_required` / `catalog_access_failed`. |
| E18 | Falha de invocação REST | `act` / `action_failed`. |
| E19 | Solicitações concorrentes | Segunda solicitação rejeitada durante a verificação do primeiro objetivo; nova solicitação admitida após `not_confirmed`. |
| E20 | QoS incompatível na Form da ação | 27 fatos; ação omitida; `light_on` → `seek_required` / `no_candidate`; `light_off` → `no_act` / `already_satisfied`. |
| E21 | Input DataSchema não suportado | 27 fatos; ação omitida; mesmos resultados deliberativos do E20. |
| E22 | Form de observação fora dos filtros MQTT | 26 fatos; propriedade de estado omitida; ambos os objetivos → `seek_required` / `no_verification_property`. |
| E23 | Representação uniforme de strings | 35 fatos; string `"high power"` confirmada nos fatos e percepções; outros valores textuais recebidos; número `250` rejeitado. |
| E24 | Validação de recibos HTTP | 32 fatos; um recibo válido aceito com `not_confirmed`, nove respostas rejeitadas com `action_failed`. Cobertura individual de 11 subtestes não integralmente demonstrada. |

Os testes E13 e E14 validam o reconhecimento de múltiplas descrições candidatas, não a seleção entre atuadores físicos independentes nem a resolução de conflitos entre leituras reais de dois sensores. E15 distingue aceitação de ação e satisfação do objetivo; E18 distingue falha de invocação de ausência do resultado esperado.

### Reprodução dos testes negativos

Use cópias das TDs do Scenario 2 (ou Scenario 3, quando indicado), mantendo somente a configuração de teste no catálogo ativo. Reinicie o Node-RED e o MAS após alterações. Aguarde o estado inicial requerido antes de solicitar o objetivo.

| ID | Modificação experimental |
|---|---|
| E09/E16 | Com LED ligado, retire a TD atuadora. Envie `light_on` e depois `light_off`. |
| E10 | Retire `@type` de `ledState` sem remover a propriedade. |
| E11 | Restrinja o enum da ação a `off`; LED desligado; solicite `light_on`. |
| E12 | Aponte a Form do estado para `wot/device_01/properties/unavailableLedState`; solicite objetivo e aguarde. |
| E13 | Adicione outra ação com tipo semântico e valores compatíveis, usando identidade local e `id` distintos. |
| E14 | Adicione uma segunda propriedade `LightState` com identidade e tópico distintos, sem duplicar o tópico da iluminância. |
| E15 | Altere o tópico da ação para `wot/device_01/actions/unavailableSetLed`; LED desligado; solicite `light_on`. |
| EMPTY | Mantenha `things/` existente, sem TDs; solicite ambos os objetivos. |
| E17 | Interrompa o Node-RED, reinicie o MAS e aguarde a falha de descoberta; restabeleça o Node-RED e solicite objetivo sem reiniciar Bob. |
| E18 | Configure temporariamente o endpoint de ação como `/unavailableAct` em `main.jcm`, preservando `/things`; reinicie o MAS e solicite objetivo insatisfeito. |
| E19 | Use o endpoint experimental `/test/act` com recibo válido e sem MQTT Out. Com LED desligado, envie `light_on`; durante a verificação (após `Action accepted` e antes de `not_confirmed`), envie `light_off`. Após a conclusão, envie novamente `light_off`. |
| E20 | Altere `mqv:qos` da ação `setLed` para `"3"`. Com LED desligado, solicite `light_on` e depois `light_off`. |
| E21 | Preserve o QoS original e acrescente `"minLength": 2` ao Input DataSchema de `setLed`. Repita os objetivos do E20. |
| E22 | Altere o `mqv:filter` de `ledState` para `environment/room/ledState`. Envie os dois objetivos; a ação permanece descrita, mas não há propriedade de verificação compatível. |
| E23 | Acrescente `"high power"`, `"ON"` e `"250"` ao enum de `ledState` e aponte sua Form para `wot/device_01/properties/testLedState`. Publique os valores como JSON string e `250` como número (controle negativo); não envie objetivos neste teste sintético. |
| E24 | Configure um fluxo HTTP POST `/test/act` isolado, com Function que gera recibos controlados e HTTP Response, sem MQTT Out. Valide a rota com `curl`, configure temporariamente o endpoint de atuação do `main.jcm`, reinicie o MAS e execute cada caso com LED desligado. |

No E19, o endpoint experimental permite manter a primeira intenção em verificação sem modificar o agente, as TDs ou o firmware. O bloqueio de concorrência foi observado no MAS em um experimento; após o resultado `not_confirmed`, a nova solicitação de `light_off` foi admitida e retornou `already_satisfied`. A crença `goal_running` não estava presente na captura final.

Para reproduzir o E24, o fluxo experimental deve receber o mesmo corpo JSON de `POST /act` (seção 9). No caso válido, retorne HTTP 202 e um objeto com `action_id` textual não vazio, `status: "accepted"`, `thing` e `action` iguais à solicitação e `source: "td"`. Para cada controle negativo, altere somente o campo ou código HTTP indicado na matriz abaixo. O endpoint experimental não deve publicar comandos MQTT; o LED permanece desligado. Registre o nome do caso, código HTTP, corpo de resposta e resultado do MAS. Aguarde a conclusão de cada objetivo antes de iniciar o seguinte.

| Caso planejado | Alteração controlada | Resultado esperado |
|---|---|---|
| `valid` | Recibo completo, HTTP 202 | `act` / `not_confirmed` |
| `missing_id` | Omitir `action_id` | `act` / `action_failed` |
| `empty_id` | `action_id: ""` | `act` / `action_failed` |
| `numeric_id` | `action_id: 123` | `act` / `action_failed` |
| `invalid_status` | `status: "completed"` | `act` / `action_failed` |
| `invalid_thing` | Thing diferente da solicitada | `act` / `action_failed` |
| `invalid_action` | Action diferente da solicitada | `act` / `action_failed` |
| `invalid_source` | `source: "manual"` | `act` / `action_failed` |
| `invalid_http_status` | HTTP 200 com corpo válido | `act` / `action_failed` |
| `http_error` | HTTP 404 | `act` / `action_failed` |
| `invalid_body` | HTTP 202 com corpo `[]` | `act` / `action_failed` |

Ao concluir, restaure o Scenario 2, o endpoint `/act`, desabilite ou remova o fluxo experimental e reinicie os serviços pertinentes. Os três cenários positivos estão no repositório; preserve separadamente os fluxos e TDs de teste e os logs sanitizados para reprodução integral da campanha.

### Revisão final da implementação Java

A última revisão acrescentou compatibilidade de Forms/DataSchemas, representação uniforme dos valores e validação do recibo HTTP. Na revisão de código, foram executadas 30 verificações Java isoladas (dependências JaCaMo/Jason/CArtAgO/Gson simuladas e servidor HTTP local) e 14 verificações isoladas das Functions reais do Node-RED. As listas de fatos permaneceram idênticas às anteriores para os três cenários: 60, 32 e 32 fatos, respectivamente. Essas verificações não substituem a compilação e a execução integradas com as dependências reais.

A regressão integrada realizada confirmou a compilação com as dependências reais do JaCaMo e os 32 fatos do Scenario 2. As quatro solicitações `light_on`, `light_on`, `light_off`, `light_off` produziram, respectivamente, `achieved`, `already_satisfied`, `achieved`, `already_satisfied`, com duas invocações aceitas; um objetivo desconhecido produziu `unsupported` (5/5 resultados esperados). Essa regressão precede os últimos testes experimentais realizados. Os logs posteriores também registram diagnósticos de falhas de invocação com o prefixo `[WoTArt]`. A campanha E01–E18, EMPTY e INVALID é acumulada e não representa reexecução integral de todos os casos sobre um único snapshot final. O snapshot de fechamento inclui o diagnóstico adicional de falhas de invocação (`[WoTArt]`), sem alteração das regras de decisão nem dos contratos de ação. A regressão operacional posterior está documentada a seguir.

### Evidências complementares da V1.0

| Experimento | Fatos esperados / observados | Evidência integrada | Avaliação |
|---|---|---|---|
| E19 | 32 / 32 | Rejeição de `light_off` durante processamento de `light_on`; `not_confirmed` e posterior `already_satisfied`. | Validado. |
| E20 | 27 / 27 | Identidade da Thing preservada, ação incompatível omitida, percepção mantida e ausência de candidata identificada. | Validado no agente; chamada direta opcional ao gateway não registrada. |
| E21 | 27 / 27 | Input DataSchema não suportado omitido; estado e objetivos avaliados normalmente. | Validado no agente; chamada direta opcional ao gateway não registrada. |
| E22 | 26 / 26 | `ledState` não incorporada; ação mantida; ambos os objetivos não executados; mensagens do tópico original rejeitadas. | Validado. |
| E23 | 35 / 35 | `"high power"` como string nos fatos e crenças; recepção de `"ON"`, `"250"` e `"on"`; rejeição de `250` numérico pelo gateway. | Mecanismo principal validado; capturas tipadas dos demais valores e da crença após o controle negativo não fornecidas. |
| E24 | 32 / 32 | Um controle positivo com aceitação e `not_confirmed`; nove rejeições com `action_failed`. | Mecanismo validado no ambiente integrado, cobertura individual parcial (10 solicitações registradas de 11 previstas). |

No E24, os logs do MAS registram as seguintes ocorrências:

| Diagnóstico / resultado observado | Quantidade |
|---|---:|
| Recibo válido aceito; `not_confirmed` | 1 |
| `Invalid action receipt: missing action_id` | 3 |
| `Invalid action receipt: unexpected status, identity or source` | 3 |
| HTTP 200 rejeitado | 1 |
| HTTP 404 rejeitado | 1 |
| `Invalid action receipt: expected object` | 1 |
| **Total** | **10** |

O controle positivo comprova que o artefato distingue aceitação de uma invocação e confirmação do objetivo. As nove falhas foram tratadas como `action_failed`, sem iniciar a verificação normal após uma resposta rejeitada. Os três casos de identificador e os três casos de status/identidade/origem são registrados com diagnósticos compartilhados; não há identificação individual de todos esses casos no recorte fornecido. Em particular, o grupo `invalid_status`, `invalid_thing`, `invalid_action`, `invalid_source` prevê quatro testes e apresenta três ocorrências. Não é possível identificar qual configuração não está documentada. O Debug Node-RED identifica explicitamente `invalid_http_status`, `http_error` e `invalid_body` no trecho disponível. A Function experimental foi adicionalmente exercitada em 11 verificações isoladas em Node.js, usando critérios de aceitação equivalentes; esse resultado não equivale a 11 testes integrados do Java.

A quantidade de fatos é uma medida descritiva da representação construída, não uma medida isolada de qualidade do conhecimento. Nos E20–E22, a exclusão de affordances incompatíveis produziu as alterações esperadas na capacidade do agente de avaliar ou satisfazer objetivos. No E23, a inclusão de novos valores de enum aumentou os fatos de restrição, sem introduzir novas capacidades físicas.

### Teste de referência da V1.0

Configuração: Scenario 2 (três TDs e 32 fatos), endpoint operacional `/act`, ESP32 conectado e estado inicial reportado `off`. O fluxo experimental `/test/act` não está presente no `flows.json` operacional do snapshot de fechamento. O registro fornecido confirma a compilação do artefato, a descoberta e o processamento dos quatro objetivos abaixo.

| Ordem | Objetivo | Estado inicial | Decisão | Resultado | Estado reportado após o objetivo |
|---:|---|---|---|---|---|
| 1 | `light_on` | `off` | `act` | `achieved` | `on` |
| 2 | `light_on` | `on` | `no_act` | `already_satisfied` | `on` |
| 3 | `light_off` | `on` | `act` | `achieved` | `off` |
| 4 | `light_off` | `off` | `no_act` | `already_satisfied` | `off` |

**Resultado: 4/4 solicitações com o comportamento esperado.** Os logs registram duas aceitações de ação no MAS e duas resoluções correspondentes no Node-RED, com percepção do estado esperado após cada invocação. Nenhum `action_failed` ou `not_confirmed` ocorreu nesse registro. O Mind Inspector apresenta `discovery_status(ready)`, o estado reportado `off` e os últimos resultados `already_satisfied` para os dois objetivos; estes são históricos do último processamento de cada objetivo, não condições ambientais simultaneamente verdadeiras. A crença `goal_running` não consta na captura final.

Recorte do log (linhas intermediárias omitidas):

```text
[bob] Discovery status: ready
[bob] Property updated: light_sensor_01 ledState = off
[bob] Decision: light_on = act
[bob] Property updated: light_sensor_01 ledState = on
[bob] Goal result: light_on = achieved
[bob] Decision: light_on = no_act
[bob] Goal result: light_on = already_satisfied
[bob] Decision: light_off = act
[bob] Property updated: light_sensor_01 ledState = off
[bob] Goal result: light_off = achieved
[bob] Decision: light_off = no_act
[bob] Goal result: light_off = already_satisfied
```

Nessa sequência, duas das quatro solicitações não demandaram atuação, correspondendo a 50% menos invocações que uma política hipotética de atuar a cada solicitação. Essa comparação descritiva não constitui benchmark de latência, energia ou generalização para outros ambientes. A regressão anterior também validou o objetivo não reconhecido (`unsupported`); ele não consta no registro de fechamento. Os resultados E23 e E24 mantêm as ressalvas de cobertura descritas acima.

### Conclusão experimental

A campanha fornece evidência de descoberta inicial, independência de identificadores concretos no perfil adotado, compatibilidade estrutural e tecnológica, percepção, avaliação de objetivos, seleção de interações, atuação, verificação, reconhecimento de insuficiência de conhecimento e tratamento de falhas. A V1.0 é uma baseline funcional para o escopo experimental definido; não é uma certificação de conformidade WoT, uma avaliação estatística de desempenho ou uma validação integral do modelo da tese. As lacunas documentais do E23 e E24 permanecem explicitadas. A regressão de fechamento foi aprovada no snapshot operacional. Para a distribuição pública, preserve os logs sanitizados e repita a regressão em uma instalação limpa com as credenciais configuradas localmente, conforme a seção 12.5.

## 14. Limitações e escopo

- Descoberta por catálogo HTTP conhecido na infraestrutura, carregado na inicialização; sem navegação por links ou atualização dinâmica das TDs.
- Subconjunto experimental de TD 1.1, DataSchemas e Forms MQTT. Não há validação integral do padrão, processamento JSON-LD completo ou interoperabilidade universal.
- Filtros de assinatura MQTT fixos no gateway; sem leitura ativa de propriedades ou seleção dinâmica de assinaturas.
- Contexto único de sala pressuposto. Não há relações explícitas de localização, identidade do objeto controlado ou efeitos entre recursos independentes.
- O último estado reportado pode estar desatualizado (inclusive mensagens retidas). Não há timestamp, expiração, monitoramento de disponibilidade ou correlação causal com uma ação específica.
- O intervalo periódico de publicação (10 s no ESP32) é semelhante à espera nominal do agente (10 s). A inicialização pode perder percepções antes da prontidão REST, do workspace ou da descoberta. Nos E19 e E24 foram observadas exceções `NoSuchElementException` em `TranslEnv.resolveWorkspace` antes da criação de `wot_ws`, compatíveis com uma condição de corrida de inicialização. O sistema recuperou-se nos registros analisados, mas não possui garantia geral de prontidão, reenvio de percepções ou recuperação automática. Um mecanismo de readiness check é uma evolução possível.
- A política conservadora só atua com uma observação e uma ação candidata selecionável; não implementa deliberação entre alternativas, Seek efetivo ou revisão dinâmica do conhecimento.
- Objetivos discretos, pontuais e recebidos externamente para experimentos. Não implementa objetivos ambientais contínuos.
- Iluminância e temperatura simuladas não são causalmente controladas pelo LED ou relé. O objetivo da V1 é verificar estado lógico do recurso, não conforto ambiental.
- Infraestrutura de laboratório sem autenticação REST configurada ou TLS; não deve ser exposta diretamente à Internet.

## 15. Relação com a pesquisa

A V1 fornece uma base experimental para investigar a combinação de conhecimento prévio de domínio com conhecimento contextual adquirido pelo agente:

```mermaid
flowchart LR
    E["Environment information"] --> D["Discovery"] --> S["Selection"] --> C["Construction"] --> I["Integration"]
    P["K_prior"] --> K["K_agent"]
    I --> K
    G["Goals"] --> X["Exploitation"]
    K --> X
    X --> O["Act / No Act / Seek"]
```

O diagrama representa a direção conceitual da pesquisa, não uma afirmação de que todas as operações estejam implementadas de forma independente na V1.

| Operação | Mecanismo inicial presente na V1 | Investigação posterior |
|---|---|---|
| Discovery | Obtenção de TDs. | Descoberta orientada a necessidades. |
| Selection | Filtragem por compatibilidade e relevância em consultas. | Seleção contextual de informações. |
| Construction | Derivação de relações de observação e ação a partir de fatos e regras. | Construção de conhecimento sobre relações, condições e efeitos. |
| Integration | Adição inicial dos fatos e atualização de estados. | Expansão, contração, revisão e validade temporal. |
| Exploitation | Avaliação de objetivos, decisão, atuação e verificação. | Deliberação, manutenção de objetivos e Seek efetivo. |

A implementação atual adiciona os fatos interpretados antes das consultas deliberativas; portanto, não constitui uma realização integral e sequencial das cinco operações do modelo proposto.

Um resultado importante é a distinção entre descoberta concluída e suficiência de conhecimento. No E16, o agente reconhece `light_on` como satisfeito mesmo sem conhecer uma ação. No E09, nas mesmas condições de descrição, identifica que não pode satisfazer `light_off`. O conhecimento necessário depende do objetivo e do estado observado, não apenas da quantidade de descrições disponíveis.

## 16. Evolução planejada

### V1 → V2 — Environmental Goal-oriented Arrive-and-Operate

| Aspecto | V1 | V2 pretendida |
|---|---|---|
| Objetivo | Ligar/desligar a luz | Manter iluminação adequada |
| Condição | `LightState = on/off` | Iluminância entre limites |
| Ação | Associada semanticamente ao objetivo | Derivada da necessidade ambiental |
| Recursos | Uma ação candidata selecionável | Diferentes recursos potencialmente úteis |
| Verificação | Estado discreto | Condição ambiental |
| Execução | Pontual | Contínua |
| Conhecimento | Correspondência semântica | Relações e efeitos |
| Seek | Necessidade identificada | Busca efetiva |
| Deliberação | Reconhecimento de alternativas | Avaliação e seleção de alternativas |
| Integration | Adição inicial e atualização de estados | Revisão contextual |

```mermaid
flowchart LR
    A["V1: goal-oriented interaction"] --> B["Causal environment model"]
    B --> C["Numeric environmental conditions"]
    C --> D["Persistent goals"]
    D --> E["Knowledge of relations and effects"]
    E --> F["Multiple resources and strategies"]
    F --> G["Goal-oriented Seek"]
    G --> H["Dynamic knowledge integration"]
```

A evolução prevista é introduzir um modelo ambiental com efeitos causais, por exemplo, a soma das contribuições da iluminação natural e artificial. A condição experimental poderá ser expressa como uma faixa de iluminância desejada. Depois, pretende-se investigar como o agente constrói conhecimento sobre ações capazes de modificar essa condição, utilizando informações descobertas e conhecimento prévio de domínio.

Essa versão V1 servirá como baseline experimental para comparação das novas capacidades. O desenvolvimento da V2 deve preservar a configuração e as evidências da V1.0, permitindo comparar a transição de objetivos discretos para condições ambientais e relações de efeitos.

## 17. Referências

- [W3C — Web of Things (WoT) Thing Description 1.1](https://www.w3.org/TR/wot-thing-description11/)
- [W3C — Web of Things (WoT) Architecture 1.1](https://www.w3.org/TR/wot-architecture11/)
- [JaCaMo](https://jacamo-lang.github.io/)
- [Jason](https://jason-lang.github.io/)
- [CArtAgO](https://cartago-lang.github.io/)
- [Node-RED](https://nodered.org/)
- [Eclipse Mosquitto](https://mosquitto.org/)
- [Eclipse Paho MQTT Python](https://github.com/eclipse-paho/paho.mqtt.python)
- [Docker Compose](https://docs.docker.com/compose/)

---

**Research prototype — Goal-oriented Arrive-and-Operate · V1.0**
