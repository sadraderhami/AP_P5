// server/src/main/java/ap/todo/server/repo/TaskFileRepo.java
package ap.todo.server.repo;

import ap.todo.server.model.Task;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class TaskFileRepo {
    private static final Type LIST_TYPE = new TypeToken<List<Task>>() {
    }.getType();

    private final Path file;
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(Instant.class,
                    (com.google.gson.JsonSerializer<Instant>) (src, t, ctx) ->
                            new com.google.gson.JsonPrimitive(src.toString()))
            .registerTypeAdapter(Instant.class,
                    (com.google.gson.JsonDeserializer<Instant>) (json, t, ctx) ->
                            Instant.parse(json.getAsString()))
            .create();

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public TaskFileRepo(String filePath) {
        this.file = Paths.get(filePath);
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) Files.writeString(file, "[]", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<Task> listByBoard(String boardId) {
        lock.readLock().lock();
        try {
            List<Task> all = readAll();
            List<Task> out = new ArrayList<>();
            for (Task t : all) {
                if (t.boardId != null && t.boardId.equals(boardId)) out.add(t);
            }
            // sort by createdAt asc
            Collections.sort(out, (a, b) -> {
                if (a.createdAt == null && b.createdAt == null) return 0;
                if (a.createdAt == null) return -1;
                if (b.createdAt == null) return 1;
                return a.createdAt.compareTo(b.createdAt);
            });
            return out;
        } finally {
            lock.readLock().unlock();
        }
    }

    public Task add(Task t) {
        lock.writeLock().lock();
        try {
            List<Task> all = readAll();
            all.add(t);
            writeAll(all);
            return t;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean updateStatus(String taskId, String newStatus) {
        lock.writeLock().lock();
        try {
            List<Task> all = readAll();
            boolean changed = false;
            for (Task t : all) {
                if (taskId.equals(t.id)) {
                    t.status = newStatus;
                    changed = true;
                    break;
                }
            }
            if (changed) writeAll(all);
            return changed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean delete(String taskId) {
        lock.writeLock().lock();
        try {
            List<Task> all = readAll();
            boolean removed = all.removeIf(t -> taskId.equals(t.id));
            if (removed) writeAll(all);
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String boardOf(String taskId) {
        lock.readLock().lock();
        try {
            for (Task t : readAll()) {
                if (taskId.equals(t.id)) return t.boardId;
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    // ---- helpers
    private List<Task> readAll() {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<Task> list = gson.fromJson(r, LIST_TYPE);
            return (list != null) ? list : new ArrayList<>();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeAll(List<Task> tasks) {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            gson.toJson(tasks, LIST_TYPE, w);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

