package ap.todo.server.model;

public class User {
    public String id;
    public String username;
    public String saltB64;
    public String hashB64;
    public long createdAt;
    public boolean openToCollaboration;

    public User() {
    }

    public User(String id, String username, String saltB64, String hashB64, long createdAt) {
        this.id = id;
        this.username = username;
        this.saltB64 = saltB64;
        this.hashB64 = hashB64;
        this.createdAt = createdAt;
    }
}
