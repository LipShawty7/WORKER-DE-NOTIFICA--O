import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class FcmService {

    // Variáveis de ambiente necessárias:
    // FCM_SERVER_KEY  → chave do servidor Firebase (Console > Configurações > Cloud Messaging)
    // FCM_PROJECT_ID  → ID do projeto Firebase
    private static final String FCM_SERVER_KEY  = System.getenv("FCM_SERVER_KEY");
    private static final String FCM_PROJECT_ID  = System.getenv("FCM_PROJECT_ID");
    private static final String FCM_ENDPOINT    = "https://fcm.googleapis.com/v1/projects/"
                                                    + FCM_PROJECT_ID + "/messages:send";

    public static void send(Task task) throws Exception {
        JsonNode payload = task.getPayload();

        if (payload == null) throw new Exception("Payload ausente na tarefa FCM.");

        String deviceToken = payload.has("token")   ? payload.get("token").asText()   : null;
        String title       = payload.has("title")   ? payload.get("title").asText()   : "Notificação";
        String body        = payload.has("body")    ? payload.get("body").asText()    : "";

        if (deviceToken == null || deviceToken.isEmpty())
            throw new Exception("Campo 'token' ausente no payload FCM.");

        if (FCM_SERVER_KEY == null)
            throw new Exception("FCM_SERVER_KEY não configurada.");

        if (FCM_PROJECT_ID == null)
            throw new Exception("FCM_PROJECT_ID não configurado.");

        // Monta o JSON da mensagem FCM HTTP v1
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode message  = mapper.createObjectNode();
        ObjectNode msgBody  = mapper.createObjectNode();
        ObjectNode notification = mapper.createObjectNode();

        notification.put("title", title);
        notification.put("body", body);
        msgBody.put("token", deviceToken);
        msgBody.set("notification", notification);

        // Dados adicionais opcionais (data payload)
        if (payload.has("data") && payload.get("data").isObject()) {
            msgBody.set("data", payload.get("data"));
        }

        message.set("message", msgBody);

        String jsonBody = mapper.writeValueAsString(message);

        // Envia para o FCM
        URL url = new URL(FCM_ENDPOINT);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; UTF-8");
        conn.setRequestProperty("Authorization", "Bearer " + FCM_SERVER_KEY);
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }

        int responseCode = conn.getResponseCode();

        if (responseCode == 200) {
            System.out.println("[FCM] Push enviado para token: " + maskToken(deviceToken));
        } else {
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            throw new Exception("FCM respondeu " + responseCode + ": " + sb);
        }
    }

    // Oculta parte do token nos logs por segurança
    private static String maskToken(String token) {
        if (token.length() <= 10) return "***";
        return token.substring(0, 6) + "..." + token.substring(token.length() - 4);
    }
}
