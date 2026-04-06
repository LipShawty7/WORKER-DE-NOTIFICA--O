# Worker de Notificação — Java + Docker

Suporta dois tipos de notificação roteados automaticamente pelo campo `type` da tarefa:
- **FCM** → Push Notification via Firebase Cloud Messaging
- **Webhook** → HTTP POST para qualquer URL

---

## Estrutura do Projeto

```
worker-notification/
├── src/
│   ├── Worker.java          # Loop principal de polling
│   ├── Task.java            # Modelo da tarefa (com campo "type")
│   ├── tarefa.java          # Busca próxima tarefa na API
│   ├── processTask.java     # Roteia para FCM ou Webhook
│   ├── FcmService.java      # Envia push via Firebase FCM HTTP v1
│   ├── WebhookService.java  # Dispara HTTP POST/PUT para webhook
│   └── handleError.java     # Retry e falha definitiva
├── lib/                     # JARs de dependência (você adiciona)
├── Dockerfile
├── docker-compose.yml
└── README.md
```

---

## Dependências (pasta lib/)

| JAR | Link |
|-----|------|
| jackson-databind | https://mvnrepository.com/artifact/com.fasterxml.jackson.core/jackson-databind |
| jackson-core | https://mvnrepository.com/artifact/com.fasterxml.jackson.core/jackson-core |
| jackson-annotations | https://mvnrepository.com/artifact/com.fasterxml.jackson.core/jackson-annotations |

> ⚠️ O WebhookService e FcmService **não precisam de JARs extras** além do Jackson.

---

## Variáveis de Ambiente

| Variável | Descrição | Padrão |
|---|---|---|
| `API_URL` | URL base da API de tarefas | `http://localhost:8080` |
| `QUEUE` | Nome da fila | `notification` |
| `POLLING_INTERVAL` | Intervalo entre polls (ms) | `3000` |
| `FCM_SERVER_KEY` | Chave do servidor Firebase | — |
| `FCM_PROJECT_ID` | ID do projeto Firebase | — |

### Onde obter as credenciais Firebase
1. Acesse https://console.firebase.google.com
2. Selecione seu projeto → Configurações → Cloud Messaging
3. Copie o **Server Key** e o **Project ID**

---

## Formato das Tarefas (JSON da API)

### Tipo: FCM (Push Notification)
```json
{
  "id": "notif-001",
  "type": "fcm",
  "attempts": 0,
  "payload": {
    "token": "device_token_do_celular",
    "title": "Nova mensagem",
    "body": "Você recebeu uma notificação",
    "data": {
      "screen": "home",
      "userId": "123"
    }
  }
}
```

### Tipo: Webhook (HTTP POST)
```json
{
  "id": "notif-002",
  "type": "webhook",
  "attempts": 0,
  "payload": {
    "url": "https://seu-sistema.com/webhook",
    "method": "POST",
    "headers": {
      "Authorization": "Bearer seu_token",
      "X-Custom-Header": "valor"
    },
    "data": {
      "evento": "novo_pedido",
      "pedidoId": "456"
    }
  }
}
```

---

## Endpoints esperados na API

| Método | Endpoint | Descrição |
|---|---|---|
| GET | `/tasks/next/{queue}` | Retorna próxima tarefa (200) ou vazia (204/404) |
| PATCH | `/tasks/{id}/retry` | Agenda retentar |
| PATCH | `/tasks/{id}/fail` | Marca como falha definitiva |

---

## Como Rodar

### Local (sem Docker)
```bash
# Compilar
javac -cp "lib/*" -d . src/*.java

# Rodar
java -cp ".:lib/*" Worker
```

### Com Docker
```bash
# Build e subir
docker compose up --build

# Escalar workers
docker compose up --scale worker-notification=3
```

---

## Fluxo de Processamento

```
API /tasks/next/notification
        ↓
    Task recebida
        ↓
   type == "fcm"?  ──→  FcmService.send()
   type == "webhook"? ──→  WebhookService.send()
        ↓
   Sucesso → log OK
   Erro → handleError.retry() (até 3x)
        → handleError.markAsFailed()
```
