package ap.todo.server;

import ap.todo.server.service.BoardService;
import ap.todo.server.service.UserService;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ProtocolRouter {
    private final UdpNotifier udp;
    private final UserService us;
    private final BoardService bs;
    private final Gson gson = new Gson();
    private long seq = 0L;
    private final ConcurrentMap<String, List<JsonObject>> tasksByBoard = new ConcurrentHashMap<>();

    public ProtocolRouter(UdpNotifier udp, UserService us, BoardService bs) {
        this.udp = udp;
        this.us = us;
        this.bs = bs;
    }

    public String handle(String line, Socket tcpSocket) {
        try {
            JsonObject req = gson.fromJson(line, JsonObject.class);
            String action = req.has("action") ? req.get("action").getAsString() : "UNKNOWN";
            String requestId = req.has("requestId") ? req.get("requestId").getAsString() : java.util.UUID.randomUUID().toString();
            JsonObject data = req.has("data") && req.get("data").isJsonObject() ? req.get("data").getAsJsonObject() : new JsonObject();

            switch (action) {
                case "REGISTER" -> {
                    String u = data.has("username") ? data.get("username").getAsString() : null;
                    String p = data.has("password") ? data.get("password").getAsString() : null;
                    try {
                        var user = us.register(u, p);
                        JsonObject payload = new JsonObject();
                        payload.addProperty("userId", user.id);
                        payload.addProperty("username", user.username);
                        payload.addProperty("createdAt", user.createdAt);
                        return ok(requestId, payload);
                    } catch (IllegalArgumentException e) {
                        return err(requestId, "validation_error", e.getMessage());
                    } catch (IllegalStateException e) {
                        return err(requestId, "conflict", e.getMessage()); // username_taken
                    }
                }
                case "LOGIN" -> {
                    String u = data.has("username") ? data.get("username").getAsString() : null;
                    String p = data.has("password") ? data.get("password").getAsString() : null;
                    boolean ok = us.verifyLogin(u, p);
                    if (!ok) return err(requestId, "unauthorized", "invalid_credentials");

                    JsonObject payload = new JsonObject();
                    payload.addProperty("token", "demo-token"); // you can later replace with real JWT
                    payload.addProperty("username", u);
                    return ok(requestId, payload);
                }
                case "CREATE_BOARD" -> {
                    String name = data.has("boardName") ? data.get("boardName").getAsString() : "untitled";
                    String boardId = "b-" + java.util.UUID.randomUUID();   // ← فقط همین
                    long now = System.currentTimeMillis();

                    com.google.gson.JsonObject payload = new com.google.gson.JsonObject();
                    payload.addProperty("boardId", boardId);
                    payload.addProperty("name", name);
                    payload.addProperty("createdAt", now);
                    return ok(requestId, payload);
                }
                case "VIEW_BOARD" -> {
                    String boardId = data.has("boardId") ? data.get("boardId").getAsString() : "b-demo";
                    int udpPort = data.has("udpPort") ? data.get("udpPort").getAsInt() : 0;
                    var addr = new InetSocketAddress(tcpSocket.getInetAddress(), udpPort);
                    udp.subscribe(boardId, addr);
                    JsonObject payload = new JsonObject();
                    payload.addProperty("boardId", boardId);
                    payload.addProperty("subscribedUdp", udpPort);
                    return ok(requestId, payload);
                }
                case "ADD_TASK" -> {
                    String boardId = data.has("boardId") ? data.get("boardId").getAsString() : "b-demo";
                    String title = data.has("title") ? data.get("title").getAsString() : "";
                    String desc = data.has("description") ? data.get("description").getAsString() : "";
                    String prio = data.has("priority") ? data.get("priority").getAsString() : "MEDIUM";

                    // build a task object
                    String taskId = "t-" + (++seq);
                    JsonObject task = new JsonObject();
                    task.addProperty("id", taskId);
                    task.addProperty("boardId", boardId);
                    task.addProperty("title", title);
                    task.addProperty("description", desc);
                    task.addProperty("priority", prio);
                    task.addProperty("status", "todo");
                    task.addProperty("createdAt", System.currentTimeMillis());

                    // save into in-memory list
                    List<JsonObject> list = tasksByBoard.get(boardId);
                    if (list == null) {
                        List<JsonObject> tmp = Collections.synchronizedList(new ArrayList<>());
                        List<JsonObject> prev = tasksByBoard.putIfAbsent(boardId, tmp);
                        list = (prev != null) ? prev : tmp;
                    }
                    list.add(task);

                    // send UDP push
                    JsonObject udpMsg = new JsonObject();
                    udpMsg.addProperty("type", "BOARD_UPDATED");
                    udpMsg.addProperty("event", "TASK_ADDED");
                    udpMsg.addProperty("boardId", boardId);
                    udpMsg.addProperty("seq", seq);
                    udpMsg.addProperty("at", System.currentTimeMillis() / 1000);
                    udp.notifyBoard(boardId, gson.toJson(udpMsg));

                    // TCP response
                    JsonObject payload = new JsonObject();
                    payload.addProperty("taskId", taskId);
                    payload.addProperty("boardId", boardId);
                    return ok(requestId, payload);
                }

                case "LIST_TASKS" -> {
                    String boardId = data.has("boardId") ? data.get("boardId").getAsString() : "b-demo";
                    List<JsonObject> list = tasksByBoard.getOrDefault(boardId, List.of());

                    // Build response array
                    var arr = new com.google.gson.JsonArray();
                    synchronized (list) { // list may be synchronizedList
                        for (JsonObject t : list) arr.add(t);
                    }

                    JsonObject payload = new JsonObject();
                    payload.add("tasks", arr);
                    payload.addProperty("count", arr.size());
                    payload.addProperty("boardId", boardId);
                    return ok(requestId, payload);
                }
                default -> {
                    return err(requestId, "validation_error", "unknown_action");
                }
            }
        } catch (Exception e) {
            return err(java.util.UUID.randomUUID().toString(), "server_error", e.toString());
        }
    }

    private String ok(String reqId, JsonObject data) {
        JsonObject x = new JsonObject();
        x.addProperty("requestId", reqId);
        x.addProperty("status", "SUCCESS");
        x.addProperty("message", "ok");
        x.addProperty("code", "ok");
        x.add("data", data);
        return gson.toJson(x);
    }

    private String err(String reqId, String code, String message) {
        JsonObject x = new JsonObject();
        x.addProperty("requestId", reqId);
        x.addProperty("status", "ERROR");
        x.addProperty("message", message);
        x.addProperty("code", code);
        x.add("data", null);
        return gson.toJson(x);
    }

    private JsonObject msg(String k, String v) {
        JsonObject o = new JsonObject();
        o.addProperty(k, v);
        return o;
    }
}
