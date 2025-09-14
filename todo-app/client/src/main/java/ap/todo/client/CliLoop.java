package ap.todo.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.Map;
import java.util.Scanner;

public class CliLoop {
    private final TcpClient tcp;
    private final UdpListener udp;
    private final Gson gson = new Gson();
    private String token = null;
    private String viewingBoardId = null;

    public CliLoop(TcpClient t, UdpListener u) {
        this.tcp = t;
        this.udp = u;
    }

    public void run() throws Exception {
        Scanner sc = new Scanner(System.in);
        System.out.println("Commands: register u p | login u p | create_board name | view_board id | add_task \"title;desc\" PRIORITY | list_tasks | exit");

        while (true) {
            System.out.print("> ");
            String line = sc.nextLine();
            if (line.equals("exit")) break;
            String[] parts = line.split("\s+", 3);

            JsonObject req = new JsonObject();
            req.addProperty("requestId", java.util.UUID.randomUUID().toString());


            switch (parts[0]) {
                case "register" -> {
                    req.addProperty("action", "REGISTER");
                    JsonObject d = new JsonObject();
                    d.addProperty("username", parts[1]);
                    d.addProperty("password", parts[2]);
                    req.add("data", d);
                }
                case "login" -> {
                    req.addProperty("action", "LOGIN");
                    JsonObject d = new JsonObject();
                    d.addProperty("username", parts[1]);
                    d.addProperty("password", parts[2]);
                    req.add("data", d);
                }
                case "create_board" -> {
                    req.addProperty("action", "CREATE_BOARD");
                    req.addProperty("token", token);
                    JsonObject d = new JsonObject();
                    d.addProperty("boardName", parts[1]);
                    req.add("data", d);
                }
                case "view_board" -> {
                    viewingBoardId = parts[1];
                    req.addProperty("action", "VIEW_BOARD");
                    req.addProperty("token", token);
                    JsonObject d = new JsonObject();
                    d.addProperty("boardId", viewingBoardId);
                    d.addProperty("udpPort", udp.port());
                    req.add("data", d);
                }
                case "add_task" -> {
                    String prio = parts[2];
                    String[] td = parts[1].split(";", 2);
                    req.addProperty("action", "ADD_TASK");
                    req.addProperty("token", token);
                    JsonObject d = new JsonObject();
                    d.addProperty("boardId", viewingBoardId);
                    d.addProperty("title", td[0]);
                    d.addProperty("description", td.length > 1 ? td[1] : "");
                    d.addProperty("priority", prio);
                    req.add("data", d);
                }
                case "list_tasks" -> {
                    req.addProperty("action", "LIST_TASKS");
                    req.addProperty("token", token);
                    JsonObject d = new JsonObject();
                    d.addProperty("boardId", viewingBoardId); // must have viewed a board first
                    req.add("data", d);
                }

                default -> {
                    System.out.println("unknown command");
                    continue;
                }
            }

            tcp.send(gson.toJson(req));
            String respStr = tcp.take();
//            System.out.println(respStr);
            printResponse(respStr);

            // pick token after login
            if ("LOGIN".equals(req.get("action").getAsString())) {
                try {
                    var map = gson.fromJson(respStr, Map.class);
                    if ("SUCCESS".equals(map.get("status"))) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> data = (Map<String, Object>) map.get("data");
                        Object t = data.get("token");
                        if (t != null) token = t.toString();
                    }
                } catch (Exception ignore) {
                }
            }
        }
    }

    private void printResponse(String respStr) {
        var obj = gson.fromJson(respStr, com.google.gson.JsonObject.class);
        String status = obj.get("status").getAsString();
        String msg = obj.get("message").getAsString();
        var dataNode = obj.get("data");
        com.google.gson.JsonObject data = (dataNode != null && !dataNode.isJsonNull())
                ? dataNode.getAsJsonObject() : null;

        if ("SUCCESS".equals(status)) {
            System.out.println("✅ " + msg);
            if (data != null) {
                if (data.has("tasks")) {
                    printTasks(data);   // <-- show tasks nicely
                } else {
                    if (data.has("boardId")) System.out.println("Board: " + data.get("boardId").getAsString());
                    if (data.has("taskId")) System.out.println("Task:  " + data.get("taskId").getAsString());
                    if (data.has("count")) System.out.println("Count: " + data.get("count").getAsInt());
                }
            }
        } else {
            String code = obj.get("code").getAsString();
            System.out.println("❌ " + code + " — " + msg);
        }
    }

    private void printTasks(com.google.gson.JsonObject data) {
        var arr = data.getAsJsonArray("tasks");
        String boardId = data.has("boardId") ? data.get("boardId").getAsString() : "(unknown)";
        int count = data.has("count") ? data.get("count").getAsInt() : arr.size();

        System.out.println("Tasks for board " + boardId + " (" + count + "):");
        for (int i = 0; i < arr.size(); i++) {
            var t = arr.get(i).getAsJsonObject();
            String id = t.has("id") ? t.get("id").getAsString() : "-";
            String title = t.has("title") ? t.get("title").getAsString() : "-";
            String prio = t.has("priority") ? t.get("priority").getAsString() : "-";
            String stat = t.has("status") ? t.get("status").getAsString() : "-";
            System.out.println("  • " + id + " | " + title + " [" + prio + ", " + stat + "]");
        }
    }


}
