# Arquitectura de MAIA

Son tres piezas: el backend en Java, la base de datos PostgreSQL y un servicio de IA en Python que consulta a Gemini. Conviene explicarlas en el orden de los diagramas, es decir, primero qué piezas hay, después cómo está organizado el código por dentro y al final qué pasa cuando se crea un ticket.

## 1. Componentes

```mermaid
flowchart LR
    cliente["Cliente de la API<br/>Postman (frontend pendiente)"]

    subgraph backend["Backend · Java 21 y Spring Boot · puerto 8080"]
        seguridad["Seguridad<br/>JWT y roles"]
        tickets["Tickets"]
        admin["Administración"]
        agente["Agente"]
        sla["Monitor de SLA"]
    end

    db[("PostgreSQL 16<br/>puerto 5432")]
    ia["Servicio de IA<br/>Python y FastAPI · puerto 8000"]
    gemini["API de Gemini<br/>(Google)"]

    cliente -->|"HTTP y JSON"| seguridad
    seguridad --> tickets
    seguridad --> admin
    seguridad --> agente
    tickets -.->|"evento: ticket creado"| agente
    sla -.->|"marca en riesgo (en la base)"| agente

    seguridad --> db
    tickets --> db
    admin --> db
    agente --> db
    sla --> db

    agente -->|"POST /v1/triage"| ia
    ia -->|"HTTPS"| gemini
```

El backend es una sola aplicación dividida en módulos. Los módulos no se llaman entre sí por HTTP; se comunican con eventos de Spring o a través de los datos, por lo cual se despliega como una unidad y cada integrante puede trabajar en su paquete. El servicio de IA sí va aparte, ya que está en otro lenguaje. Sin `MAIA_AGENT_LLM_BASE_URL`, el agente usa un clasificador simulado y no llama a ese servicio.

## 2. Arquitectura hexagonal del agente

```mermaid
flowchart LR
    subgraph entrada["Adaptadores de entrada"]
        rest["Controladores REST"]
        eventos["Escuchas de eventos"]
        reloj["Tareas programadas"]
    end

    subgraph nucleo["Núcleo"]
        pin["Puertos de entrada<br/>casos de uso"]
        servicios["Servicios de aplicación"]
        dominio["Dominio<br/>puntaje, técnico, escalamiento"]
        pout["Puertos de salida"]
    end

    subgraph salida["Adaptadores de salida"]
        jpa["Persistencia JPA"]
        llm["Cliente del LLM<br/>REST o simulado"]
        metricas["Métricas"]
    end

    db[("PostgreSQL")]
    ia["Servicio de IA"]

    rest --> pin
    eventos --> pin
    reloj --> pin
    pin --- servicios
    servicios --> dominio
    servicios --> pout
    jpa -.->|"implementa"| pout
    llm -.->|"implementa"| pout
    metricas -.->|"implementa"| pout
    jpa --> db
    llm --> ia
```

Las dependencias apuntan hacia el núcleo. El dominio y la capa de aplicación son Java puro, así que se prueban sin levantar Spring ni la base. La ventaja se nota con la IA, porque cambiar el clasificador simulado por el servicio real solo cambia el adaptador. El costo es que hay más interfaces y más clases para hacer lo mismo.

## 3. Recorrido de un ticket

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant T as Tickets
    participant DB as PostgreSQL
    participant A as Agente
    participant IA as Servicio de IA
    participant S as Monitor de SLA

    C->>T: POST /api/tickets
    T->>DB: guarda el ticket en NEW y su historial
    T-->>C: 201 Created
    T-)A: TicketCreatedEvent (tras confirmar)
    A->>DB: lee el ticket y las categorías
    A->>IA: POST /v1/triage
    IA-->>A: categoría, urgencia, impacto y confianza

    alt confianza suficiente
        A->>DB: decisión, prioridad, SLA y asignación
    else confianza baja o respuesta inválida
        A->>DB: decisión pendiente de revisión humana
    else servicio no disponible
        A->>DB: programa un reintento (sigue en NEW)
    end

    loop cada minuto
        S->>DB: marca los tickets en riesgo
        A->>DB: reasigna, escala o entrega a una persona
    end
```

El cliente recibe la respuesta sin esperar a la IA, porque el agente actúa después de que el ticket queda guardado. Además, la llamada al servicio ocurre fuera de la transacción, para no ocupar una conexión de la base mientras responde.
