public class processTask {

    private static final int MAX_ATTEMPTS = 3;

    public static void execute(Task task, String apiUrl) {
        try {
            if (task.getAttempts() >= MAX_ATTEMPTS) {
                System.err.println("[FALHA] Tarefa " + task.getId() + " excedeu tentativas. Descartando.");
                handleError.markAsFailed(task, apiUrl, "Excedeu tentativas máximas");
                return;
            }

            String type = task.getType();

            if (type == null || type.isEmpty()) {
                throw new Exception("Campo 'type' ausente na tarefa.");
            }

            switch (type.toLowerCase()) {
                case "fcm":
                    FcmService.send(task);
                    break;

                case "webhook":
                    WebhookService.send(task);
                    break;

                default:
                    throw new Exception("Tipo de notificação desconhecido: " + type);
            }

            System.out.println("[OK] Tarefa " + task.getId() + " concluída.");

        } catch (Exception e) {
            System.err.println("[ERRO] Processar tarefa " + task.getId() + ": " + e.getMessage());
            handleError.retry(task, apiUrl, e.getMessage());
        }
    }
}
