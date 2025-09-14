package ap.todo.server.model;

import java.time.Instant;

public class Task {
    public String id;
    public String boardId;
    public String title;
    public String description;
    public String priority;   // e.g., LOW/MEDIUM/HIGH
    public String status;     // todo | inProgress | done
    public Instant createdAt; // matches your Board's ISO-8601 style

    public static Task of(String boardId, String title, String desc, String priority) {
        Task t = new Task();
        t.id = "t-" + java.util.UUID.randomUUID();
        t.boardId = boardId;
        t.title = title;
        t.description = (desc == null ? "" : desc);
        t.priority = (priority == null ? "MEDIUM" : priority);
        t.status = "todo";
        t.createdAt = Instant.now();
        return t;
    }
}
