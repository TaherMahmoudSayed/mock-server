# Balance API

A Spring Boot API that simulates streaming responses and socket timeout scenarios.

## Endpoints

### `GET /api/getBalance`
Streams balance data back to the client in packets over `socket.responseTime` milliseconds.
- **Content-Type:** `application/x-ndjson` (newline-delimited JSON)
- Each packet is a JSON object sent one at a time with a delay between them
- Useful to simulate chunked/streaming socket responses

**Example response (streamed packets):**
```json
{"packet":1,"type":"meta","totalChunks":10,"responseTime":5000,"status":"streaming"}
{"packet":2,"type":"account","accountId":"ACC-20240001","accountHolder":"John Doe"}
{"packet":3,"type":"balance","balanceType":"available","amount":15234.5}
{"packet":4,"type":"balance","balanceType":"pending","amount":320.0}
{"packet":5,"type":"transaction","id":"TXN001","description":"Salary","amount":5000.0}
...
{"packet":10,"type":"done","status":"complete"}
```

---

### `GET /api/getBalanceTimeout`
Waits the **full** `socket.responseTime` before returning any response.
- Use this to **simulate a socket timeout exception** on the client side
- Set your client timeout lower than `socket.responseTime` to trigger the exception

**Example response (after delay):**
```json
{
  "status": "success",
  "message": "Response returned after 5000ms",
  "delayMs": 5000,
  "data": { ... }
}
```

---

### `GET /api/health`
Returns current configuration and server status.

```json
{
  "status": "UP",
  "socketResponseTime": "5000ms",
  "chunkInterval": "500ms",
  "chunkCount": 10
}
```

---

## Configuration

Edit `src/main/resources/application.properties`:

```properties
# Total time to stream/respond in milliseconds
socket.responseTime=5000

# How often each packet is sent during streaming
socket.chunkInterval=500
```

---

## How to simulate a socket timeout

1. Set `socket.responseTime=10000` (10 seconds)
2. Call `/api/getBalanceTimeout` from your client
3. Set your client timeout to less than 10 seconds (e.g. 3 seconds)
4. The client will throw a `SocketTimeoutException`

---

## Run locally

```bash
mvn spring-boot:run
```

## Build JAR

```bash
mvn clean package
java -jar target/balance-api-1.0.0.jar
```

## Run tests

```bash
mvn test
```

---

## CI/CD

GitHub Actions pipeline runs on every push to `main` or `develop`:
1. Builds the project
2. Runs unit tests
3. Starts the app
4. Tests all 3 endpoints via `curl`
5. Uploads the JAR as a build artifact
