package ap.todo.server.repo;

import ap.todo.server.model.Board;
import ap.todo.server.model.User;
import com.google.gson.reflect.TypeToken;
import com.google.gson.Gson;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class UserFileRepo {
    private final Path file;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Gson gson = new Gson();
    private final Type LIST_TYPE = new TypeToken<List<User>>() {
    }.getType();

    public UserFileRepo(String filePath) throws IOException {
        this.file = Paths.get(filePath);
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent() != null ? file.getParent() : file.toAbsolutePath().getParent());
            Files.writeString(file, "[]", StandardCharsets.UTF_8, StandardOpenOption.CREATE);
        }
    }

    public User findByUsername(String username) {
        lock.readLock().lock();
        try {
            List<User> users = readAll();
            for (User u : users) {
                if (u.username.equalsIgnoreCase(username)) return u;
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Find a board by id or return null.
     */
    public User findById(String id) {
        lock.readLock().lock();
        try {
            for (User u : readAll()) {
                if (Objects.equals(u.id, id)) return u;
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean replace(User updated) {
        lock.writeLock().lock();
        try {
            List<User> users = readAll();
            for (int i = 0; i < users.size(); i++) {
                if (Objects.equals(users.get(i).id, updated.id)) {
                    users.set(i, updated);
                    writeAll(users);
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void save(User u) {
        lock.writeLock().lock();
        try {
            List<User> users = readAll();
            users.add(u);
            writeAll(users);
        } finally {
            lock.writeLock().unlock();
        }
    }

    private List<User> readAll() {
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            List<User> list = gson.fromJson(json, LIST_TYPE);
            return (list != null) ? list : new ArrayList<>();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void writeAll(List<User> users) {
        try {
            String json = gson.toJson(users, LIST_TYPE);
            Files.writeString(file, json, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
