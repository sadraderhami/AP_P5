package ap.todo.server.model;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

public final class Board {
    public String id;                 // UUID
    public String name;               // board title
    public String owner;              // username of creator/owner
    public Set<String> members = new LinkedHashSet<>(); // usernames
    public Instant createdAt = Instant.now();

    public Board() {} // for Gson/Jackson

    public Board(String id, String name, String owner) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.members.add(owner);
    }
}
