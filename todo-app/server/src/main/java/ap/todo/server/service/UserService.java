package ap.todo.server.service;

import ap.todo.server.model.Board;
import ap.todo.server.model.User;
import ap.todo.server.repo.UserFileRepo;
import ap.todo.server.security.Hasher;

import java.util.NoSuchElementException;

public class UserService {
    private final UserFileRepo repo;

    public UserService(UserFileRepo repo) { this.repo = repo; }

    public User register(String username, String password) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("username_required");
        if (password == null || password.length() < 4) throw new IllegalArgumentException("weak_password");

        if (repo.findByUsername(username) != null) {
            throw new IllegalStateException("username_taken");
        }

        byte[] salt = Hasher.newSalt(16);
        byte[] hash = Hasher.sha256(salt, password.toCharArray());

        User u = new User(
                "u-" + java.util.UUID.randomUUID(),
                username,
                Hasher.b64(salt),
                Hasher.b64(hash),
                System.currentTimeMillis()
        );
        u.openToCollaboration = false;
        repo.save(u);
        return u;
    }

    public boolean verifyLogin(String username, String password) {
        User u = repo.findByUsername(username);
        if (u == null) return false;

        byte[] salt = Hasher.fromB64(u.saltB64);
        byte[] expected = Hasher.fromB64(u.hashB64);
        byte[] actual = Hasher.sha256(salt, password.toCharArray());
        return Hasher.slowEquals(expected, actual);
    }
    public void setOpenToCollaboration(String username, boolean open) {
        User u = repo.findByUsername(username);
        if (u == null) throw new NoSuchElementException("user_not_found");
        u.openToCollaboration = open;
        repo.replace(u); // assumes your repo has replace(...) like BoardFileRepo
    }
    public User findById(String userId) {
        return repo.findById(userId);
    }
    public User findByUsername(String username) {
        return repo.findByUsername(username);
    }
}
