package ap.todo.server;

import ap.todo.server.model.Board;
import ap.todo.server.service.BoardService;
import ap.todo.server.service.TaskService;
import ap.todo.server.service.UserService;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ProtocolRouter {
    private final UdpNotifier udp;
    private final UserService us;
    private final BoardService bs;
    private final TaskService ts;

    private final Gson gson = new Gson();

    public ProtocolRouter(UdpNotifier udp, UserService us, BoardService bs, TaskService ts) {
        this.udp = udp;
        this.us = us;
        this.bs = bs;
        this.ts = ts;
    }


    public String handle(String line, Socket tcpSocket) {
        try {
            JsonObject req = gson.fromJson(line, JsonObject.class);
            String action = req.has("action") ? req.get("action").getAsString() : "UNKNOWN";
            String requestId = req.has("requestId") ? req.get("requestId").getAsString() : UUID.randomUUID().toString();
            JsonObject data = req.has("data") && req.get("data").isJsonObject() ? req.get("data").getAsJsonObject() : new JsonObject();

            switch (action) {

                // ---------------- USERS ----------------
                case "REGISTER" -> {
                    String u = str(data, "username");
                    String p = str(data, "password");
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
                    String u = str(data, "username");
                    String p = str(data, "password");
                    boolean pass = us.verifyLogin(u, p);
                    if (!pass) return err(requestId, "unauthorized", "invalid_credentials");

                    JsonObject payload = new JsonObject();
                    payload.addProperty("token", "demo-token"); // placeholder until real JWT
                    payload.addProperty("username", u);
                    return ok(requestId, payload);
                }
                case "LOGOUT" -> {
                    // No server session yet—just return success
                    JsonObject payload = new JsonObject();
                    payload.addProperty("ok", true);
                    return ok(requestId, payload);
                }
                case "SET_OPEN_COLLAB" -> {
                    String caller = requireUsername(req, data);
                    Boolean open = data.has("open") ? data.get("open").getAsBoolean() : null;
                    if (open == null) return err(requestId, "validation_error", "open_required");

                    try {
                        us.setOpenToCollaboration(caller, open);
                        com.google.gson.JsonObject payload = new com.google.gson.JsonObject();
                        payload.addProperty("username", caller);
                        payload.addProperty("openToCollaboration", open);
                        return ok(requestId, payload);
                    } catch (java.util.NoSuchElementException e) {
                        return err(requestId, "not_found", e.getMessage());
                    }
                }


                // ---------------- BOARDS ----------------
                case "CREATE_BOARD" -> {
                    String owner = requireUsername(req, data);
                    String name = data.has("boardName") ? data.get("boardName").getAsString() : "untitled";
                    try {
                        Board b = bs.createBoard(owner, name);
                        JsonObject payload = new JsonObject();
                        payload.addProperty("boardId", b.id);
                        payload.addProperty("name", b.name);
                        payload.addProperty("owner", b.owner);
                        payload.addProperty("createdAt", String.valueOf(b.createdAt));
                        return ok(requestId, payload);
                    } catch (IllegalArgumentException ex) {
                        return err(requestId, "validation_error", ex.getMessage());
                    }
                }
                case "LIST_BOARDS" -> {
                    String user = requireUsername(req, data);
                    List<Board> boards = bs.listBoardsFor(user);

                    JsonArray arr = new JsonArray();
                    for (Board b : boards) {
                        JsonObject o = new JsonObject();
                        o.addProperty("id", b.id);
                        o.addProperty("name", b.name);
                        o.addProperty("owner", b.owner);
                        o.addProperty("createdAt", b.createdAt.toEpochMilli());
                        arr.add(o);
                    }
                    JsonObject payload = new JsonObject();
                    payload.add("boards", arr);
                    payload.addProperty("count", arr.size());
                    return ok(requestId, payload);
                }
                case "ADD_USER_TO_BOARD" -> {
                    String caller = requireUsername(req, data); // now this is correct
                    String boardId = str(data, "boardId");
                    String targetUser = str(data, "targetUsername");
                    if (!isOwner(caller, boardId)) return err(requestId, "forbidden", "you_are_not_the_owner");
                    if (!isOpenToCollab(targetUser)) return err(requestId, "forbidden", "target_is_not_open_to_collaborate");

                    try {
                        if (boardId == null || boardId.isBlank())
                            return err(requestId, "validation_error", "board_id_required");
                        if (targetUser == null || targetUser.isBlank())
                            return err(requestId, "validation_error", "username_required");
                        boolean added = bs.addMember(boardId, targetUser);
                        JsonObject payload = new JsonObject();
                        payload.addProperty("added", added);
                        return ok(requestId, payload);
                    } catch (NoSuchElementException ex) {
                        return err(requestId, "not_found", ex.getMessage());
                    } catch (IllegalArgumentException ex) {
                        return err(requestId, "validation_error", ex.getMessage());
                    }
                }
                case "VIEW_BOARD" -> {
                    String user = requireUsername(req, data);
                    String boardId = str(data, "boardId");
                    if (!isMemberOrOwner(user, boardId)) return err(requestId, "forbidden", "not_a_member");
                    int udpPort = data.has("udpPort") ? data.get("udpPort").getAsInt() : 0;

                    if (boardId == null || boardId.isBlank())
                        return err(requestId, "validation_error", "board_id_required");
                    if (udpPort <= 0) return err(requestId, "validation_error", "invalid_udp_port");
                    if (bs.findById(boardId) == null) return err(requestId, "not_found", "board_not_found");

                    var addr = new InetSocketAddress(tcpSocket.getInetAddress(), udpPort);
                    udp.subscribe(boardId, addr);

                    JsonObject payload = new JsonObject();
                    payload.addProperty("boardId", boardId);
                    payload.addProperty("subscribedUdp", udpPort);
                    return ok(requestId, payload);
                }

                // ---------------- TASKS (in-memory) ----------------
                case "ADD_TASK" -> {
                    String boardId = str(data, "boardId");
                    if (boardId == null || boardId.isBlank())
                        return err(requestId, "validation_error", "board_id_required");
                    if (bs.findById(boardId) == null) return err(requestId, "not_found", "board_not_found");

                    String title = str(data, "title");
                    String desc = str(data, "description");
                    String prio = str(data, "priority");
                    try {
                        var t = ts.add(boardId, title, desc, prio);

                        // push
                        JsonObject udpMsg = new JsonObject();
                        udpMsg.addProperty("type", "BOARD_UPDATED");
                        udpMsg.addProperty("event", "TASK_ADDED");
                        udpMsg.addProperty("boardId", boardId);
                        udpMsg.addProperty("taskId", t.id);
                        udpMsg.addProperty("at", System.currentTimeMillis() / 1000);
                        udp.notifyBoard(boardId, gson.toJson(udpMsg));

                        JsonObject payload = new JsonObject();
                        payload.addProperty("taskId", t.id);
                        payload.addProperty("boardId", t.boardId);
                        return ok(requestId, payload);
                    } catch (IllegalArgumentException ex) {
                        return err(requestId, "validation_error", ex.getMessage());
                    }
                }

                case "LIST_TASKS" -> {
                    String boardId = str(data, "boardId");
                    if (boardId == null || boardId.isBlank())
                        return err(requestId, "validation_error", "board_id_required");
                    if (bs.findById(boardId) == null) return err(requestId, "not_found", "board_not_found");

                    String sort  = str(data, "sort");   // optional: createdAt|priority|title
                    String order = str(data, "order");  // optional: asc|desc

                    var tasks = ts.listSorted(boardId, sort, order);
                    var arr = new com.google.gson.JsonArray();
                    for (var t : tasks) {
                        JsonObject o = new JsonObject();
                        o.addProperty("id", t.id);
                        o.addProperty("boardId", t.boardId);
                        o.addProperty("title", t.title);
                        o.addProperty("description", t.description);
                        o.addProperty("priority", t.priority);
                        o.addProperty("status", t.status);
                        o.addProperty("createdAt", t.createdAt.toEpochMilli());
                        arr.add(o);
                    }
                    JsonObject payload = new JsonObject();
                    payload.add("tasks", arr);
                    payload.addProperty("count", arr.size());
                    payload.addProperty("boardId", boardId);
                    return ok(requestId, payload);
                }

                case "UPDATE_TASK_STATUS" -> {
                    String taskId = str(data, "taskId");
                    String newStatus = str(data, "newStatus");
                    try {
                        ts.updateStatus(taskId, newStatus);
                        String boardId = ts.boardOf(taskId);

                        if (boardId != null) {
                            JsonObject udpMsg = new JsonObject();
                            udpMsg.addProperty("type", "BOARD_UPDATED");
                            udpMsg.addProperty("event", "TASK_STATUS_UPDATED");
                            udpMsg.addProperty("boardId", boardId);
                            udpMsg.addProperty("taskId", taskId);
                            udpMsg.addProperty("status", newStatus);
                            udpMsg.addProperty("at", System.currentTimeMillis() / 1000);
                            udp.notifyBoard(boardId, gson.toJson(udpMsg));
                        }

                        JsonObject payload = new JsonObject();
                        payload.addProperty("taskId", taskId);
                        payload.addProperty("status", newStatus);
                        return ok(requestId, payload);
                    } catch (IllegalArgumentException ex) {
                        return err(requestId, "validation_error", ex.getMessage());
                    } catch (java.util.NoSuchElementException ex) {
                        return err(requestId, "not_found", ex.getMessage());
                    }
                }

                case "DELETE_TASK" -> {
                    String taskId = str(data, "taskId");
                    try {
                        String boardId = ts.boardOf(taskId);
                        ts.delete(taskId);

                        if (boardId != null) {
                            JsonObject udpMsg = new JsonObject();
                            udpMsg.addProperty("type", "BOARD_UPDATED");
                            udpMsg.addProperty("event", "TASK_DELETED");
                            udpMsg.addProperty("boardId", boardId);
                            udpMsg.addProperty("taskId", taskId);
                            udpMsg.addProperty("at", System.currentTimeMillis() / 1000);
                            udp.notifyBoard(boardId, gson.toJson(udpMsg));
                        }

                        JsonObject payload = new JsonObject();
                        payload.addProperty("taskId", taskId);
                        payload.addProperty("deleted", true);
                        return ok(requestId, payload);
                    } catch (IllegalArgumentException ex) {
                        return err(requestId, "validation_error", ex.getMessage());
                    } catch (java.util.NoSuchElementException ex) {
                        return err(requestId, "not_found", ex.getMessage());
                    }
                }


                // ---------------- DEFAULT ----------------
                default -> {
                    return err(requestId, "validation_error", "unknown_action");
                }
            }
        } catch (Exception e) {
            return err(UUID.randomUUID().toString(), "server_error", e.toString());
        }
    }


    // ---------- helpers ----------
    private static String str(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return null;
        return obj.get(key).getAsString();
    }

    private String requireUsername(JsonObject req, JsonObject data) {
        if (data != null && data.has("username")) {
            String u = data.get("username").getAsString();
            if (u != null && !u.isBlank()) return u.trim();
        }
        if (req != null && req.has("username")) {
            String u = req.get("username").getAsString();
            if (u != null && !u.isBlank()) return u.trim();
        }
        throw new SecurityException("unauthorized");
    }

    private static boolean isValidStatus(String s) {
        return "todo".equalsIgnoreCase(s) || "inProgress".equalsIgnoreCase(s) || "done".equalsIgnoreCase(s);
    }

    private String ok(String reqId, JsonObject data) {
        JsonObject x = new JsonObject();
        x.addProperty("requestId", reqId);
        x.addProperty("status", "SUCCESS");
        x.addProperty("message", "ok");
        x.addProperty("code", "ok");
        x.add("data", data != null ? data : new JsonObject());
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

    private boolean isOwner(String user, String bId) {
        var b = bs.findById(bId);
        return b != null && user != null && user.equalsIgnoreCase(b.owner);
    }

    private boolean isMemberOrOwner(String u, String bId) {
        var b = bs.findById(bId);
        return b != null && (u.equalsIgnoreCase(b.owner) || (b.members != null && b.members.contains(u)));
    }

    private boolean isOpenToCollab(String userId) {
        var u = us.findById(userId);
        return u != null && u.openToCollaboration;
    }
//    private boolean canAddUserToBoard(String boardId, String username) {
//        var b = bs.findById(boardId);
//        var u = us.findByUsername(username);
//        if (isOwner())
//    }
}
