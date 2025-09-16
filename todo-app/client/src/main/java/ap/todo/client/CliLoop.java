package ap.todo.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class CliLoop {
    private final TcpClient tcp;
    private final UdpListener udp;
    private final Gson gson = new Gson();

    private String token = null;
    private String currentUser = null;
    private String viewingBoardId = null;

    public CliLoop(TcpClient t, UdpListener u) {
        this.tcp = t;
        this.udp = u;
    }

    public void run() throws Exception {
        Scanner sc = new Scanner(System.in);
        System.out.println("Commands:");
        System.out.println("  register <user> <pass>");
        System.out.println("  login <user> <pass>");
        System.out.println("  set_open_collab <on|off>");
        System.out.println("  logout");
        System.out.println("  create_board <name>");
        System.out.println("  list_tasks <createdAt|priority|title> <asc|desc>");
        System.out.println("  add_user_to_board <boardId> <username>");
        System.out.println("  view_board <boardId>");
        System.out.println("  add_task \"title;desc\" <PRIORITY>");
        System.out.println("  list_tasks");
        System.out.println("  update_task_status <taskId> <todo|inProgress|done>");
        System.out.println("  delete_task <taskId>");
        System.out.println("  exit");

        while (true) {
            System.out.print("> ");
            String line = sc.nextLine().trim();
            if (line.isEmpty()) continue;
            if (line.equalsIgnoreCase("exit")) break;

            List<String> parts = tokenize(line);
            if (parts.isEmpty()) continue;
            String cmd = parts.get(0);

            JsonObject req = new JsonObject();
            req.addProperty("requestId", java.util.UUID.randomUUID().toString());

            try {
                switch (cmd) {
                    case "register" -> {
                        if (!requireLoggedOut()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: register <user> <pass>");
                            continue;
                        }
                        req.addProperty("action", "REGISTER");
                        JsonObject d = new JsonObject();
                        d.addProperty("username", parts.get(1));
                        d.addProperty("password", parts.get(2));
                        req.add("data", d);
                    }
                    case "login" -> {
                        if (!requireLoggedOut()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: login <user> <pass>");
                            continue;
                        }
                        req.addProperty("action", "LOGIN");
                        JsonObject d = new JsonObject();
                        d.addProperty("username", parts.get(1));
                        d.addProperty("password", parts.get(2));
                        req.add("data", d);
                    }
                    case "logout" -> {
                        req.addProperty("action", "LOGOUT");
                        req.add("data", new JsonObject());
                        // local state cleanup after success below
                    }
                    case "set_open_collab" -> {
                        if (!requireLoggedIn()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: set_open_collab <on|off>");
                            continue;
                        }
                        boolean open;
                        String v = parts.get(1).toLowerCase();
                        if ("on".equals(v) || "true".equals(v)) open = true;
                        else if ("off".equals(v) || "false".equals(v)) open = false;
                        else {
                            out("usage: set_open_collab <on|off>");
                            continue;
                        }

                        req.addProperty("requestId", java.util.UUID.randomUUID().toString());
                        req.addProperty("action", "SET_OPEN_COLLAB");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("username", currentUser); // who is toggling
                        d.addProperty("open", open);
                        req.add("data", d);
                    }

                    case "create_board" -> {
                        if (!requireLoggedIn()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: create_board <name>");
                            continue;
                        }
                        req.addProperty("action", "CREATE_BOARD");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("username", currentUser);
                        d.addProperty("boardName", parts.get(1));
                        req.add("data", d);
                    }
                    case "list_boards" -> {
                        if (!requireLoggedIn()) continue;
                        req.addProperty("action", "LIST_BOARDS");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("username", currentUser);
                        req.add("data", d);
                    }
                    case "add_user_to_board" -> {
                        if (!requireLoggedIn()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: add_user_to_board <boardId> <username>");
                            continue;
                        }
                        req.addProperty("action", "ADD_USER_TO_BOARD");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("username", currentUser);  // caller (not used on server yet)
                        d.addProperty("boardId", parts.get(1));
                        d.addProperty("targetUsername", parts.get(2));
                        req.add("data", d);
                    }
                    case "view_board" -> {
                        if (!requireLoggedIn()) continue;
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: view_board <boardId>");
                            continue;
                        }
                        viewingBoardId = parts.get(1);
                        req.addProperty("action", "VIEW_BOARD");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("username", currentUser);
                        d.addProperty("boardId", viewingBoardId);
                        d.addProperty("udpPort", udp.port());
                        req.add("data", d);
                    }
                    case "add_task" -> {
                        if (viewingBoardId == null) {
                            out("view a board first: view_board <boardId>");
                            continue;
                        }
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: add_task \"title;desc\" <PRIORITY>");
                            continue;
                        }
                        String prio = parts.get(2);
                        String[] td = parts.get(1).split(";", 2);
                        String title = td[0];
                        String desc = (td.length > 1 ? td[1] : "");
                        req.addProperty("action", "ADD_TASK");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("boardId", viewingBoardId);
                        d.addProperty("title", title);
                        d.addProperty("description", desc);
                        d.addProperty("priority", prio);
                        req.add("data", d);
                    }
                    case "list_tasks" -> {
                        if (viewingBoardId == null) {
                            out("view a board first: view_board <boardId>");
                            continue;
                        }
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: list_tasks <createdAt|priority|title> <asc|desc>");
                            continue;
                        }
                        String sort = (parts.size() >= 2) ? parts.get(1) : null;
                        String order = (parts.size() >= 3) ? parts.get(2) : null;

                        sort = normalizeSort(sort);   // null -> "createdAt"
                        order = normalizeOrder(order);

                        req.addProperty("action", "LIST_TASKS");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("boardId", viewingBoardId);
                        if (sort != null) d.addProperty("sort", sort);
                        if (order != null) d.addProperty("order", order);
                        req.add("data", d);
                    }

                    case "update_task_status" -> {
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: update_task_status <taskId> <todo|inProgress|done>");
                            continue;
                        }
                        req.addProperty("action", "UPDATE_TASK_STATUS");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("taskId", parts.get(1));
                        d.addProperty("newStatus", parts.get(2));
                        req.add("data", d);
                    }
                    case "delete_task" -> {
                        if (!isValidCmdArgs(cmd, parts)) {
                            out("usage: delete_task <taskId>");
                            continue;
                        }
                        req.addProperty("action", "DELETE_TASK");
                        req.addProperty("token", token);
                        JsonObject d = new JsonObject();
                        d.addProperty("taskId", parts.get(1));
                        req.add("data", d);
                    }
                    default -> {
                        out("unknown command");
                        continue;
                    }
                }

                // send -> receive
                tcp.send(gson.toJson(req));
                String respStr = tcp.take();
                printResponse(respStr);

                // update local state after login/logout
                String action = req.get("action").getAsString();
                if ("LOGIN".equals(action)) {
                    try {
                        var map = gson.fromJson(respStr, Map.class);
                        if ("SUCCESS".equals(map.get("status"))) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> data = (Map<String, Object>) map.get("data");
                            Object t = data.get("token");
                            Object u = data.get("username");
                            if (t != null) token = t.toString();
                            if (u != null) currentUser = u.toString();
                            out("Logged in as " + currentUser);
                        }
                    } catch (Exception ignore) {
                    }
                } else if ("LOGOUT".equals(action)) {
                    token = null;
                    currentUser = null;
                    viewingBoardId = null;
                    out("Logged out.");
                }

            } catch (ArrayIndexOutOfBoundsException e) {
                out("invalid arguments for command: " + cmd);
            } catch (Exception e) {
                out("client error: " + e.getMessage());
            }
        }
    }

    private boolean requireLoggedIn() {
        if (currentUser == null) {
            out("please login first");
            return false;
        }
        return true;
    }

    private boolean requireLoggedOut() {
        if (currentUser != null) {
            out("already logged in as " + currentUser + " — use logout first");
            return false;
        }
        return true;
    }


    private void printResponse(String respStr) {
        var obj = gson.fromJson(respStr, JsonObject.class);
        String status = obj.get("status").getAsString();
        String msg = obj.get("message").getAsString();
        var dataNode = obj.get("data");
        JsonObject data = (dataNode != null && !dataNode.isJsonNull()) ? dataNode.getAsJsonObject() : null;

        if ("SUCCESS".equals(status)) {
            out("✅ " + msg);
            if (data != null) {
                if (data.has("tasks") && data.get("tasks").isJsonArray()) {
                    printTasks(data);
                } else if (data.has("boards") && data.get("boards").isJsonArray()) {
                    printBoards(data);
                } else {
                    if (data.has("boardId")) out("Board: " + data.get("boardId").getAsString());
                    if (data.has("taskId")) out("Task:  " + data.get("taskId").getAsString());
                    if (data.has("count")) out("Count: " + data.get("count").getAsInt());
                }
            }
        } else {
            String code = obj.get("code").getAsString();
            out("❌ " + code + " — " + msg);
        }
    }

    private void printTasks(JsonObject data) {
        JsonArray arr = data.getAsJsonArray("tasks");
        String boardId = data.has("boardId") ? data.get("boardId").getAsString() : "(unknown)";
        int count = data.has("count") ? data.get("count").getAsInt() : arr.size();

        out("Tasks for board " + boardId + " (" + count + "):");
        for (int i = 0; i < arr.size(); i++) {
            var t = arr.get(i).getAsJsonObject();
            String id = t.has("id") ? t.get("id").getAsString() : "-";
            String title = t.has("title") ? t.get("title").getAsString() : "-";
            String prio = t.has("priority") ? t.get("priority").getAsString() : "-";
            String stat = t.has("status") ? t.get("status").getAsString() : "-";
            out("  • " + id + " | " + title + " [" + prio + ", " + stat + "]");
        }
    }

    private void printBoards(JsonObject data) {
        JsonArray arr = data.getAsJsonArray("boards");
        int count = data.has("count") ? data.get("count").getAsInt() : arr.size();

        out("Boards (" + count + "):");
        for (int i = 0; i < arr.size(); i++) {
            var b = arr.get(i).getAsJsonObject();
            String id = b.has("id") ? b.get("id").getAsString() : "-";
            String name = b.has("name") ? b.get("name").getAsString() : "-";
            String owner = b.has("owner") ? b.get("owner").getAsString() : "-";
            long ts = b.has("createdAt") ? b.get("createdAt").getAsLong() : 0L;
            out("  • " + id + " | " + name + " | owner=" + owner + " | createdAt=" + ts);
        }
    }

    private static void out(String s) {
        System.out.println(s);
    }

    private static List<String> tokenize(String line) {
        ArrayList<String> out = new ArrayList<>();
        if (line == null) return out;

        boolean inQuotes = false;
        boolean esc = false;
        StringBuilder cur = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (esc) {
                cur.append(c);
                esc = false;
                continue;
            }
            if (c == '\\') {
                esc = true;
                continue;
            }           // supports escaping \" \  ;  space
            if (c == '"') {
                inQuotes = !inQuotes;
                continue;
            } // drop the quotes
            if (Character.isWhitespace(c) && !inQuotes) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                continue;
            }
            cur.append(c);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static String[] splitTitleDesc(String s) {
        StringBuilder title = new StringBuilder();
        StringBuilder desc = new StringBuilder();
        boolean inDesc = false, esc = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) {
                (inDesc ? desc : title).append(c);
                esc = false;
                continue;
            }
            if (c == '\\') {
                esc = true;
                continue;
            }
            if (c == ';' && !inDesc) {
                inDesc = true;
                continue;
            }
            (inDesc ? desc : title).append(c);
        }
        return new String[]{title.toString(), desc.toString()};
    }

    private static boolean isValidCmdArgs(String cmd, java.util.List<String> tokens) {
        if (cmd == null || tokens == null || tokens.isEmpty()) return false;
        int n = tokens.size();

        switch (cmd) {
            case "register":
            case "login":
                // register <user> <pass>, login <user> <pass>
                return n == 3 && !tokens.get(1).isBlank() && !tokens.get(2).isBlank();
            case "list_tasks":
                return n <= 3;
            case "logout":
            case "list_boards":
            case "exit":
                // no extra args
                return n == 1;
            case "set_open_collab":
                return n == 2;
            case "create_board":
                // create_board <name>
                return n == 2 && !tokens.get(1).isBlank();

            case "add_user_to_board":
                // add_user_to_board <boardId> <username>
                return n == 3 && !tokens.get(1).isBlank() && !tokens.get(2).isBlank();

            case "view_board":
                // view_board <boardId>
                return n == 2 && !tokens.get(1).isBlank();

            case "add_task": {
                // add_task "title;desc" <PRIORITY>
                if (n != 3) return false;
                String td = tokens.get(1);
                if (td == null) return false;
                String prio = tokens.get(2);
                // allow missing ';' -> desc=""
                int sep = td.indexOf(";");
                String title = (sep >= 0) ? td.substring(0, sep) : td;
                return !title.trim().isEmpty() && isValidPriority(prio);
            }

            case "update_task_status":
                // update_task_status <taskId> <todo|inProgress|done>
                return n == 3 && !tokens.get(1).isBlank() && isValidStatus(tokens.get(2));

            case "delete_task":
                // delete_task <taskId>
                return n == 2 && !tokens.get(1).isBlank();

            default:
                return false;
        }
    }

    // ---------- helpers ----------
    private static boolean isValidPriority(String s) {
        return s != null && (
                s.equalsIgnoreCase("LOW") ||
                        s.equalsIgnoreCase("MEDIUM") ||
                        s.equalsIgnoreCase("HIGH")
        );
    }

    private static boolean isValidStatus(String s) {
        return s != null && (
                s.equalsIgnoreCase("todo") ||
                        s.equalsIgnoreCase("inProgress") ||
                        s.equalsIgnoreCase("done")
        );
    }

    private static String normalizeSort(String s) {
        if (s == null || s.isBlank()) return "createdAt";
        String x = s.toLowerCase();
        // aliases
        if (x.equals("c") || x.equals("created_at")) return "createdAt";
        if (x.equals("p")) return "priority";
        if (x.equals("t")) return "title";

        // whitelist
        return switch (x) {
            case "createdat" -> "createdAt";
            case "priority" -> "priority";
            case "title" -> "title";
            default -> "createdAt";  // fallback
        };
    }

    private static String normalizeOrder(String s) {
        if (s == null || s.isBlank()) return "asc";
        String x = s.toLowerCase();
        if (x.equals("a")) return "asc";
        if (x.equals("d")) return "desc";
        return (x.equals("desc") ? "desc" : "asc");
    }


}
