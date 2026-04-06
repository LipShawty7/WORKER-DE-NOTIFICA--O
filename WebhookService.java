import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class WebhookService {

    private static final int TIMEOUT_MS = 10000;

    public static void send(Task task) throws Exception {
        JsonNode payload = task.getPayload();

        if (payload == null) throw new Exception("Payload ausente na tarefa Webhook.");

        // URL de destino do webhook
        String webhookUrl = payload.has("url") ? payload.get("url").asText() : null;
        if (webhookUrl == null || webhookUrl.isEmpty())
            throw new Exception("Campo 'url' ausente no payload Webhook.");

        // Método HTTP (padrão POST)
        String method = payload.has("method")
            ? payload.get("method").asText().toUpperCase()
            : "POST";

        // Headers customizados (opcional)
        JsonNode headers = payload.has("headers") ? payload.get("headers") : null;

        // Body a enviar — usa o campo "data" se existir, senão o payload inteiro
        ObjectMapper mapper = new ObjectMapper();
        String bodyJson;
        if (payload.has("data")) {
            bodyJson = mapper.writeValueAsString(payload.get("data"));
        } else {
            bodyJson = mapper.writeValueAsString(payload);
        }

        // Monta a requisição
        URL url = new URL(webhookUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setRequestProperty("Content-Type", "application/json; UTF-8");
        conn.setRequestProperty("User-Agent", "WorkerNotification/1.0");
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);

        // Aplica headers customizados do payload
        if (headers != null && headers.isObject()) {
            headers.fields().forEachRemaining(entry ->
                conn.setRequestProperty(entry.getKey(), entry.getValue().asText())
            );
        }

        // Envia body (apenas para POST/PUT/PATCH)
        if (!method.equals("GET") && !method.equals("DELETE")) {
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyJson.getBytes(StandardCharsets.UTF_8));
            }
        }

        int responseCode = conn.getResponseCode();

        // 2xx = sucesso
        if (responseCode >= 200 && responseCode < 300) {
            System.out.println("[WEBHOOK] Disparado para: " + webhookUrl + " | Status: " + responseCode);
        } else {
            BufferedReader br = new BufferedReader(new InputStreamReader(
                conn.getErrorStream() != null ? conn.getErrorStream() : conn.getInputStream()
            ));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            throw new Exception("Webhook respondeu " + responseCode + ": " + sb);
        }
    }
}
